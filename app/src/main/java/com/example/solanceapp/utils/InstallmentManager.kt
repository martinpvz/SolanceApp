package com.example.solanceapp.utils

import com.example.solanceapp.data.model.Transaction

/** Reglas puras para planes de Meses Sin Intereses. */
object InstallmentManager {

    /** Determina qué número de cuota corresponde al periodo dado. */
    fun getInstallmentMonthForPeriod(
        transaction: Transaction,
        period: BillingPeriod,
        cutoffDay: Int,
        paymentDueDay: Int,
    ): Int? {
        if (!transaction.isInstallment || transaction.installmentMonths <= 0) return null

        val purchasePeriod = BillingPeriodUtils.getPeriodForTransaction(
            transaction.date,
            cutoffDay,
            paymentDueDay,
        )
        val monthsPassed = monthsBetweenPeriods(purchasePeriod, period)
        val monthNumber = monthsPassed + 1
        return monthNumber.takeIf { it in 1..transaction.installmentMonths }
    }

    /** Mensualidades cobradas hasta el corte de [period]. */
    fun billedMonths(transaction: Transaction, period: BillingPeriod, cutoffDay: Int, paymentDueDay: Int): Int =
        (monthsBetweenPeriods(BillingPeriodUtils.getPeriodForTransaction(transaction.date, cutoffDay, paymentDueDay), period) + 1)
            .coerceIn(0, transaction.installmentMonths)

    fun getInstallmentTargetAmount(transaction: Transaction, monthNumber: Int): Double {
        if (!transaction.isInstallment || transaction.installmentMonths <= 0) return 0.0
        return MoneyMath.installmentAmount(
            transaction.amount,
            transaction.installmentMonths,
            monthNumber,
        )
    }

    /**
     * Distribuye el total conciliado contra las mensualidades en orden. Esta es
     * la vista correcta cuando parte del pago fue general y no tiene registros
     * [InstallmentPayment] asociados directamente a la compra.
     * Lo devuelto ([refunded], ya incluido en [totalPaid]) cancela desde la última hacia atrás.
     */
    fun appliedInstallmentAmounts(transaction: Transaction, totalPaid: Double, refunded: Double = 0.0): List<Double> {
        if (!transaction.isInstallment || transaction.installmentMonths <= 0) return emptyList()
        val covered = MoneyMath.toMinor(totalPaid).coerceIn(0L, MoneyMath.toMinor(transaction.amount))
        var back = MoneyMath.toMinor(refunded).coerceIn(0L, covered)
        var front = covered - back
        val targets = targetsMinor(transaction)
        val applied = LongArray(targets.size)
        for (index in targets.indices.reversed()) applied[index] = minOf(back, targets[index]).also { back -= it }
        for (index in targets.indices) minOf(front, targets[index] - applied[index]).let { applied[index] += it; front -= it }
        return applied.map(MoneyMath::fromMinor)
    }

    fun nextUnpaidMonthAmounts(transaction: Transaction, totalPaid: Double, refunded: Double = 0.0): List<Double> {
        val targets = targetsMinor(transaction)
        return appliedInstallmentAmounts(transaction, totalPaid, refunded).mapIndexedNotNull { index, paid ->
            (targets[index] - MoneyMath.toMinor(paid)).takeIf { it > 0L }?.let(MoneyMath::fromMinor)
        }
    }

    fun fullyPaidMonths(transaction: Transaction, totalPaid: Double, refunded: Double = 0.0): Int {
        val targets = targetsMinor(transaction)
        return appliedInstallmentAmounts(transaction, totalPaid, refunded)
            .withIndex().count { (index, paid) -> MoneyMath.toMinor(paid) >= targets[index] }
    }

    /** Última mensualidad que se cobrará; las siguientes ya las canceló una devolución. */
    fun lastBilledMonth(transaction: Transaction, refunded: Double): Int {
        var left = MoneyMath.toMinor(transaction.amount) - MoneyMath.toMinor(refunded)
        return targetsMinor(transaction).indexOfFirst { target -> left -= target; left <= 0L }.let { if (it < 0) transaction.installmentMonths else it + 1 }
    }

    private fun targetsMinor(transaction: Transaction): List<Long> =
        (1..transaction.installmentMonths).map { MoneyMath.toMinor(getInstallmentTargetAmount(transaction, it)) }

    private fun monthsBetweenPeriods(from: BillingPeriod, to: BillingPeriod): Int {
        val fromCalendar = java.util.Calendar.getInstance().apply { timeInMillis = from.endDate }
        val toCalendar = java.util.Calendar.getInstance().apply { timeInMillis = to.endDate }
        return (toCalendar.get(java.util.Calendar.YEAR) - fromCalendar.get(java.util.Calendar.YEAR)) * 12 +
            toCalendar.get(java.util.Calendar.MONTH) - fromCalendar.get(java.util.Calendar.MONTH)
    }
}
