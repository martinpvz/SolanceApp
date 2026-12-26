package com.example.solanceapp.data.export

import kotlinx.coroutines.CancellationException
import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.FrequentPeople
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Receipt
import com.example.solanceapp.data.model.Share
import com.example.solanceapp.data.model.Reminder
import com.example.solanceapp.data.model.Split
import com.example.solanceapp.utils.localNow
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.model.PaymentKind
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.utils.BudgetCalculator
import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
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
    private val repository: FinanceRepository,
    private val preferences: UserPreferencesRepository? = null,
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
                val json = BackupCrypto.decryptOrReadLegacy(readPayload(uri), password)

                // Parse JSON
                val exportData = gson.fromJson(withNewFields(json), ExportData::class.java)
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
                    // "t12" y "p4": las compras y pagos palomeados cambian de número al importarse.
                    val lineKeys = mutableMapOf<String, String>()
                    exportData.cards.forEach { cardData ->
                        val transactionIdMap = mutableMapOf<Long, Long>()
                        val newCardId = repository.insertCard(cardData.card.copy(id = 0))
                        cardIdMap[cardData.card.id] = newCardId

                        cardData.transactions.forEach { transaction ->
                            val newId = repository.insertTransaction(
                                transaction.copy(id = 0, cardId = newCardId, split = splitOf(transaction, cardData.payments),
                                    reminder = Reminder.upcoming(transaction.reminder, localNow()), reimbursable = false, reimbursedAt = null)
                            )
                            transactionIdMap[transaction.id] = newId
                            lineKeys["t${transaction.id}"] = "t$newId"
                            transactionsImported++
                        }

                        cardData.payments.forEach { payment ->
                            lineKeys["p${payment.id}"] = "p" + repository.insertPayment(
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
                            val levels = BudgetCalculator.statuses(budgets, exportData.cards.flatMap { it.transactions },
                                payments = exportData.cards.flatMap { it.payments }).associate { it.category to it.level }
                            budgets.map { it.copy(alertedMonth = YearMonth.now().toString(), alertedLevel = levels[it.category] ?: 0) }
                        },
                        merchantRules = exportData.merchantRules.orEmpty(),
                        statementChecks = exportData.statementChecks.orEmpty().mapNotNull { check ->
                            cardIdMap[check.cardId]?.let { id -> check.copy(cardId = id, checked = check.checkedKeys.mapNotNull(lineKeys::get).joinToString(" ")) }
                        },
                    )

                    ImportStats(
                        cardsImported = exportData.cards.size,
                        transactionsImported = transactionsImported,
                        paymentsImported = paymentsImported,
                        installmentPaymentsImported = allocationsRebuilt,
                    )
                }

                restorePeople(exportData.people)
                Result.success(stats)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                password.fill('\u0000')
            }
        }
    }

    companion object {
        private val SUPPORTED_VERSIONS = setOf("1.0", "1.1", "1.2", "1.3", "1.4", "1.5")
        private const val MAX_PEOPLE = 100
        private const val MAX_BACKUP_BYTES = 50 * 1024 * 1024
    }

    /** Un respaldo anterior no trae la lista: se queda la que hay. */
    private suspend fun restorePeople(stored: FrequentPeople?) {
        if (stored == null || preferences == null) return
        // Gson deja en null lo que venga vacío en el archivo.
        val names = (stored.saved as List<String?>?).orEmpty().map { Split.cleanName(it.orEmpty()) }.filter { it.isNotEmpty() }.distinctBy(FrequentPeople::key)
        val hidden = (stored.hidden as Set<String?>?).orEmpty().map { FrequentPeople.key(it.orEmpty()) }.filter { it.isNotEmpty() }.toSet()
        try {
            preferences.updateFrequentPeople { FrequentPeople(names.take(MAX_PEOPLE), hidden) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            // Las tarjetas y compras ya se restauraron: no se da todo por perdido por unos nombres.
            Log.e("DataImporter", "No se restauró la lista de personas", error)
        }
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

    /** Los respaldos anteriores no traen estos campos, y Gson los dejaría en null aunque la clase no lo admita. */
    private fun withNewFields(json: ByteArray): JsonElement? {
        // Directo de los bytes: un respaldo grande no se copia otra vez como texto.
        val root = json.inputStream().reader(Charsets.UTF_8).use(JsonParser::parseReader)
        fun JsonElement?.objects(name: String) = (this as? JsonObject)?.get(name)?.takeIf { it.isJsonArray }?.asJsonArray?.filterIsInstance<JsonObject>().orEmpty()
        fun JsonObject.missingText(name: String, value: String) { if (!has(name)) addProperty(name, value) }
        ((root as? JsonObject)?.get("userProfile") as? JsonObject)?.apply {
            listOf("nombre", "apellidos", "email", "telefono").forEach { missingText(it, "") }
            missingText("monedaPreferida", "MXN")
            missingText("formatoFecha", "dd/MM/yyyy")
        }
        root.objects("cards").forEach { data ->
            (data.get("card") as? JsonObject)?.apply { missingText("cashback", ""); missingText("additionals", "") }
            data.objects("transactions").forEach { it.missingText("tags", ""); it.missingText("split", ""); it.missingText("reminder", "") }
            data.objects("payments").forEach { it.missingText("kind", PaymentKind.PAYMENT.name) }
        }
        return root
    }

    /** Hasta la 1.4 solo se sabía que «alguien» la iba a pagar y si ya lo había hecho. */
    private fun splitOf(purchase: Transaction, payments: List<Payment>): String {
        if (purchase.split.isNotEmpty() || !purchase.reimbursable) return purchase.split
        val owed = MoneyMath.toMinor(purchase.amount) - MoneyMath.sumMinor(payments.filter { !it.isPayment && it.transactionId == purchase.id }.map { it.amount })
        return Split.format(listOf(Share("Alguien", 1, listOfNotNull(purchase.reimbursedAt?.takeIf { owed > 0 }?.let { Receipt(owed, it) }))))
    }

    /** Gson deja en null lo que falta en el archivo, aunque la clase no lo admita. */
    private fun missing(vararg values: Any?) = values.any { it == null }

    private fun validateExportData(exportData: ExportData) {
        require(!missing(exportData.cards)) { "El respaldo no contiene tarjetas" }
        exportData.userProfile?.let {
            require(!missing(it.nombre, it.apellidos, it.email, it.telefono, it.monedaPreferida, it.formatoFecha)) { "Perfil incompleto" }
        }
        exportData.cards.forEach { data ->
            val card: CreditCard? = data?.card
            require(!missing(data, card, card?.cardNickname, card?.lastFourDigits, card?.cardType, card?.bankType, card?.cashback, card?.additionals, data?.transactions, data?.payments)) { "Tarjeta incompleta" }
            data.transactions.forEach { require(!missing(it, it?.description, it?.category, it?.notes, it?.tags, it?.split, it?.reminder)) { "Compra incompleta" } }
            data.payments.forEach { require(!missing(it, it?.notes, it?.kind)) { "Pago incompleto" } }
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
                val foreign = transaction.originalAmount
                require(foreign == null || (foreign.isFinite() && foreign > 0 && !transaction.originalCurrency.isNullOrBlank())) {
                    "Importe en otra divisa inválido"
                }
            }
            cardData.payments.filter { !it.isPayment && it.transactionId != null }.groupBy { it.transactionId }.forEach { (id, refunds) ->
                val amount = transactionsById[id]?.amount ?: return@forEach
                require(MoneyMath.sumMinor(refunds.map { it.amount }) <= MoneyMath.toMinor(amount)) { "Una devolución supera el importe de su compra" }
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
        exportData.merchantRules.orEmpty().forEach { require(!missing(it, it?.key, it?.name, it?.category)) { "Comercio aprendido incompleto" } }
        exportData.statementChecks.orEmpty().forEach { require(!missing(it, it?.checked)) { "Revisión de estado de cuenta incompleta" } }
        exportData.budgets.orEmpty().forEach {
            require(!missing(it, it?.category)) { "Presupuesto incompleto" }
            require(it.category.isNotBlank() && MoneyMath.isValidPositiveMajor(it.monthlyLimit)) { "Presupuesto inválido" }
        }
    }
}

data class ImportStats(
    val cardsImported: Int,
    val transactionsImported: Int,
    val paymentsImported: Int,
    val installmentPaymentsImported: Int = 0
)
