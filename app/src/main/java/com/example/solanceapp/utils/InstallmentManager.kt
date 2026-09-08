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
     */
    fun appliedInstallmentAmounts(transaction: Transaction, totalPaid: Double): List<Double> {
        if (!transaction.isInstallment || transaction.installmentMonths <= 0) return emptyList()
        var remainingPaidMinor = minOf(
            MoneyMath.toMinor(totalPaid),
            MoneyMath.toMinor(transaction.amount),
        ).coerceAtLeast(0L)

        return (1..transaction.installmentMonths).map { month ->
            val targetMinor = MoneyMath.toMinor(getInstallmentTargetAmount(transaction, month))
            val appliedMinor = minOf(remainingPaidMinor, targetMinor)
            remainingPaidMinor -= appliedMinor
            MoneyMath.fromMinor(appliedMinor)
        }
    }

    fun nextUnpaidMonthAmounts(transaction: Transaction, totalPaid: Double): List<Double> {
        val applied = appliedInstallmentAmounts(transaction, totalPaid)
        return applied.mapIndexedNotNull { index, paid ->
            val targetMinor = MoneyMath.toMinor(getInstallmentTargetAmount(transaction, index + 1))
            val pendingMinor = (targetMinor - MoneyMath.toMinor(paid)).coerceAtLeast(0L)
            pendingMinor.takeIf { it > 0L }?.let(MoneyMath::fromMinor)
        }
    }

    fun fullyPaidMonths(transaction: Transaction, totalPaid: Double): Int =
        appliedInstallmentAmounts(transaction, totalPaid)
            .mapIndexed { index, paid ->
                MoneyMath.toMinor(paid) >= MoneyMath.toMinor(
                    getInstallmentTargetAmount(transaction, index + 1)
                )
            }
            .count { it }

    private fun monthsBetweenPeriods(from: BillingPeriod, to: BillingPeriod): Int {
        val fromCalendar = java.util.Calendar.getInstance().apply { timeInMillis = from.endDate }
        val toCalendar = java.util.Calendar.getInstance().apply { timeInMillis = to.endDate }
        return (toCalendar.get(java.util.Calendar.YEAR) - fromCalendar.get(java.util.Calendar.YEAR)) * 12 +
            toCalendar.get(java.util.Calendar.MONTH) - fromCalendar.get(java.util.Calendar.MONTH)
    }
}
