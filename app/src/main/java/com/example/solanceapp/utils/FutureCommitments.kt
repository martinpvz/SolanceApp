package com.example.solanceapp.utils

import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.RecurringExpense
import com.example.solanceapp.data.model.Transaction
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** Lo que una tarjeta pedirá en un mes. */
data class CardCommitment(val card: CreditCard, val dueDate: Long, val regular: Double, val msi: Double, val subscriptions: Double) {
    val total: Double get() = MoneyMath.sumMajor(listOf(regular, msi, subscriptions))
}

data class MonthCommitment(val month: YearMonth, val cards: List<CardCommitment>) {
    val regular: Double get() = MoneyMath.sumMajor(cards.map { it.regular })
    val msi: Double get() = MoneyMath.sumMajor(cards.map { it.msi })
    val subscriptions: Double get() = MoneyMath.sumMajor(cards.map { it.subscriptions })
    val total: Double get() = MoneyMath.sumMajor(cards.map { it.total })
}

/** Compra a meses que sigue viva y el mes en que se paga su última mensualidad. */
data class MsiPlan(val transaction: Transaction, val card: CreditCard, val monthly: Double, val remaining: Double, val monthsLeft: Int, val lastMonth: YearMonth)

data class Projection(val months: List<MonthCommitment> = emptyList(), val plans: List<MsiPlan> = emptyList()) {
    /** Primer mes sin mensualidades; nulo si no hay o si siguen más allá de lo que se muestra. */
    val freeMonth: YearMonth?
        get() = months.indexOfLast { it.msi > 0 }.takeIf { it >= 0 && it < months.lastIndex }?.let { months[it + 1].month }
}

/**
 * Pagos de los próximos meses con lo que ya está comprado, más las suscripciones activas.
 * Cada importe cae en el mes de su fecha límite de pago. Un pago adelantado cubre primero lo que vence antes.
 */
object FutureCommitments {
    fun project(
        cards: List<CreditCard>, transactions: List<Transaction>, payments: List<Payment>, recurring: List<RecurringExpense>,
        months: Int = 12, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault(),
    ): Projection {
        val first = YearMonth.from(Instant.ofEpochMilli(now).atZone(zone))
        val range = List(months) { first.plusMonths(it.toLong()) }
        val byMonth = range.associateWith { mutableListOf<CardCommitment>() }
        val purchasesByCard = transactions.filter { it.date <= now }.groupBy { it.cardId }
        val paymentsByCard = payments.groupBy { it.cardId }
        cards.forEach { card ->
            val purchases = purchasesByCard[card.id].orEmpty()
            val paid = paymentsByCard[card.id].orEmpty()
            val subscriptions = subscriptionsByMonth(card, recurring, range.last(), zone)
            var period = BillingPeriodUtils.getCurrentBillingPeriodAt(card.cutoffDay, card.paymentDueDay, now)
            var previous = 0L
            while (true) {
                val month = YearMonth.from(Instant.ofEpochMilli(period.paymentDueDate).atZone(zone))
                if (month > range.last()) break
                val due = FinanceCalculator.dueThroughMinor(card, purchases, paid, period, now)
                val here = (due - previous).coerceAtLeast(0L)
                previous = due
                val msi = minOf(here, FinanceCalculator.installmentsInMinor(card, purchases, paid, period, now))
                val entry = CardCommitment(card, period.paymentDueDate, MoneyMath.fromMinor(here - msi), MoneyMath.fromMinor(msi), subscriptions[month] ?: 0.0)
                if (entry.total > 0) byMonth[month]?.add(entry)
                period = BillingPeriodUtils.getPeriodForTransaction(period.endDate + 1, card.cutoffDay, card.paymentDueDay)
            }
        }
        return Projection(
            range.map { month -> MonthCommitment(month, byMonth.getValue(month).sortedByDescending { it.total }) },
            plans(cards, transactions, payments, now, zone),
        )
    }

    /** Mes en que se paga la mensualidad número [number] de una compra. */
    fun installmentMonth(transaction: Transaction, card: CreditCard, number: Int, zone: ZoneId = ZoneId.systemDefault()): YearMonth {
        val period = BillingPeriodUtils.getPeriodForTransaction(transaction.date, card.cutoffDay, card.paymentDueDay)
        return YearMonth.from(Instant.ofEpochMilli(period.paymentDueDate).atZone(zone)).plusMonths(number - 1L)
    }

    private fun plans(cards: List<CreditCard>, transactions: List<Transaction>, payments: List<Payment>, now: Long, zone: ZoneId): List<MsiPlan> {
        val byId = cards.associateBy { it.id }
        val allocations = PaymentAllocationCalculator.allocate(transactions, payments, now)
        return transactions.filter { it.isInstallment && it.installmentMonths > 0 && it.date <= now }.mapNotNull { purchase ->
            val card = byId[purchase.cardId] ?: return@mapNotNull null
            val allocation = allocations.getValue(purchase.id)
            val unpaid = InstallmentManager.nextUnpaidMonthAmounts(purchase, allocation.totalPaid, allocation.refunded)
            if (unpaid.isEmpty()) return@mapNotNull null
            MsiPlan(purchase, card, InstallmentManager.getInstallmentTargetAmount(purchase, 1), allocation.remainingAmount, unpaid.size,
                installmentMonth(purchase, card, InstallmentManager.lastBilledMonth(purchase, allocation.refunded), zone))
        }.sortedBy { it.lastMonth }
    }

    private fun subscriptionsByMonth(card: CreditCard, recurring: List<RecurringExpense>, last: YearMonth, zone: ZoneId): Map<YearMonth, Double> =
        recurring.filter { it.cardId == card.id && it.active }.flatMap { expense ->
            RecurringPlanner.occurrences(expense, LocalDate.ofEpochDay(expense.nextDate), last.atEndOfMonth()).map { day ->
                val charged = day.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
                val due = BillingPeriodUtils.getPeriodForTransaction(charged, card.cutoffDay, card.paymentDueDay).paymentDueDate
                YearMonth.from(Instant.ofEpochMilli(due).atZone(zone)) to expense.amount
            }
        }.groupBy({ it.first }, { it.second }).mapValues { MoneyMath.sumMajor(it.value) }
}
