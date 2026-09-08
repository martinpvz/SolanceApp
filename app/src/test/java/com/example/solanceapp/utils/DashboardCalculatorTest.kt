package com.example.solanceapp.utils

import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class DashboardCalculatorTest {
    private val zone = ZoneId.of("America/Mexico_City")
    private fun date(value: String) = LocalDate.parse(value).atStartOfDay(zone).toInstant().toEpochMilli()
    @Test fun `partials reduce active principal without reducing consumption`() {
        val purchase = Transaction(id = 1, cardId = 1, description = "Compra MSI", amount = 6304.0, date = date("2026-09-01"), isInstallment = true, installmentMonths = 3)
        val payments = listOf(1850.0, 800.0).map { Payment(cardId = 1, transactionId = 1, amount = it, date = date("2026-09-02")) }
        val summary = DashboardCalculator.calculate(listOf(purchase), payments, date("2026-09-07"), zone)
        assertEquals(3654.0, summary.active.single().remaining, 0.001)
        assertEquals(6304.0, summary.monthTotal, 0.001)
    }
    @Test fun `calendar months use Mexico timezone and omit future purchases`() {
        val transactions = listOf(
            Transaction(id = 1, cardId = 1, description = "Agosto", amount = 100.0, date = date("2026-09-01") - 1),
            Transaction(id = 2, cardId = 1, description = "Septiembre", amount = 200.0, date = date("2026-09-01")),
            Transaction(id = 3, cardId = 1, description = "Futura", amount = 300.0, date = date("2026-10-01")))
        val summary = DashboardCalculator.calculate(transactions, emptyList(), date("2026-09-07"), zone)
        assertEquals(200.0, summary.monthTotal, 0.001)
        assertEquals(100.0, summary.previousMonthTotal, 0.001)
        assertEquals(6, summary.months.size)
        assertEquals(2, summary.recent.size)
    }
    @Test fun `general payments use the same allocation as transaction details`() {
        val purchase = Transaction(id = 1, cardId = 1, description = "Compra", amount = 100.0, date = date("2026-09-01"))
        val general = Payment(cardId = 1, amount = 50.0, date = date("2026-09-02"))
        val summary = DashboardCalculator.calculate(listOf(purchase), listOf(general), date("2026-09-07"), zone)
        assertEquals(50.0, summary.active.single().remaining, 0.001)
        assertEquals(50.0, summary.generalPayments, 0.001)
        val settled = DashboardCalculator.calculate(listOf(purchase), listOf(general.copy(transactionId = 1, amount = 100.0)), date("2026-09-07"), zone)
        assertTrue(settled.active.isEmpty())
    }
}
