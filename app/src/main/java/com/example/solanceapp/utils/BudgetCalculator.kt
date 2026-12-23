package com.example.solanceapp.utils

import com.example.solanceapp.data.model.CategoryBudget
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

data class BudgetStatus(val category: String, val limit: Double, val spent: Double) {
    val progress: Float get() = if (limit > 0) (spent / limit).toFloat() else 0f
    val remaining: Double get() = MoneyMath.normalize(limit - spent)

    /** 0 mientras hay margen, 80 al acercarse y 100 al llegar al tope. */
    val level: Int
        get() = when {
            MoneyMath.toMinor(spent) >= MoneyMath.toMinor(limit) -> 100
            MoneyMath.toMinor(spent) * 10 >= MoneyMath.toMinor(limit) * 8 -> 80
            else -> 0
        }
}

/** Gasto del mes por categoría. Una compra a meses cuenta completa en el mes en que se hizo, igual que en Análisis. */
object BudgetCalculator {
    fun statuses(
        budgets: List<CategoryBudget>,
        transactions: List<Transaction>,
        month: YearMonth = YearMonth.now(),
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
        /** Para descontar devoluciones y bonificaciones. */
        payments: List<Payment> = emptyList(),
    ): List<BudgetStatus> {
        val spent = NetSpending.entries(transactions, payments, now)
            .filter { YearMonth.from(Instant.ofEpochMilli(it.date).atZone(zone)) == month }
            .groupBy { it.category }.mapValues { (_, list) -> MoneyMath.sumMajor(list.map { it.amount }).coerceAtLeast(0.0) }
        return budgets.map { BudgetStatus(it.category, it.monthlyLimit, spent[it.category] ?: 0.0) }
            .sortedByDescending { it.progress }
    }

    /** Presupuestos que acaban de cruzar un umbral que todavía no se ha avisado este mes. */
    fun pendingAlerts(budgets: List<CategoryBudget>, statuses: List<BudgetStatus>, month: YearMonth = YearMonth.now()): List<BudgetStatus> {
        val byCategory = budgets.associateBy { it.category }
        return statuses.filter { status ->
            val budget = byCategory[status.category] ?: return@filter false
            val alerted = if (budget.alertedMonth == month.toString()) budget.alertedLevel else 0
            status.level > alerted
        }
    }
}
