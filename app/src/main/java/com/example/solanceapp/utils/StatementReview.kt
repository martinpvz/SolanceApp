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
        val movements = FinanceCalculator.movementsIn(card, transactions, payments, period)
        val charges = transactions.mapNotNull { purchase ->
            val charge = MoneyMath.fromMinor(movements.charges[purchase.id] ?: return@mapNotNull null)
            val month = InstallmentManager.getInstallmentMonthForPeriod(purchase, period, card.cutoffDay, card.paymentDueDay)
            StatementLine("t${purchase.id}", purchase.description,
                if (month != null) "Mensualidad $month de ${purchase.installmentMonths}" else FormatUtils.formatDayMonth(purchase.date), purchase.date, charge, purchase.category)
        }
        val credits = payments.filter { it.date in period.startDate..period.endDate }.mapNotNull {
            // De lo devuelto en una compra a meses, en este corte solo baja lo que ya se había cobrado.
            val amount = if (it.isPayment || it.transactionId !in names) it.amount
            else MoneyMath.fromMinor(movements.refunds[it.id] ?: return@mapNotNull null)
            StatementLine("p${it.id}", it.transactionId?.let(names::get)?.let { name -> "${it.kind.label}: $name" } ?: it.kind.label,
                FormatUtils.formatDayMonth(it.date) + if (amount < it.amount) " · el resto canceló mensualidades" else "", it.date, -amount)
        }
        // Se cuenta con signo: un saldo a favor del corte anterior también baja lo que se debe.
        val before = MoneyMath.toMinor(FinanceCalculator.signedBalanceAt(card, transactions, payments, period))
        val lines = (charges + credits).sortedByDescending { it.date }
        return StatementReview(period, MoneyMath.fromMinor(before - MoneyMath.sumMinor(lines.map { it.amount })), lines, MoneyMath.fromMinor(before.coerceAtLeast(0L)))
    }

    fun isBalanced(difference: Double): Boolean = abs(MoneyMath.toMinor(difference)) == 0L
}
