package com.example.solanceapp.utils

import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import java.util.Calendar

/** Resultado financiero único consumido por Home y Detalle de tarjeta. */
data class CardFinancialSnapshot(
    val currentBalance: Double,
    val creditBalance: Double,
    val availableCredit: Double,
    val overLimitAmount: Double,
    val usagePercentage: Float,
    val nextStatement: StatementSnapshot,
    val openCycle: BillingPeriod,
    val openCycleCharges: Double,
    val openCyclePayments: Double,
) {
    /** Crédito que queda; negativo si ya se rebasó el límite. */
    val creditLeft: Double get() = MoneyMath.normalize(availableCredit - overLimitAmount)
}

data class StatementSnapshot(
    val period: BillingPeriod,
    val isClosed: Boolean,
    val chargesInPeriod: Double,
    val closingBalance: Double,
    val paymentsAfterClose: Double,
    val amountToAvoidInterest: Double,
)

/**
 * Motor puro de contabilidad de tarjeta.
 *
 * - El saldo actual usa compras completas (incluido el principal MSI) menos pagos.
 * - El estado de cuenta factura una compra normal una vez y un MSI por mensualidad.
 * - Los pagos son a nivel cuenta; transactionId es solo contexto visual/asignación MSI.
 */
object FinanceCalculator {

    fun calculate(
        card: CreditCard,
        transactions: List<Transaction>,
        payments: List<Payment>,
        asOfMillis: Long = System.currentTimeMillis(),
    ): CardFinancialSnapshot {
        val effectiveTransactions = transactions.filter { it.date <= asOfMillis }
        val effectivePayments = payments.filter { it.date <= asOfMillis }

        val chargesMinor = MoneyMath.sumMinor(effectiveTransactions.map { it.amount })
        val paymentsMinor = MoneyMath.sumMinor(effectivePayments.map { it.amount })
        val signedBalanceMinor = chargesMinor - paymentsMinor
        val currentBalanceMinor = signedBalanceMinor.coerceAtLeast(0L)
        val creditBalanceMinor = (-signedBalanceMinor).coerceAtLeast(0L)
        val limitMinor = MoneyMath.toMinor(card.creditLimit)
        val rawAvailableMinor = limitMinor - currentBalanceMinor + creditBalanceMinor
        val overLimitMinor = (-rawAvailableMinor).coerceAtLeast(0L)
        val availableMinor = rawAvailableMinor.coerceAtLeast(0L)

        val statementPeriod = BillingPeriodUtils.getCurrentBillingPeriodAt(
            card.cutoffDay,
            card.paymentDueDay,
            asOfMillis,
        )
        val openPeriod = BillingPeriodUtils.getOpenBillingPeriodAt(
            card.cutoffDay,
            card.paymentDueDay,
            asOfMillis,
        )

        val statement = calculateStatement(
            card,
            transactions,
            payments,
            statementPeriod,
            asOfMillis,
        )
        val openCycleChargesMinor = chargesForPeriodMinor(
            card,
            transactions,
            openPeriod,
            asOfMillis,
        )
        val openCyclePaymentsMinor = MoneyMath.sumMinor(
            effectivePayments
                .filter { it.date in openPeriod.startDate..openPeriod.endDate }
                .map { it.amount }
        )

        return CardFinancialSnapshot(
            currentBalance = MoneyMath.fromMinor(currentBalanceMinor),
            creditBalance = MoneyMath.fromMinor(creditBalanceMinor),
            availableCredit = MoneyMath.fromMinor(availableMinor),
            overLimitAmount = MoneyMath.fromMinor(overLimitMinor),
            usagePercentage = if (limitMinor > 0L) {
                (currentBalanceMinor.toDouble() * 100.0 / limitMinor.toDouble()).toFloat()
            } else {
                0f
            },
            nextStatement = statement,
            openCycle = openPeriod,
            openCycleCharges = MoneyMath.fromMinor(openCycleChargesMinor),
            openCyclePayments = MoneyMath.fromMinor(openCyclePaymentsMinor),
        )
    }

    fun calculateStatement(
        card: CreditCard,
        transactions: List<Transaction>,
        payments: List<Payment>,
        period: BillingPeriod,
        asOfMillis: Long,
    ): StatementSnapshot {
        val effectiveClose = minOf(period.endDate, asOfMillis)
        val billedThroughCloseMinor = transactions.sumOf { transaction ->
            billedAmountThroughPeriodMinor(card, transaction, period, effectiveClose)
        }
        val paymentsThroughCloseMinor = MoneyMath.sumMinor(
            payments.filter { it.date <= effectiveClose }.map { it.amount }
        )
        val closingSignedMinor = billedThroughCloseMinor - paymentsThroughCloseMinor
        val closingBalanceMinor = closingSignedMinor.coerceAtLeast(0L)

        val paymentsAfterCloseMinor = if (asOfMillis > period.endDate) {
            MoneyMath.sumMinor(
                payments.filter { it.date > period.endDate && it.date <= asOfMillis }
                    .map { it.amount }
            )
        } else {
            0L
        }
        val remainingMinor = (closingBalanceMinor - paymentsAfterCloseMinor).coerceAtLeast(0L)

        return StatementSnapshot(
            period = period,
            isClosed = asOfMillis > period.endDate,
            chargesInPeriod = MoneyMath.fromMinor(
                chargesForPeriodMinor(card, transactions, period, asOfMillis)
            ),
            closingBalance = MoneyMath.fromMinor(closingBalanceMinor),
            paymentsAfterClose = MoneyMath.fromMinor(paymentsAfterCloseMinor),
            amountToAvoidInterest = MoneyMath.fromMinor(remainingMinor),
        )
    }

    private fun chargesForPeriodMinor(
        card: CreditCard,
        transactions: List<Transaction>,
        period: BillingPeriod,
        asOfMillis: Long,
    ): Long = transactions.sumOf { transaction ->
        if (transaction.date > asOfMillis) {
            0L
        } else if (transaction.isInstallment) {
            val month = InstallmentManager.getInstallmentMonthForPeriod(
                transaction,
                period,
                card.cutoffDay,
                card.paymentDueDay,
            )
            month?.let {
                MoneyMath.toMinor(InstallmentManager.getInstallmentTargetAmount(transaction, it))
            } ?: 0L
        } else if (transaction.date <= asOfMillis &&
            BillingPeriodUtils.isWithinBillingWindow(transaction.date, period)
        ) {
            MoneyMath.toMinor(transaction.amount)
        } else {
            0L
        }
    }

    /** Lo facturado hasta el corte de [period] menos lo ya pagado: lo que habrá que cubrir si no se paga nada más. */
    fun dueThroughMinor(card: CreditCard, transactions: List<Transaction>, payments: List<Payment>, period: BillingPeriod, now: Long): Long =
        (transactions.sumOf { billedAmountThroughPeriodMinor(card, it, period, period.endDate) } -
            MoneyMath.sumMinor(payments.filter { it.date <= now }.map { it.amount })).coerceAtLeast(0L)

    /** Saldo al corte de [period]; negativo si quedó a favor. */
    fun signedBalanceAt(card: CreditCard, transactions: List<Transaction>, payments: List<Payment>, period: BillingPeriod): Double =
        MoneyMath.fromMinor(transactions.sumOf { billedAmountThroughPeriodMinor(card, it, period, period.endDate) } -
            MoneyMath.sumMinor(payments.filter { it.date <= period.endDate }.map { it.amount }))

    /** Mensualidades MSI que caen en ese corte. */
    fun installmentsInMinor(card: CreditCard, transactions: List<Transaction>, period: BillingPeriod): Long =
        chargesForPeriodMinor(card, transactions.filter { it.isInstallment }, period, Long.MAX_VALUE)

    private fun billedAmountThroughPeriodMinor(
        card: CreditCard,
        transaction: Transaction,
        period: BillingPeriod,
        effectiveClose: Long,
    ): Long {
        if (!transaction.isInstallment) {
            return if (transaction.date <= effectiveClose) MoneyMath.toMinor(transaction.amount) else 0L
        }
        if (transaction.date > effectiveClose || transaction.installmentMonths <= 0) return 0L

        val purchasePeriod = BillingPeriodUtils.getPeriodForTransaction(
            transaction.date,
            card.cutoffDay,
            card.paymentDueDay,
        )
        val billedMonths = (monthsBetween(purchasePeriod, period) + 1)
            .coerceIn(0, transaction.installmentMonths)
        return (1..billedMonths).sumOf { month ->
            MoneyMath.toMinor(InstallmentManager.getInstallmentTargetAmount(transaction, month))
        }
    }

    private fun monthsBetween(from: BillingPeriod, to: BillingPeriod): Int {
        val fromCal = Calendar.getInstance().apply { timeInMillis = from.endDate }
        val toCal = Calendar.getInstance().apply { timeInMillis = to.endDate }
        return (toCal.get(Calendar.YEAR) - fromCal.get(Calendar.YEAR)) * 12 +
            toCal.get(Calendar.MONTH) - fromCal.get(Calendar.MONTH)
    }
}
