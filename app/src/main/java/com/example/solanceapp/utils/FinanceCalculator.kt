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
    /** Solo pagos: lo devuelto o bonificado va en [openCycleRefunds]. */
    val openCyclePayments: Double,
    val openCycleRefunds: Double = 0.0,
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
 * - Una devolución ligada, en cambio, solo baja lo facturado de su propia compra: la de una compra a
 *   meses cancela primero las mensualidades que faltan por cobrar, y la de una compra que aún no
 *   corta no reduce un corte ya cerrado.
 */
object FinanceCalculator {

    fun calculate(
        card: CreditCard,
        transactions: List<Transaction>,
        payments: List<Payment>,
        asOfMillis: Long = System.currentTimeMillis(),
    ): CardFinancialSnapshot {
        val chargesMinor = MoneyMath.sumMinor(transactions.filter { it.date <= asOfMillis }.map { it.amount })
        val paymentsMinor = MoneyMath.sumMinor(payments.filter { it.date <= asOfMillis }.map { it.amount })
        val signedBalanceMinor = chargesMinor - paymentsMinor
        val currentBalanceMinor = signedBalanceMinor.coerceAtLeast(0L)
        val creditBalanceMinor = (-signedBalanceMinor).coerceAtLeast(0L)
        val limitMinor = MoneyMath.toMinor(card.creditLimit)
        val rawAvailableMinor = limitMinor - currentBalanceMinor + creditBalanceMinor
        val statementPeriod = BillingPeriodUtils.getCurrentBillingPeriodAt(card.cutoffDay, card.paymentDueDay, asOfMillis)
        val openPeriod = BillingPeriodUtils.getOpenBillingPeriodAt(card.cutoffDay, card.paymentDueDay, asOfMillis)
        val ledger = Ledger(card, transactions, payments)
        val cycle = ledger.movements(openPeriod, asOfMillis)
        val general = ledger.general.filter { it.date in openPeriod.startDate..minOf(openPeriod.endDate, asOfMillis) }

        return CardFinancialSnapshot(
            currentBalance = MoneyMath.fromMinor(currentBalanceMinor),
            creditBalance = MoneyMath.fromMinor(creditBalanceMinor),
            availableCredit = MoneyMath.fromMinor(rawAvailableMinor.coerceAtLeast(0L)),
            overLimitAmount = MoneyMath.fromMinor((-rawAvailableMinor).coerceAtLeast(0L)),
            usagePercentage = if (limitMinor > 0L) {
                (currentBalanceMinor.toDouble() * 100.0 / limitMinor.toDouble()).toFloat()
            } else {
                0f
            },
            nextStatement = statement(ledger, statementPeriod, asOfMillis),
            openCycle = openPeriod,
            openCycleCharges = MoneyMath.fromMinor(cycle.charges.values.sum()),
            openCyclePayments = MoneyMath.sumMajor(general.filter { it.isPayment }.map { it.amount }),
            openCycleRefunds = MoneyMath.fromMinor(
                cycle.refunds.values.sum() + MoneyMath.sumMinor(general.filterNot { it.isPayment }.map { it.amount })
            ),
        )
    }

    fun calculateStatement(
        card: CreditCard,
        transactions: List<Transaction>,
        payments: List<Payment>,
        period: BillingPeriod,
        asOfMillis: Long,
    ): StatementSnapshot = statement(Ledger(card, transactions, payments), period, asOfMillis)

    private fun statement(ledger: Ledger, period: BillingPeriod, asOfMillis: Long): StatementSnapshot {
        val close = minOf(period.endDate, asOfMillis)
        val closingBalanceMinor = ledger.balance(period, close, close).coerceAtLeast(0L)
        val remainingMinor = ledger.balance(period, close, asOfMillis).coerceIn(0L, closingBalanceMinor)
        return StatementSnapshot(
            period = period,
            isClosed = asOfMillis > period.endDate,
            chargesInPeriod = MoneyMath.fromMinor(ledger.movements(period, asOfMillis).charges.values.sum()),
            closingBalance = MoneyMath.fromMinor(closingBalanceMinor),
            // Todo lo que bajó este corte después de cerrar, sin contar lo que pertenece al siguiente.
            paymentsAfterClose = MoneyMath.fromMinor(ledger.balance(period, close, close) - ledger.balance(period, close, asOfMillis)),
            amountToAvoidInterest = MoneyMath.fromMinor(remainingMinor),
        )
    }

    /** Lo facturado hasta el corte de [period] menos lo ya pagado: lo que habrá que cubrir si no se paga nada más. */
    fun dueThroughMinor(card: CreditCard, transactions: List<Transaction>, payments: List<Payment>, period: BillingPeriod, now: Long): Long =
        Ledger(card, transactions, payments).balance(period, period.endDate, now).coerceAtLeast(0L)

    /** Saldo al corte de [period]; negativo si quedó a favor. */
    fun signedBalanceAt(card: CreditCard, transactions: List<Transaction>, payments: List<Payment>, period: BillingPeriod): Double =
        MoneyMath.fromMinor(Ledger(card, transactions, payments).balance(period, period.endDate, period.endDate))

    /** Mensualidades MSI que caen en ese corte, sin las que canceló una devolución. */
    fun installmentsInMinor(card: CreditCard, transactions: List<Transaction>, payments: List<Payment>, period: BillingPeriod, now: Long): Long =
        Ledger(card, transactions, payments).run { transactions.filter { it.isInstallment }.sumOf { installmentIn(it, period, now) } }

    /** Cargos del corte por compra, y lo que cada devolución ligada le quitó. En centavos. */
    class Movements(val charges: Map<Long, Long>, val refunds: Map<Long, Long>)

    fun movementsIn(card: CreditCard, transactions: List<Transaction>, payments: List<Payment>, period: BillingPeriod): Movements =
        Ledger(card, transactions, payments).movements(period, period.endDate)

    private class Ledger(private val card: CreditCard, private val transactions: List<Transaction>, payments: List<Payment>) {
        private val refunds: Map<Long, List<Payment>>
        /** Lo que se abona a la cuenta completa. */
        val general: List<Payment>

        init {
            val known = transactions.mapTo(HashSet()) { it.id }
            val (linked, rest) = payments.partition { !it.isPayment && it.transactionId in known }
            refunds = linked.groupBy { it.transactionId!! }.mapValues { (_, list) -> list.sortedWith(compareBy({ it.date }, { it.id })) }
            general = rest
        }

        private fun refunded(purchase: Transaction, through: Long): Long =
            refunds[purchase.id]?.sumOf { if (it.date <= through) MoneyMath.toMinor(it.amount) else 0L } ?: 0L

        /** Mensualidades cobradas hasta el corte de [period]. */
        private fun billedMonths(purchase: Transaction, period: BillingPeriod): Int =
            (monthsBetween(BillingPeriodUtils.getPeriodForTransaction(purchase.date, card.cutoffDay, card.paymentDueDay), period) + 1)
                .coerceIn(0, purchase.installmentMonths)

        private fun scheduled(purchase: Transaction, months: Int): Long =
            (1..months).sumOf { MoneyMath.toMinor(InstallmentManager.getInstallmentTargetAmount(purchase, it)) }

        /** Lo cobrado de una compra sin pasar de lo que sigue costando. */
        private fun net(purchase: Transaction, billed: Long, through: Long): Long =
            minOf(billed, MoneyMath.toMinor(purchase.amount) - refunded(purchase, through))

        private fun billed(purchase: Transaction, period: BillingPeriod, close: Long): Long = when {
            purchase.date > close -> 0L
            !purchase.isInstallment -> MoneyMath.toMinor(purchase.amount)
            else -> scheduled(purchase, billedMonths(purchase, period))
        }

        /** Lo cobrado al corte menos los pagos y devoluciones hechos hasta [through]. */
        fun balance(period: BillingPeriod, close: Long, through: Long): Long =
            transactions.sumOf { net(it, billed(it, period, close), through) } -
                MoneyMath.sumMinor(general.filter { it.date <= through }.map { it.amount })

        fun installmentIn(purchase: Transaction, period: BillingPeriod, through: Long): Long {
            val months = billedMonths(purchase, period)
            if (months == 0) return 0L
            val before = InstallmentManager.getInstallmentMonthForPeriod(purchase, period, card.cutoffDay, card.paymentDueDay)?.let { it - 1 } ?: return 0L
            return (net(purchase, scheduled(purchase, months), through) - net(purchase, scheduled(purchase, before), through)).coerceAtLeast(0L)
        }

        fun movements(period: BillingPeriod, asOf: Long): Movements {
            val end = minOf(period.endDate, asOf)
            val charges = LinkedHashMap<Long, Long>()
            val credits = LinkedHashMap<Long, Long>()
            transactions.filter { it.date <= asOf }.forEach { purchase ->
                val charge = when {
                    purchase.isInstallment -> installmentIn(purchase, period, period.startDate - 1)
                    BillingPeriodUtils.isWithinBillingWindow(purchase.date, period) -> MoneyMath.toMinor(purchase.amount)
                    else -> 0L
                }
                if (charge > 0L) charges[purchase.id] = charge
                val total = billed(purchase, period, period.endDate)
                val amount = MoneyMath.toMinor(purchase.amount)
                // Se acumula una por una: dos devoluciones del mismo día son dos renglones.
                var returned = refunded(purchase, period.startDate - 1)
                var left = minOf(total, amount - returned)
                refunds[purchase.id].orEmpty().filter { it.date in period.startDate..end }.forEach { refund ->
                    returned += MoneyMath.toMinor(refund.amount)
                    val after = minOf(total, amount - returned)
                    if (left > after) credits[refund.id] = (credits[refund.id] ?: 0L) + left - after
                    left = after
                }
            }
            return Movements(charges, credits)
        }
    }

    private fun monthsBetween(from: BillingPeriod, to: BillingPeriod): Int {
        val fromCal = Calendar.getInstance().apply { timeInMillis = from.endDate }
        val toCal = Calendar.getInstance().apply { timeInMillis = to.endDate }
        return (toCal.get(Calendar.YEAR) - fromCal.get(Calendar.YEAR)) * 12 +
            toCal.get(Calendar.MONTH) - fromCal.get(Calendar.MONTH)
    }
}
