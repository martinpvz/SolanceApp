package com.example.solanceapp.utils

import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.rates.DollarTable
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** A purchase is counted once, at purchase date, including the full MSI principal. */
data class ConsumptionBucket(val label: String, val amount: Double)
data class MonthlyActivity(val label: String, val purchases: Double, val payments: Double)
data class DashboardCard(val card: CreditCard, val financials: CardFinancialSnapshot)
data class ActiveExpense(val transaction: Transaction, val remaining: Double, val refunded: Double = 0.0)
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
    /** Falso al consultar un mes que ya terminó. */
    val isCurrentMonth: Boolean = true,
    /** Devoluciones y bonificaciones ya descontadas del consumo del mes. */
    val refundsThisMonth: Double = 0.0,
    /** Consumo del mes por etiqueta. Una compra con dos etiquetas cuenta en las dos. */
    val tags: List<ConsumptionBucket> = emptyList(),
    /** Lo que falta que paguen los demás, por persona y de cualquier mes. */
    val owedBy: List<Pair<String, Double>> = emptyList(),
    /** Millas, puntos y cashback del mes, por programa. */
    val rewards: List<RewardTotal> = emptyList(),
)

object DashboardCalculator {
    fun calculate(
        transactions: List<Transaction>, payments: List<Payment>,
        now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault(),
        cards: List<CreditCard> = emptyList(),
        /** Mes del resumen de consumo; lo que se debe hoy y la actividad anual no cambian con él. */
        month: YearMonth? = null,
        dollar: DollarTable = DollarTable(),
    ): DashboardSummary {
        val thisMonth = YearMonth.from(Instant.ofEpochMilli(now).atZone(zone))
        val current = month?.takeIf { it < thisMonth } ?: thisMonth
        val purchases = transactions.filter { it.date <= now }
        val allocations = PaymentAllocationCalculator.allocate(transactions, payments, now)
        // Lo que de verdad se gastó: las devoluciones y bonificaciones ya no cuentan.
        val spending = NetSpending.entries(transactions, payments, now)
        fun monthOf(s: Spend): YearMonth = YearMonth.from(Instant.ofEpochMilli(s.date).atZone(zone))
        val totals = spending.groupBy(::monthOf).mapValues { (_, list) -> MoneyMath.sumMajor(list.map { it.amount }).coerceAtLeast(0.0) }
        val formatter = java.time.format.DateTimeFormatter.ofPattern("MMM yy", java.util.Locale.forLanguageTag("es-MX"))
        val isCurrent = current == thisMonth
        // Un mes terminado se cuenta completo y se compara contra el anterior completo.
        val lastDay = if (isCurrent) Instant.ofEpochMilli(now).atZone(zone).toLocalDate() else current.atEndOfMonth()
        val monthPurchases = spending.filter { monthOf(it) == current }
        val effectivePayments = payments.filter { it.date <= now }
        val paymentsByMonth = effectivePayments.filter { it.isPayment }.groupBy { YearMonth.from(Instant.ofEpochMilli(it.date).atZone(zone)) }
            .mapValues { (_, list) -> MoneyMath.sumMajor(list.map { it.amount }) }
        val priorEnd = if (isCurrent) lastDay.minusMonths(1) else current.minusMonths(1).atEndOfMonth()
        val priorStart = current.minusMonths(1).atDay(1)
        val bought = monthPurchases.filter { it.transaction != null && it.amount > 0 }
        val sortedAmounts = bought.map { it.amount }.sorted()
        val active = purchases.map { ActiveExpense(it, allocations.getValue(it.id).remainingAmount, allocations.getValue(it.id).refunded) }
            .filter { it.remaining > 0.005 }.sortedByDescending { it.remaining }
        val daily = monthPurchases.groupBy { Instant.ofEpochMilli(it.date).atZone(zone).dayOfMonth }
        fun cumulative(byDay: Map<Int, List<Spend>>, days: Int): List<ConsumptionBucket> {
            var minor = 0L
            return (1..days).map { day ->
                minor += MoneyMath.sumMinor(byDay[day].orEmpty().map { it.amount })
                ConsumptionBucket(day.toString(), MoneyMath.fromMinor(minor.coerceAtLeast(0L)))
            }
        }
        val previous = current.minusMonths(1)
        val previousDaily = spending.filter { monthOf(it) == previous }
            .groupBy { Instant.ofEpochMilli(it.date).atZone(zone).dayOfMonth }
        val transactionsByCard = transactions.groupBy { it.cardId }
        val paymentsByCard = payments.groupBy { it.cardId }
        return DashboardSummary(
            active = active,
            recent = purchases.sortedByDescending { it.date }.take(5),
            months = (5 downTo 0).map { current.minusMonths(it.toLong()) }.map { ConsumptionBucket(it.format(formatter), totals[it] ?: 0.0) },
            categories = monthPurchases.groupBy { it.category }
                .map { (category, list) -> ConsumptionBucket(category, MoneyMath.sumMajor(list.map { it.amount })) }
                .filter { it.amount > 0 }.sortedByDescending { it.amount },
            monthTotal = totals[current] ?: 0.0,
            previousMonthTotal = totals[current.minusMonths(1)] ?: 0.0,
            generalPayments = MoneyMath.sumMajor(effectivePayments.filter { it.isPayment && it.transactionId == null }.map { it.amount }),
            // Doce meses hasta el elegido y los que hay de ahí a hoy: al consultar uno viejo la gráfica sigue completa.
            activity = (11 + ChronoUnit.MONTHS.between(current, thisMonth).toInt() downTo 0).map { thisMonth.minusMonths(it.toLong()) }.map {
                MonthlyActivity(it.format(formatter), totals[it] ?: 0.0, paymentsByMonth[it] ?: 0.0)
            },
            dailyCumulative = cumulative(daily, lastDay.dayOfMonth),
            previousDailyCumulative = cumulative(previousDaily, previous.lengthOfMonth()),
            cards = cards.map { card -> DashboardCard(card, FinanceCalculator.calculate(card,
                transactionsByCard[card.id].orEmpty(), paymentsByCard[card.id].orEmpty(), now)) },
            monthLabel = current.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.forLanguageTag("es-MX"))),
            elapsedDays = lastDay.dayOfMonth,
            paymentsThisMonth = paymentsByMonth[current] ?: 0.0,
            previousComparableTotal = MoneyMath.sumMajor(spending.filter {
                val date = Instant.ofEpochMilli(it.date).atZone(zone).toLocalDate()
                date >= priorStart && date <= priorEnd
            }.map { it.amount }).coerceAtLeast(0.0),
            purchaseCount = bought.size,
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
            isCurrentMonth = isCurrent,
            refundsThisMonth = MoneyMath.sumMajor(monthPurchases.map { it.refunded }),
            tags = monthPurchases.filter { it.amount > 0 }.flatMap { spend -> spend.transaction?.tagList.orEmpty().map { it to spend.amount } }
                .groupBy({ it.first }, { it.second }).map { (tag, amounts) -> ConsumptionBucket(tag, MoneyMath.sumMajor(amounts)) }
                .sortedByDescending { it.amount },
            owedBy = SharedPurchases.owed(purchases.map { allocations.getValue(it.id) }),
            rewards = RewardsCalculator.byProgram(cards, spending, current, dollar, zone),
        )
    }
}
