package com.example.solanceapp.utils

import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.PaymentKind
import com.example.solanceapp.data.model.Transaction
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class FinanceCalculatorTest {
    private lateinit var previousTimeZone: TimeZone
    private val zone = TimeZone.getTimeZone("America/Mexico_City")

    @Before
    fun setUp() {
        previousTimeZone = TimeZone.getDefault()
        TimeZone.setDefault(zone)
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(previousTimeZone)
    }

    private fun timestamp(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        Calendar.getInstance(zone).apply {
            clear()
            set(year, month - 1, day, hour, 0, 0)
        }.timeInMillis

    private val card = CreditCard(
        id = 1,
        cardNickname = "Prueba",
        cardType = CardType.VISA,
        bankType = BankType.BBVA,
        lastFourDigits = "1234",
        creditLimit = 1_000.0,
        cutoffDay = 2,
        paymentDueDay = 15,
    )

    @Test
    fun `current balance counts full MSI principal and every account payment once`() {
        val transactions = listOf(
            Transaction(id = 1, cardId = 1, description = "Normal", amount = 100.0),
            Transaction(
                id = 2,
                cardId = 1,
                description = "MSI",
                amount = 120.0,
                isInstallment = true,
                installmentMonths = 3,
                installmentMonthlyAmount = 40.0,
            ),
        )
        val payments = listOf(Payment(cardId = 1, amount = 50.0))

        val result = FinanceCalculator.calculate(card, transactions, payments)

        assertEquals(170.0, result.currentBalance, 0.0)
        assertEquals(830.0, result.availableCredit, 0.0)
    }

    @Test
    fun `overpayment is visible as credit balance`() {
        val result = FinanceCalculator.calculate(
            card,
            listOf(Transaction(cardId = 1, description = "Compra", amount = 100.0)),
            listOf(Payment(cardId = 1, amount = 130.0)),
        )

        assertEquals(0.0, result.currentBalance, 0.0)
        assertEquals(30.0, result.creditBalance, 0.0)
        assertEquals(1_030.0, result.availableCredit, 0.0)
    }

    @Test
    fun `MSI statement bills one exact installment and payment after close reduces due`() {
        val purchase = Transaction(
            id = 1,
            cardId = 1,
            description = "Compra MSI",
            amount = 100.0,
            date = timestamp(2024, 9, 1),
            isInstallment = true,
            installmentMonths = 3,
            installmentMonthlyAmount = 33.33,
        )
        val payment = Payment(
            cardId = 1,
            amount = 20.0,
            date = timestamp(2024, 10, 10),
        )

        val result = FinanceCalculator.calculate(
            card,
            listOf(purchase),
            listOf(payment),
            timestamp(2024, 10, 10),
        )

        assertEquals(33.33, result.nextStatement.chargesInPeriod, 0.0)
        assertEquals(66.66, result.nextStatement.closingBalance, 0.0)
        assertEquals(20.0, result.nextStatement.paymentsAfterClose, 0.0)
        assertEquals(46.66, result.nextStatement.amountToAvoidInterest, 0.0)
        assertEquals(80.0, result.currentBalance, 0.0)
    }

    @Test
    fun `final MSI statement absorbs residual cent`() {
        val purchase = Transaction(
            cardId = 1,
            description = "Compra MSI",
            amount = 100.0,
            date = timestamp(2024, 9, 1),
            isInstallment = true,
            installmentMonths = 3,
        )

        val result = FinanceCalculator.calculate(
            card,
            listOf(purchase),
            emptyList(),
            timestamp(2024, 11, 3),
        )

        assertEquals(33.34, result.nextStatement.chargesInPeriod, 0.0)
        assertEquals(100.0, result.nextStatement.closingBalance, 0.0)
    }

    @Test
    fun `money reserved marker never changes bank balance`() {
        val result = FinanceCalculator.calculate(
            card,
            listOf(
                Transaction(
                    cardId = 1,
                    description = "Apartada",
                    amount = 250.0,
                    markedAsPaid = true,
                )
            ),
            emptyList(),
        )

        assertEquals(250.0, result.currentBalance, 0.0)
        assertEquals(750.0, result.availableCredit, 0.0)
    }

    @Test
    fun `over limit is explicit and available credit never goes negative`() {
        val result = FinanceCalculator.calculate(
            card,
            listOf(Transaction(cardId = 1, description = "Compra", amount = 1_050.0)),
            emptyList(),
        )

        assertEquals(1_050.0, result.currentBalance, 0.0)
        assertEquals(0.0, result.availableCredit, 0.0)
        assertEquals(50.0, result.overLimitAmount, 0.0)
        assertEquals(105f, result.usagePercentage, 0f)
    }

    @Test
    fun `future MSI purchase is excluded from every snapshot amount`() {
        val futurePurchase = Transaction(
            cardId = 1,
            description = "Compra futura",
            amount = 300.0,
            date = timestamp(2024, 10, 20),
            isInstallment = true,
            installmentMonths = 3,
        )

        val result = FinanceCalculator.calculate(
            card,
            listOf(futurePurchase),
            emptyList(),
            timestamp(2024, 10, 10),
        )

        assertEquals(0.0, result.currentBalance, 0.0)
        assertEquals(0.0, result.openCycleCharges, 0.0)
        assertEquals(0.0, result.nextStatement.chargesInPeriod, 0.0)
        assertEquals(0.0, result.nextStatement.amountToAvoidInterest, 0.0)
    }

    @Test
    fun `future payment does not reduce balance before it posts`() {
        val result = FinanceCalculator.calculate(
            card,
            listOf(
                Transaction(
                    cardId = 1,
                    description = "Compra",
                    amount = 100.0,
                    date = timestamp(2024, 10, 1),
                )
            ),
            listOf(
                Payment(
                    cardId = 1,
                    amount = 100.0,
                    date = timestamp(2024, 10, 20),
                )
            ),
            timestamp(2024, 10, 10),
        )

        assertEquals(100.0, result.currentBalance, 0.0)
        assertEquals(900.0, result.availableCredit, 0.0)
    }

    @Test
    fun `one remaining cent is never rounded into paid state`() {
        val result = FinanceCalculator.calculate(
            card,
            listOf(Transaction(cardId = 1, description = "Compra", amount = 100.0)),
            listOf(Payment(cardId = 1, amount = 99.99)),
        )

        assertEquals(0.01, result.currentBalance, 0.0)
        assertEquals(999.99, result.availableCredit, 0.0)
        assertEquals(0.0, result.creditBalance, 0.0)
    }

    // --- Devoluciones ligadas (corte 2, pago 15)

    private fun refund(id: Long, of: Long, amount: Double, date: Long) =
        Payment(id = id, cardId = 1, transactionId = of, amount = amount, date = date, kind = PaymentKind.REFUND)
    private val msi = Transaction(id = 1, cardId = 1, description = "Laptop", amount = 12_000.0, date = timestamp(2024, 9, 10), isInstallment = true, installmentMonths = 12)
    private val groceries = Transaction(id = 2, cardId = 1, description = "Súper", amount = 2_000.0, date = timestamp(2024, 9, 12))

    @Test
    fun `returning an installment purchase never pays for the rest of the statement`() {
        val payments = listOf(refund(1, 1, 12_000.0, timestamp(2024, 9, 11)))
        val now = timestamp(2024, 10, 5)
        val result = FinanceCalculator.calculate(card, listOf(msi, groceries), payments, now)
        assertEquals(2_000.0, result.nextStatement.amountToAvoidInterest, 0.0)
        assertEquals(2_000.0, result.currentBalance, 0.0)

        val review = StatementReviewer.build(card, listOf(msi, groceries), payments, result.nextStatement.period)
        assertEquals(2_000.0, review.total, 0.0)
        assertEquals("No queda nada sin explicar", 0.0, review.previousBalance, 0.0)
        assertEquals(listOf(2_000.0, 1_000.0, -1_000.0), review.lines.map { it.amount }.sortedDescending())

        val projection = FutureCommitments.project(listOf(card), listOf(msi, groceries), payments, emptyList(), 6, now)
        assertEquals(2_000.0, MoneyMath.sumMajor(projection.months.map { it.total }), 0.0)
        assertEquals(0.0, MoneyMath.sumMajor(projection.months.map { it.msi }), 0.0)
        assertEquals(emptyList<MsiPlan>(), projection.plans)
    }

    @Test
    fun `a partial return cancels the last installments and leaves the next ones`() {
        val payments = listOf(refund(1, 1, 3_000.0, timestamp(2024, 9, 20)))
        val now = timestamp(2024, 10, 5)
        assertEquals(1_000.0, FinanceCalculator.calculate(card, listOf(msi), payments, now).nextStatement.amountToAvoidInterest, 0.0)
        val projection = FutureCommitments.project(listOf(card), listOf(msi), payments, emptyList(), 13, now)
        assertEquals(List(9) { 1_000.0 } + List(4) { 0.0 }, projection.months.map { it.total })
        assertEquals(9, projection.plans.single().monthsLeft)
        assertEquals(java.time.YearMonth.of(2025, 6), projection.plans.single().lastMonth)
        assertEquals(9 * 1_000.0, projection.plans.single().remaining, 0.0)
    }

    @Test
    fun `returning after several installments gives back what was already billed`() {
        // Tres cortes cobrados y pagados; la devolución completa deja esos tres a favor.
        val payments = listOf(
            Payment(id = 1, cardId = 1, amount = 3_000.0, date = timestamp(2024, 12, 1)),
            refund(2, 1, 12_000.0, timestamp(2024, 12, 20)),
        )
        val period = BillingPeriodUtils.getPeriodForTransaction(timestamp(2024, 12, 20), 2, 15)
        assertEquals(-3_000.0, FinanceCalculator.signedBalanceAt(card, listOf(msi), payments, period), 0.0)
        assertEquals(3_000.0, FinanceCalculator.calculate(card, listOf(msi), payments, timestamp(2025, 1, 5)).creditBalance, 0.0)
        val review = StatementReviewer.build(card, listOf(msi), payments, period)
        assertEquals(0.0, review.previousBalance, 0.0)
        assertEquals(listOf(1_000.0, -4_000.0), review.lines.map { it.amount }.sortedDescending())
    }

    @Test
    fun `returning a purchase of the new cycle does not lower the closed statement`() {
        val later = Transaction(id = 3, cardId = 1, description = "Zapatos", amount = 1_000.0, date = timestamp(2024, 10, 4))
        val back = refund(1, 3, 1_000.0, timestamp(2024, 10, 5))
        val closed = FinanceCalculator.calculate(card, listOf(groceries, later), listOf(back), timestamp(2024, 10, 6))
        assertEquals(2_000.0, closed.nextStatement.amountToAvoidInterest, 0.0)
        assertEquals(0.0, closed.nextStatement.paymentsAfterClose, 0.0)
        assertEquals(1_000.0, closed.openCycleCharges, 0.0)
        assertEquals(1_000.0, closed.openCycleRefunds, 0.0)

        // Devolver algo que sí estaba en el corte lo baja, igual que un pago.
        val same = FinanceCalculator.calculate(card, listOf(groceries), listOf(refund(1, 2, 500.0, timestamp(2024, 10, 5)),
            Payment(id = 2, cardId = 1, amount = 300.0, date = timestamp(2024, 10, 5))), timestamp(2024, 10, 6))
        assertEquals(1_200.0, same.nextStatement.amountToAvoidInterest, 0.0)
        assertEquals(800.0, same.nextStatement.paymentsAfterClose, 0.0)
        assertEquals(300.0, same.openCyclePayments, 0.0)
        assertEquals(500.0, same.openCycleRefunds, 0.0)
    }

    @Test
    fun `what was paid over a returned purchase covers others`() {
        val allocation = PaymentAllocationCalculator.allocate(listOf(groceries, Transaction(id = 5, cardId = 1, description = "Otra", amount = 900.0, date = timestamp(2024, 9, 13))),
            listOf(Payment(id = 1, cardId = 1, transactionId = 2, amount = 2_000.0, date = timestamp(2024, 9, 20)), refund(2, 2, 700.0, timestamp(2024, 9, 25))), timestamp(2024, 10, 1))
        assertEquals(700.0, allocation.getValue(2).refunded, 0.0)
        assertEquals(0.0, allocation.getValue(2).remainingAmount, 0.0)
        assertEquals(200.0, allocation.getValue(5).remainingAmount, 0.0)
    }
}
