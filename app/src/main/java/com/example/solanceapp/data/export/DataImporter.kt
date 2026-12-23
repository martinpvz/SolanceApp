package com.example.solanceapp.data.export

import android.content.Context
import android.net.Uri
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.utils.BudgetCalculator
import com.google.gson.Gson
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.security.BackupCrypto
import com.example.solanceapp.utils.BillingPeriodUtils
import java.io.ByteArrayOutputStream

/** Importa respaldos cifrados de Solance y respaldos JSON heredados. */
class DataImporter(
    private val context: Context,
    private val repository: FinanceRepository
) {
    private val gson = Gson()

    /**
     * Importa datos desde un archivo JSON.
     * ADVERTENCIA: Esta operación borrará todos los datos actuales.
     */
    suspend fun importData(uri: Uri, password: CharArray): Result<ImportStats> {
        return withContext(Dispatchers.IO) {
            try {
                // Leer archivo
                val payload = readPayload(uri)
                val jsonString = decodePayload(payload, password)

                // Parse JSON
                val exportData = gson.fromJson(jsonString, ExportData::class.java)
                    ?: throw Exception("Formato de archivo inválido")

                if (exportData.version !in SUPPORTED_VERSIONS) {
                    throw Exception(
                        "Versión de backup no compatible: ${exportData.version}. " +
                                "Soportadas: ${SUPPORTED_VERSIONS.joinToString()}"
                    )
                }
                validateExportData(exportData)
                validatePlanning(exportData)

                val stats = repository.runInTransaction {
                    repository.clearAllData()
                    exportData.userProfile?.let { repository.upsertUserProfile(it) }

                    var transactionsImported = 0
                    var paymentsImported = 0
                    var allocationsRebuilt = 0

                    val cardIdMap = mutableMapOf<Long, Long>()
                    exportData.cards.forEach { cardData ->
                        val transactionIdMap = mutableMapOf<Long, Long>()
                        val newCardId = repository.insertCard(cardData.card.copy(id = 0))
                        cardIdMap[cardData.card.id] = newCardId

                        cardData.transactions.forEach { transaction ->
                            val newId = repository.insertTransaction(
                                transaction.copy(id = 0, cardId = newCardId)
                            )
                            transactionIdMap[transaction.id] = newId
                            transactionsImported++
                        }

                        cardData.payments.forEach { payment ->
                            repository.insertPayment(
                                payment.copy(
                                    id = 0,
                                    cardId = newCardId,
                                    transactionId = payment.transactionId?.let(transactionIdMap::get),
                                )
                            )
                            paymentsImported++
                        }

                        // Las asignaciones MSI son datos derivados. Se reconstruyen desde
                        // los pagos para reparar respaldos creados por versiones antiguas.
                        allocationsRebuilt += repository.rebuildInstallmentAllocationsForCard(newCardId)
                    }

                    repository.restorePlanning(
                        recurring = exportData.recurring.orEmpty().map { it.copy(cardId = cardIdMap.getValue(it.cardId)) },
                        // Lo que el respaldo ya traía rebasado no es una novedad: no se avisa.
                        budgets = exportData.budgets.orEmpty().let { budgets ->
                            val levels = BudgetCalculator.statuses(budgets, exportData.cards.flatMap { it.transactions }).associate { it.category to it.level }
                            budgets.map { it.copy(alertedMonth = YearMonth.now().toString(), alertedLevel = levels[it.category] ?: 0) }
                        },
                    )

                    ImportStats(
                        cardsImported = exportData.cards.size,
                        transactionsImported = transactionsImported,
                        paymentsImported = paymentsImported,
                        installmentPaymentsImported = allocationsRebuilt,
                    )
                }

                Result.success(stats)
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                password.fill('\u0000')
            }
        }
    }

    companion object {
        private val SUPPORTED_VERSIONS = setOf("1.0", "1.1", "1.2", "1.3")
        private const val MAX_BACKUP_BYTES = 50 * 1024 * 1024
    }

    private fun readPayload(uri: Uri): ByteArray {
        val payload = context.contentResolver.openInputStream(uri)?.use { input ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                require(total <= MAX_BACKUP_BYTES) {
                    "El respaldo excede el tamaño máximo permitido de 50 MB"
                }
                output.write(buffer, 0, read)
            }
            output.toByteArray()
        } ?: throw Exception("No se pudo leer el archivo")
        return payload
    }

    /** Gson deja en null lo que falta en el archivo, aunque la clase no lo admita. */
    private fun missing(vararg values: Any?) = values.any { it == null }

    private fun validateExportData(exportData: ExportData) {
        require(!missing(exportData.cards)) { "El respaldo no contiene tarjetas" }
        exportData.cards.forEach { data ->
            val card: CreditCard? = data?.card
            require(!missing(data, card, card?.cardNickname, card?.lastFourDigits, card?.cardType, card?.bankType, data?.transactions, data?.payments)) { "Tarjeta incompleta" }
            data.transactions.forEach { require(!missing(it, it?.description, it?.category, it?.notes)) { "Compra incompleta" } }
            data.payments.forEach { require(!missing(it, it?.notes)) { "Pago incompleto" } }
        }
        require(exportData.cards.map { it.card.id }.distinct().size == exportData.cards.size) {
            "El respaldo contiene tarjetas duplicadas"
        }
        exportData.cards.forEach { cardData ->
            val card = cardData.card
            require(MoneyMath.isValidPositiveMajor(card.creditLimit)) { "Límite de crédito inválido" }
            require(card.cutoffDay in 1..31 && card.paymentDueDay in 1..31) {
                "Días de corte o pago inválidos"
            }
            val transactionIds = cardData.transactions.map { it.id }
            require(transactionIds.distinct().size == transactionIds.size) {
                "El respaldo contiene transacciones duplicadas"
            }
            val transactionIdSet = transactionIds.toSet()
            val transactionsById = cardData.transactions.associateBy { it.id }
            cardData.transactions.forEach { transaction ->
                require(MoneyMath.isValidPositiveMajor(transaction.amount)) { "Monto de compra inválido" }
                require(!transaction.isInstallment || transaction.installmentMonths > 0) {
                    "Plan MSI inválido"
                }
            }
            cardData.payments.forEach { payment ->
                require(MoneyMath.isValidPositiveMajor(payment.amount)) { "Monto de pago inválido" }
                require(payment.transactionId == null || payment.transactionId in transactionIdSet) {
                    "Un pago referencia una transacción inexistente"
                }
                payment.transactionId?.let { transactionId ->
                    require(!BillingPeriodUtils.isBeforeCalendarDay(
                        payment.date,
                        transactionsById.getValue(transactionId).date,
                    )) {
                        "Un pago asociado tiene fecha anterior a su compra"
                    }
                }
            }
        }
    }

    private fun validatePlanning(exportData: ExportData) {
        val cardIds = exportData.cards.map { it.card.id }.toSet()
        val oldest = LocalDate.of(2024, 1, 1).toEpochDay()
        val latest = LocalDate.now().plusYears(5).toEpochDay()
        exportData.recurring.orEmpty().forEach {
            require(!missing(it, it?.description, it?.category, it?.frequency)) { "Suscripción incompleta" }
            // Una fecha disparatada registraría miles de cargos atrasados.
            require(it.nextDate in oldest..latest) { "Suscripción con fecha inválida" }
            require(it.description.isNotBlank()) { "Suscripción sin nombre" }
            require(it.cardId in cardIds) { "Una suscripción referencia una tarjeta inexistente" }
            require(MoneyMath.isValidPositiveMajor(it.amount) && it.anchorDay in 1..31) { "Suscripción inválida" }
        }
        exportData.budgets.orEmpty().forEach {
            require(!missing(it, it?.category)) { "Presupuesto incompleto" }
            require(it.category.isNotBlank() && MoneyMath.isValidPositiveMajor(it.monthlyLimit)) { "Presupuesto inválido" }
        }
    }

    private fun decodePayload(payload: ByteArray, password: CharArray): String {
        val jsonBytes = BackupCrypto.decryptOrReadLegacy(payload, password)
        return jsonBytes.toString(Charsets.UTF_8)
    }
}

data class ImportStats(
    val cardsImported: Int,
    val transactionsImported: Int,
    val paymentsImported: Int,
    val installmentPaymentsImported: Int = 0
)
