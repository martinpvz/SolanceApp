package com.example.solanceapp.utils

import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** A purchase is counted once, at purchase date, including the full MSI principal. */
data class ConsumptionBucket(val label: String, val amount: Double)
data class ActiveExpense(val transaction: Transaction, val remaining: Double)
data class DashboardSummary(
    val active: List<ActiveExpense> = emptyList(),
    val recent: List<Transaction> = emptyList(),
    val months: List<ConsumptionBucket> = emptyList(),
    val categories: List<ConsumptionBucket> = emptyList(),
    val monthTotal: Double = 0.0,
    val previousMonthTotal: Double = 0.0,
    val generalPayments: Double = 0.0
)

object DashboardCalculator {
    fun calculate(
        transactions: List<Transaction>, payments: List<Payment>,
        now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()
    ): DashboardSummary {
        val current = YearMonth.from(Instant.ofEpochMilli(now).atZone(zone))
        val purchases = transactions.filter { it.date <= now }
        val allocations = PaymentAllocationCalculator.allocate(transactions, payments, now)
        fun month(t: Transaction) = YearMonth.from(Instant.ofEpochMilli(t.date).atZone(zone))
        val totals = purchases.groupBy(::month).mapValues { (_, list) -> MoneyMath.sumMajor(list.map { it.amount }) }
        val formatter = java.time.format.DateTimeFormatter.ofPattern("MMM yy", java.util.Locale.forLanguageTag("es-MX"))
        return DashboardSummary(
            active = purchases.map { ActiveExpense(it, allocations.getValue(it.id).remainingAmount) }
                .filter { it.remaining > 0.005 }.sortedByDescending { it.remaining },
            recent = purchases.sortedByDescending { it.date }.take(5),
            months = (5 downTo 0).map { current.minusMonths(it.toLong()) }.map { ConsumptionBucket(it.format(formatter), totals[it] ?: 0.0) },
            categories = purchases.filter { month(it) == current }.groupBy { it.category }
                .map { (category, list) -> ConsumptionBucket(category, MoneyMath.sumMajor(list.map { it.amount })) }.sortedByDescending { it.amount },
            monthTotal = totals[current] ?: 0.0,
            previousMonthTotal = totals[current.minusMonths(1)] ?: 0.0,
            generalPayments = MoneyMath.sumMajor(payments.filter { it.date <= now && it.transactionId == null }.map { it.amount })
        )
    }
}
