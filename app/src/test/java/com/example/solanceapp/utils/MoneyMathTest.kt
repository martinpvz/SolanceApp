package com.example.solanceapp.utils

import com.example.solanceapp.data.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyMathTest {

    @Test
    fun `installments always reconcile to original amount`() {
        val installments = MoneyMath.splitInstallments(10.00, 3)

        assertEquals(listOf(3.33, 3.33, 3.34), installments)
        assertEquals(1_000L, MoneyMath.sumMinor(installments))
    }

    @Test
    fun `money is rounded once to cents`() {
        assertEquals(1.01, MoneyMath.normalize(1.005), 0.0)
        assertEquals(100L, MoneyMath.toMinor(0.1 + 0.2 + 0.7))
    }

    @Test
    fun `reconciled MSI progress uses exact residual installment`() {
        val transaction = Transaction(
            id = 1,
            cardId = 1,
            description = "MSI",
            amount = 100.0,
            isInstallment = true,
            installmentMonths = 3,
        )

        assertEquals(
            listOf(33.33, 33.33, 0.01),
            InstallmentManager.appliedInstallmentAmounts(transaction, 66.67),
        )
        assertEquals(2, InstallmentManager.fullyPaidMonths(transaction, 66.67))
        assertEquals(
            listOf(33.33),
            InstallmentManager.nextUnpaidMonthAmounts(transaction, 66.67),
        )
    }

    @Test fun `only amounts that can be saved are accepted while typing`() {
        listOf("", "0", "12.", "999999999.99").forEach { org.junit.Assert.assertTrue(it, MoneyMath.isValidInput(it)) }
        listOf("1234567890", "1.234", "1.2.3", "-5", "9".repeat(400)).forEach { org.junit.Assert.assertFalse(it, MoneyMath.isValidInput(it)) }
    }
}
