package com.example.solanceapp.utils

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
    /** Identifica el aviso para no repetirlo si se ignora. */
    val key: String get() = "price|${expense.id}|$newAmount"
}

object PriceWatch {
    private const val MAX_RISE = 1.6

    fun find(
        recurring: List<RecurringExpense>, transactions: List<Transaction>, pending: List<DetectedPurchase>,
        ignored: Set<String> = emptySet(), zone: ZoneId = ZoneId.systemDefault(),
    ): List<PriceRise> = recurring.filter { it.active }.mapNotNull { expense ->
        val next = LocalDate.ofEpochDay(expense.nextDate)
        listOf(next, previous(next, expense)).firstNotNullOfOrNull { charge(expense, recurring, transactions, pending, it, zone) }
            ?.takeIf { it.key !in ignored }
    }

    /** El cobro de [day] si llegó más caro de lo que dice la suscripción. */
    fun charge(
        expense: RecurringExpense, all: List<RecurringExpense>, transactions: List<Transaction>, pending: List<DetectedPurchase>,
        day: LocalDate, zone: ZoneId = ZoneId.systemDefault(),
    ): PriceRise? {
        fun near(millis: Long) =
            abs(ChronoUnit.DAYS.between(Instant.ofEpochMilli(millis).atZone(zone).toLocalDate(), day)) <= PurchaseMatcher.RECURRING_WINDOW_DAYS
        // Otro plan del mismo servicio puede costar justo eso: no es que este haya subido.
        val siblings = all.filter { it.id != expense.id && it.cardId == expense.cardId && MerchantCatalog.similar(it.description, expense.description) }
            .map { MoneyMath.toMinor(it.amount) }.toSet()
        fun raised(amount: Double) = MoneyMath.toMinor(amount) > MoneyMath.toMinor(expense.amount) && amount <= expense.amount * MAX_RISE &&
            MoneyMath.toMinor(amount) !in siblings
        val notice = pending.filter { it.isMxn && (it.cardId == null || it.cardId == expense.cardId) && it.installmentMonths == 0 &&
            raised(it.amount) && near(it.postedAt) && MerchantCatalog.similar(it.merchant, expense.description) }.maxByOrNull { it.postedAt }
        val purchase = transactions.filter { it.cardId == expense.cardId && !it.isInstallment && raised(it.amount) && near(it.date) &&
            MerchantCatalog.similar(it.description, expense.description) }.maxByOrNull { it.date }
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
    fun find(transactions: List<Transaction>): Map<Long, Transaction> =
        transactions.filter { it.category !in frequent }.groupBy { it.cardId to MoneyMath.toMinor(it.amount) }.values
            .filter { it.size > 1 }.flatMap { same ->
                same.sortedWith(compareBy({ it.date }, { it.id })).zipWithNext().filter { (first, second) ->
                    !second.duplicateReviewed && second.date - first.date <= WINDOW && MerchantCatalog.similar(first.description, second.description)
                }.map { (first, second) -> second.id to first }
            }.toMap()
}
