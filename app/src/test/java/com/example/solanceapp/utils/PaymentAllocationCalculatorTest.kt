package com.example.solanceapp.utils

import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Test

class PaymentAllocationCalculatorTest {

    @Test
    fun `general payments settle oldest purchases and leave only real card balance pending`() {
        val transactions = listOf(
            transaction(1, 100.0, 1_000),
            transaction(2, 200.0, 2_000),
            transaction(3, 121.20, 3_000),
        )
        val payments = listOf(Payment(id = 1, cardId = 1, amount = 300.87, date = 4_000))

        val result = PaymentAllocationCalculator.allocate(transactions, payments, 5_000)

        assertEquals(0.0, result.getValue(1).remainingAmount, 0.0)
        assertEquals(0.0, result.getValue(2).remainingAmount, 0.0)
        assertEquals(120.33, result.getValue(3).remainingAmount, 0.0)
        assertEquals(120.33, MoneyMath.sumMajor(result.values.map { it.remainingAmount }), 0.0)
    }

    @Test
    fun `linked payment has priority and remaining general money follows FIFO`() {
        val transactions = listOf(
            transaction(1, 100.0, 1_000),
            transaction(2, 100.0, 2_000),
        )
        val payments = listOf(
            Payment(id = 1, cardId = 1, transactionId = 2, amount = 120.0, date = 3_000),
        )

        val result = PaymentAllocationCalculator.allocate(transactions, payments, 4_000)

        assertEquals(20.0, result.getValue(1).generalPaid, 0.0)
        assertEquals(80.0, result.getValue(1).remainingAmount, 0.0)
        assertEquals(100.0, result.getValue(2).linkedPaid, 0.0)
        assertEquals(0.0, result.getValue(2).remainingAmount, 0.0)
    }

    @Test
    fun `payments and purchases from other cards never cross`() {
        val transactions = listOf(
            transaction(1, 100.0, 1_000, cardId = 1),
            transaction(2, 100.0, 1_000, cardId = 2),
        )
        val payments = listOf(Payment(id = 1, cardId = 1, amount = 100.0, date = 2_000))

        val result = PaymentAllocationCalculator.allocate(transactions, payments, 3_000)

        assertEquals(0.0, result.getValue(1).remainingAmount, 0.0)
        assertEquals(100.0, result.getValue(2).remainingAmount, 0.0)
    }

    @Test
    fun `future payments do not settle current purchases`() {
        val transactions = listOf(transaction(1, 100.0, 1_000))
        val payments = listOf(Payment(id = 1, cardId = 1, amount = 100.0, date = 5_000))

        val result = PaymentAllocationCalculator.allocate(transactions, payments, 4_000)

        assertEquals(100.0, result.getValue(1).remainingAmount, 0.0)
    }

    private fun transaction(
        id: Long,
        amount: Double,
        date: Long,
        cardId: Long = 1,
    ) = Transaction(
        id = id,
        cardId = cardId,
        description = "Compra $id",
        amount = amount,
        date = date,
    )
}
