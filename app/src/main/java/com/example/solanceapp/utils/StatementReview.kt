package com.example.solanceapp.utils

import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import kotlin.math.abs

/** Renglón del estado de cuenta. [amount] es negativo si baja lo que se debe. */
data class StatementLine(val key: String, val title: String, val detail: String, val date: Long, val amount: Double, val category: String? = null)

/** Lo que Solance espera ver en el estado de cuenta de un corte. */
data class StatementReview(val period: BillingPeriod, val previousBalance: Double, val lines: List<StatementLine>, val total: Double) {
    /** Lo que dice el banco menos lo que dice Solance. */
    fun difference(bankTotal: Double): Double = MoneyMath.normalize(bankTotal - total)

    /** Renglón sin palomear que explica solo la diferencia: probablemente el banco no lo tiene. */
    fun explains(bankTotal: Double, checked: Set<String>): StatementLine? {
        val difference = MoneyMath.toMinor(difference(bankTotal))
        return lines.firstOrNull { difference != 0L && it.key !in checked && MoneyMath.toMinor(it.amount) == -difference }
    }
}

object StatementReviewer {
    fun build(card: CreditCard, transactions: List<Transaction>, payments: List<Payment>, period: BillingPeriod): StatementReview {
        val names = transactions.associate { it.id to it.description }
        val charges = transactions.mapNotNull { purchase ->
            if (purchase.isInstallment) {
                val month = InstallmentManager.getInstallmentMonthForPeriod(purchase, period, card.cutoffDay, card.paymentDueDay) ?: return@mapNotNull null
                StatementLine("t${purchase.id}", purchase.description, "Mensualidad $month de ${purchase.installmentMonths}", purchase.date,
                    InstallmentManager.getInstallmentTargetAmount(purchase, month), purchase.category)
            } else if (BillingPeriodUtils.isWithinBillingWindow(purchase.date, period)) {
                StatementLine("t${purchase.id}", purchase.description, FormatUtils.formatDayMonth(purchase.date), purchase.date, purchase.amount, purchase.category)
            } else null
        }
        val credits = payments.filter { it.date in period.startDate..period.endDate }.map {
            StatementLine("p${it.id}", it.transactionId?.let(names::get)?.let { name -> "${it.kind.label}: $name" } ?: it.kind.label,
                FormatUtils.formatDayMonth(it.date), it.date, -it.amount)
        }
        // Se cuenta con signo: un saldo a favor del corte anterior también baja lo que se debe.
        val before = MoneyMath.toMinor(FinanceCalculator.signedBalanceAt(card, transactions, payments, period))
        val lines = (charges + credits).sortedByDescending { it.date }
        return StatementReview(period, MoneyMath.fromMinor(before - MoneyMath.sumMinor(lines.map { it.amount })), lines, MoneyMath.fromMinor(before.coerceAtLeast(0L)))
    }

    fun isBalanced(difference: Double): Boolean = abs(MoneyMath.toMinor(difference)) == 0L
}
