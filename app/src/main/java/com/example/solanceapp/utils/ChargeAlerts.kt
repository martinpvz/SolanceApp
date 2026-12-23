package com.example.solanceapp.utils

import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.DetectedPurchase
import com.example.solanceapp.data.model.RecurringExpense
import com.example.solanceapp.data.model.RecurringFrequency
import com.example.solanceapp.data.model.Transaction
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** Una suscripción que ahora cobra más. [detected] es el aviso que lo reveló, si sigue por revisar. */
data class PriceRise(val expense: RecurringExpense, val newAmount: Double, val detected: DetectedPurchase? = null) {
    val percent: Int get() = Math.round((newAmount / expense.amount - 1) * 100).toInt()
    /** "subió 12%"; una subida de centavos no es "0%". */
    val change: String get() = if (percent >= 1) "subió $percent%" else "subió un poco"
    /** Identifica el aviso para no repetirlo si se ignora. */
    val key: String get() = "price|${expense.id}|$newAmount"
}

object PriceWatch {
    private const val MAX_RISE = 1.6

    fun find(
        recurring: List<RecurringExpense>, transactions: List<Transaction>, pending: List<DetectedPurchase>,
        ignored: Set<String> = emptySet(), zone: ZoneId = ZoneId.systemDefault(), confirmed: Set<Long> = emptySet(),
    ): List<PriceRise> = recurring.filter { it.active }.mapNotNull { expense ->
        val next = LocalDate.ofEpochDay(expense.nextDate)
        listOf(next, previous(next, expense)).firstNotNullOfOrNull { charge(expense, recurring, transactions, pending, it, zone, confirmed) }
            ?.takeIf { it.key !in ignored }
    }

    /**
     * El cobro de [day] si llegó más caro de lo que dice la suscripción. Si ese día ya se cobró lo de siempre, lo
     * otro es una compra distinta. La compra que la app registró sola no cuenta como cobrada hasta que el banco la
     * avisa: [confirmed] son las compras que ya tienen su aviso.
     */
    fun charge(
        expense: RecurringExpense, all: List<RecurringExpense>, transactions: List<Transaction>, pending: List<DetectedPurchase>,
        day: LocalDate, zone: ZoneId = ZoneId.systemDefault(), confirmed: Set<Long> = emptySet(),
    ): PriceRise? {
        fun near(millis: Long) =
            abs(ChronoUnit.DAYS.between(Instant.ofEpochMilli(millis).atZone(zone).toLocalDate(), day)) <= PurchaseMatcher.RECURRING_WINDOW_DAYS
        // Otro plan del mismo servicio puede costar justo eso: no es que este haya subido.
        val siblings = all.filter { it.active && it.id != expense.id && it.cardId == expense.cardId && MerchantCatalog.similar(it.description, expense.description) }
            .map { MoneyMath.toMinor(it.amount) }.toSet()
        fun raised(amount: Double) = MoneyMath.toMinor(amount) > MoneyMath.toMinor(expense.amount) && amount <= expense.amount * MAX_RISE &&
            MoneyMath.toMinor(amount) !in siblings
        val notices = pending.filter { it.isMxn && (it.cardId == null || it.cardId == expense.cardId) && it.installmentMonths == 0 &&
            near(it.postedAt) && MerchantCatalog.similar(it.merchant, expense.description) }
        val purchases = transactions.filter { it.cardId == expense.cardId && !it.isInstallment && near(it.date) &&
            MerchantCatalog.similar(it.description, expense.description) }
        fun usual(amount: Double) = MoneyMath.toMinor(amount) == MoneyMath.toMinor(expense.amount)
        if (notices.any { usual(it.amount) } || purchases.any { usual(it.amount) && (it.id != expense.lastTransactionId || it.id in confirmed) }) return null
        val notice = notices.filter { raised(it.amount) }.maxByOrNull { it.postedAt }
        val purchase = purchases.filter { raised(it.amount) }.maxByOrNull { it.date }
        return (notice?.amount ?: purchase?.amount)?.let { PriceRise(expense, it, notice) }
    }

    private fun previous(next: LocalDate, expense: RecurringExpense): LocalDate = when (expense.frequency) {
        RecurringFrequency.WEEKLY -> next.minusWeeks(1)
        RecurringFrequency.MONTHLY -> next.minusMonths(1)
        RecurringFrequency.BIMONTHLY -> next.minusMonths(2)
        RecurringFrequency.YEARLY -> next.minusYears(1)
    }
}

/** Dos cobros iguales del mismo comercio, en la misma tarjeta y con menos de dos días entre uno y otro. */
object DuplicateCharges {
    private const val WINDOW = 48 * 60 * 60 * 1000L
    /** Aquí repetir el importe es lo normal: dos pasajes, dos cafés. */
    private val frequent = setOf("Transporte", "Comida y Bebidas")

    /** Id de la segunda compra y la primera a la que se parece. */
    fun find(transactions: List<Transaction>, payments: List<Payment> = emptyList()): Map<Long, Transaction> {
        val refunded = payments.filter { !it.isPayment && it.transactionId != null }.groupBy { it.transactionId }
            .mapValues { (_, refunds) -> MoneyMath.sumMinor(refunds.map { it.amount }) }
        // Si una de las dos ya se devolvió, el cobro repetido está resuelto.
        return transactions.filter { it.category !in frequent && (refunded[it.id] ?: 0L) < MoneyMath.toMinor(it.amount) }
            .groupBy { it.cardId to MoneyMath.toMinor(it.amount) }.values.filter { it.size > 1 }.flatMap { group ->
                val same = group.sortedWith(compareBy({ it.date }, { it.id }))
                same.mapIndexedNotNull { index, second ->
                    if (second.duplicateReviewed) return@mapIndexedNotNull null
                    // Entre una y otra puede haber una compra del mismo importe en otro comercio.
                    (index - 1 downTo 0).asSequence().map(same::get).takeWhile { second.date - it.date <= WINDOW }
                        .firstOrNull { MerchantCatalog.similar(it.description, second.description) }?.let { second.id to it }
                }
            }.toMap()
    }
}
