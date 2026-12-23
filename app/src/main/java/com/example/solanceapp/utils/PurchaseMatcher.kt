package com.example.solanceapp.utils

import com.example.solanceapp.data.model.BankApps
import com.example.solanceapp.data.model.DetectedPurchase
import com.example.solanceapp.data.model.PurchaseReport
import com.example.solanceapp.data.model.Transaction
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/**
 * Decide si dos avisos hablan de la misma compra.
 *
 * Dos apps distintas (el banco y Google Wallet) avisan de una misma compra con minutos de
 * diferencia: se unen. Una misma app avisa una vez por compra: si repite, son dos compras,
 * salvo que esté actualizando el mismo aviso.
 */
object PurchaseMatcher {
    const val RECURRING_SOURCE = "Suscripción"
    private const val MINUTE = 60_000L
    private const val CROSS_SOURCE_WINDOW = 10 * MINUTE
    private const val WALLET_WINDOW = 3 * MINUTE
    private const val UPDATE_WINDOW = 2 * MINUTE
    private const val DIGEST_WINDOW = 12 * 60 * MINUTE
    const val RECURRING_WINDOW_DAYS = 3L

    /** Renglón que recuerda un aviso dentro de una detección. */
    fun encode(report: PurchaseReport): String =
        listOf(report.source, report.notificationKey, report.postedAt.toString())
            .joinToString("\u001F") { it.replace('\n', ' ').replace('\u001F', ' ') }

    private class Seen(val source: String, val key: String, val postedAt: Long)

    private fun seen(purchase: DetectedPurchase): List<Seen> = purchase.reports.lines().mapNotNull { line ->
        line.split('\u001F').takeIf { it.size == 3 }?.let { Seen(it[0], it[1], it[2].toLongOrNull() ?: 0L) }
    }

    sealed interface Match {
        /** El mismo aviso otra vez. */
        class Repeated(val purchase: DetectedPurchase) : Match
        /** Otra app cuenta la misma compra. */
        class SamePurchase(val purchase: DetectedPurchase) : Match
        data object New : Match
    }

    fun match(report: PurchaseReport, known: List<DetectedPurchase>): Match {
        val sameAmount = known.filter {
            MoneyMath.toMinor(it.amount) == MoneyMath.toMinor(report.amount) &&
                it.currencyCode.equals(report.currencyCode, ignoreCase = true)
        }
        sameAmount.firstOrNull { purchase ->
            MerchantCatalog.similar(purchase.merchant, report.merchant) && seen(purchase).any {
                it.source == report.source && it.key == report.notificationKey &&
                    abs(it.postedAt - report.postedAt) <= if (report.isDigest) DIGEST_WINDOW else UPDATE_WINDOW
            }
        }?.let { return Match.Repeated(it) }

        return sameAmount
            .filter { purchase -> seen(purchase).none { it.source == report.source } && sameMoment(purchase, report) }
            .minByOrNull { abs(it.postedAt - report.postedAt) }
            ?.let { Match.SamePurchase(it) } ?: Match.New
    }

    private fun sameMoment(purchase: DetectedPurchase, report: PurchaseReport): Boolean {
        val distance = abs(purchase.postedAt - report.postedAt)
        val similar = MerchantCatalog.similar(purchase.merchant, report.merchant)
        val sources = seen(purchase).map { it.source }
        val a = purchase.cardLastDigits
        val b = report.cardLastDigits
        val sameCard = a == null || b == null || a == b
        // Una cartera puede mostrar la terminación virtual, haya avisado antes o después que el banco.
        val wallet = report.isWallet || sources.any { BankApps.isWallet(it) }
        // El cargo recurrente se anota al mediodía y el banco avisa a su hora: cuentan los días, no los minutos.
        if (RECURRING_SOURCE in sources || report.source == RECURRING_SOURCE) {
            return similar && (sameCard || wallet) && distance <= (RECURRING_WINDOW_DAYS + 1) * 24 * 60 * MINUTE
        }
        // Dos comercios conocidos y distintos son dos compras, aunque cuesten lo mismo.
        if (MerchantCatalog.differ(purchase.merchant, report.merchant)) return false
        if (sameCard) return distance <= CROSS_SOURCE_WINDOW
        return wallet && similar && distance <= WALLET_WINDOW
    }

    /** Une lo que sabe cada aviso: el nombre más claro, la terminación que faltaba y los meses. */
    fun merge(purchase: DetectedPurchase, report: PurchaseReport): DetectedPurchase {
        val generic = setOf("compra detectada", "")
        val better = MerchantCatalog.key(purchase.merchant) in generic ||
            (MerchantCatalog.find(purchase.merchant) == null && MerchantCatalog.find(report.merchant) != null)
        val resolved = MerchantCatalog.resolve(if (better) report.merchant else purchase.merchant)
        return purchase.copy(
            merchant = resolved.name,
            category = if (better) resolved.category ?: purchase.category else purchase.category,
            cardLastDigits = if (report.isWallet) purchase.cardLastDigits ?: report.cardLastDigits
            else report.cardLastDigits ?: purchase.cardLastDigits,
            bankName = if (com.example.solanceapp.data.model.BankApps.isKnownBank(purchase.bankName)) purchase.bankName else report.bankName,
            installmentMonths = maxOf(purchase.installmentMonths, report.installmentMonths),
            reports = purchase.reports + "\n" + encode(report),
        )
    }

    /**
     * Compra ya registrada que probablemente es la misma: igual importe y tarjeta, el mismo día.
     * Si la registrada también salió de un aviso de la misma app, son dos compras (ida y vuelta en Metrobús).
     */
    fun alreadyRegistered(
        purchase: DetectedPurchase,
        transactions: List<Transaction>,
        saved: List<DetectedPurchase> = emptyList(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Transaction? {
        // Las compras se guardan en pesos: un importe en otra moneda no se puede comparar.
        if (!purchase.isMxn) return null
        val day = Instant.ofEpochMilli(purchase.postedAt).atZone(zone).toLocalDate()
        val sources = seen(purchase).map { it.source }.toSet()
        val separate = saved.filter { it.id != purchase.id && seen(it).any { report -> report.source in sources } }.mapNotNullTo(HashSet()) { it.transactionId }
        return transactions.firstOrNull {
            it.id !in separate && MoneyMath.toMinor(it.amount) == MoneyMath.toMinor(purchase.amount) &&
                (purchase.cardId == null || it.cardId == purchase.cardId) &&
                Instant.ofEpochMilli(it.date).atZone(zone).toLocalDate() == day
        }
    }

    /** Compra que corresponde a un cargo recurrente: el banco puede cobrarlo unos días antes o después. */
    fun isRecurringCharge(cardId: Long, description: String, amount: Double, epochDay: Long, transaction: Transaction,
        zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val day = Instant.ofEpochMilli(transaction.date).atZone(zone).toLocalDate().toEpochDay()
        return transaction.cardId == cardId &&
            MoneyMath.toMinor(transaction.amount) == MoneyMath.toMinor(amount) &&
            abs(ChronoUnit.DAYS.between(java.time.LocalDate.ofEpochDay(epochDay), java.time.LocalDate.ofEpochDay(day))) <= RECURRING_WINDOW_DAYS &&
            MerchantCatalog.similar(transaction.description, description)
    }
}
