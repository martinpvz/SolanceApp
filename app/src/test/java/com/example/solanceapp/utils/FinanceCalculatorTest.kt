package com.example.solanceapp.utils

import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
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
}
