package com.example.solanceapp.utils

import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** A purchase is counted once, at purchase date, including the full MSI principal. */
data class ConsumptionBucket(val label: String, val amount: Double)
data class MonthlyActivity(val label: String, val purchases: Double, val payments: Double)
data class DashboardCard(val card: CreditCard, val financials: CardFinancialSnapshot)
data class ActiveExpense(val transaction: Transaction, val remaining: Double)
data class DashboardSummary(
    val active: List<ActiveExpense> = emptyList(),
    val recent: List<Transaction> = emptyList(),
    val months: List<ConsumptionBucket> = emptyList(),
    val categories: List<ConsumptionBucket> = emptyList(),
    val monthTotal: Double = 0.0,
    val previousMonthTotal: Double = 0.0,
    val generalPayments: Double = 0.0,
    val activity: List<MonthlyActivity> = emptyList(),
    val dailyCumulative: List<ConsumptionBucket> = emptyList(),
    /** Mes anterior completo, para comparar el ritmo de gasto día por día. */
    val previousDailyCumulative: List<ConsumptionBucket> = emptyList(),
    val cards: List<DashboardCard> = emptyList(),
    val monthLabel: String = "Mes actual",
    val elapsedDays: Int = 1,
    val paymentsThisMonth: Double = 0.0,
    val previousComparableTotal: Double = 0.0,
    val purchaseCount: Int = 0,
    val averagePurchase: Double = 0.0,
    val medianPurchase: Double = 0.0,
    val largestPurchase: Double = 0.0,
    val msiRemaining: Double = 0.0,
    val regularRemaining: Double = 0.0,
    /** Conciliación por compra, para no repetir el cálculo en otras vistas. */
    val allocations: Map<Long, TransactionPaymentAllocation> = emptyMap(),
)

object DashboardCalculator {
    fun calculate(
        transactions: List<Transaction>, payments: List<Payment>,
        now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault(),
        cards: List<CreditCard> = emptyList()
    ): DashboardSummary {
        val current = YearMonth.from(Instant.ofEpochMilli(now).atZone(zone))
        val purchases = transactions.filter { it.date <= now }
        val allocations = PaymentAllocationCalculator.allocate(transactions, payments, now)
        fun month(t: Transaction) = YearMonth.from(Instant.ofEpochMilli(t.date).atZone(zone))
        val totals = purchases.groupBy(::month).mapValues { (_, list) -> MoneyMath.sumMajor(list.map { it.amount }) }
        val formatter = java.time.format.DateTimeFormatter.ofPattern("MMM yy", java.util.Locale.forLanguageTag("es-MX"))
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val monthPurchases = purchases.filter { month(it) == current }
        val effectivePayments = payments.filter { it.date <= now }
        val paymentsByMonth = effectivePayments.groupBy { YearMonth.from(Instant.ofEpochMilli(it.date).atZone(zone)) }
            .mapValues { (_, list) -> MoneyMath.sumMajor(list.map { it.amount }) }
        val priorEnd = today.minusMonths(1)
        val priorStart = current.minusMonths(1).atDay(1)
        val sortedAmounts = monthPurchases.map { it.amount }.sorted()
        val active = purchases.map { ActiveExpense(it, allocations.getValue(it.id).remainingAmount) }
            .filter { it.remaining > 0.005 }.sortedByDescending { it.remaining }
        val daily = monthPurchases.groupBy { Instant.ofEpochMilli(it.date).atZone(zone).dayOfMonth }
        fun cumulative(byDay: Map<Int, List<Transaction>>, days: Int): List<ConsumptionBucket> {
            var minor = 0L
            return (1..days).map { day ->
                minor += MoneyMath.sumMinor(byDay[day].orEmpty().map { it.amount })
                ConsumptionBucket(day.toString(), MoneyMath.fromMinor(minor))
            }
        }
        val previous = current.minusMonths(1)
        val previousDaily = purchases.filter { month(it) == previous }
            .groupBy { Instant.ofEpochMilli(it.date).atZone(zone).dayOfMonth }
        val transactionsByCard = transactions.groupBy { it.cardId }
        val paymentsByCard = payments.groupBy { it.cardId }
        return DashboardSummary(
            active = active,
            recent = purchases.sortedByDescending { it.date }.take(5),
            months = (5 downTo 0).map { current.minusMonths(it.toLong()) }.map { ConsumptionBucket(it.format(formatter), totals[it] ?: 0.0) },
            categories = monthPurchases.groupBy { it.category }
                .map { (category, list) -> ConsumptionBucket(category, MoneyMath.sumMajor(list.map { it.amount })) }.sortedByDescending { it.amount },
            monthTotal = totals[current] ?: 0.0,
            previousMonthTotal = totals[current.minusMonths(1)] ?: 0.0,
            generalPayments = MoneyMath.sumMajor(effectivePayments.filter { it.transactionId == null }.map { it.amount }),
            activity = (11 downTo 0).map { current.minusMonths(it.toLong()) }.map {
                MonthlyActivity(it.format(formatter), totals[it] ?: 0.0, paymentsByMonth[it] ?: 0.0)
            },
            dailyCumulative = cumulative(daily, today.dayOfMonth),
            previousDailyCumulative = cumulative(previousDaily, previous.lengthOfMonth()),
            cards = cards.map { card -> DashboardCard(card, FinanceCalculator.calculate(card,
                transactionsByCard[card.id].orEmpty(), paymentsByCard[card.id].orEmpty(), now)) },
            monthLabel = current.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.forLanguageTag("es-MX"))),
            elapsedDays = today.dayOfMonth,
            paymentsThisMonth = paymentsByMonth[current] ?: 0.0,
            previousComparableTotal = MoneyMath.sumMajor(purchases.filter {
                val date = Instant.ofEpochMilli(it.date).atZone(zone).toLocalDate()
                date >= priorStart && date <= priorEnd
            }.map { it.amount }),
            purchaseCount = monthPurchases.size,
            averagePurchase = if (sortedAmounts.isEmpty()) 0.0 else MoneyMath.normalize(MoneyMath.sumMajor(sortedAmounts) / sortedAmounts.size),
            medianPurchase = when {
                sortedAmounts.isEmpty() -> 0.0
                sortedAmounts.size % 2 == 1 -> sortedAmounts[sortedAmounts.size / 2]
                else -> MoneyMath.normalize(MoneyMath.sumMajor(sortedAmounts.subList(sortedAmounts.size / 2 - 1, sortedAmounts.size / 2 + 1)) / 2)
            },
            largestPurchase = sortedAmounts.lastOrNull() ?: 0.0,
            msiRemaining = MoneyMath.sumMajor(active.filter { it.transaction.isInstallment }.map { it.remaining }),
            regularRemaining = MoneyMath.sumMajor(active.filterNot { it.transaction.isInstallment }.map { it.remaining }),
            allocations = allocations,
        )
    }
}
