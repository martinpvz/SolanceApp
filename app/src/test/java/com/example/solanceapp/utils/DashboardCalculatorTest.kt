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
    @Test fun `analytics reconcile payments statistics categories and comparable calendar days`() {
        val txs = listOf(
            Transaction(id=1, cardId=1, description="Pequeña", amount=100.0, category="Comida", date=date("2026-09-01")),
            Transaction(id=2, cardId=1, description="Mediana", amount=200.0, category="Comida", date=date("2026-09-03")),
            Transaction(id=3, cardId=1, description="MSI", amount=900.0, category="Tecnología", isInstallment=true, installmentMonths=3, date=date("2026-09-05")),
            Transaction(id=4, cardId=1, description="Anterior comparable", amount=300.0, date=date("2026-08-05")),
            Transaction(id=5, cardId=1, description="Anterior fuera de rango", amount=500.0, date=date("2026-08-20")))
        val payments = listOf(Payment(id=1,cardId=1,transactionId=3,amount=350.0,date=date("2026-09-06")),
            Payment(id=2,cardId=1,amount=50.0,date=date("2026-09-07")),
            Payment(id=3,cardId=1,amount=500.0,date=date("2026-09-10")))
        val result = DashboardCalculator.calculate(txs,payments,date("2026-09-07"),zone)
        assertEquals(1200.0,result.monthTotal,0.001)
        assertEquals(400.0,result.paymentsThisMonth,0.001)
        assertEquals(300.0,result.previousComparableTotal,0.001)
        assertEquals(3,result.purchaseCount)
        assertEquals(400.0,result.averagePurchase,0.001)
        assertEquals(200.0,result.medianPurchase,0.001)
        assertEquals(900.0,result.largestPurchase,0.001)
        assertEquals(result.monthTotal,MoneyMath.sumMajor(result.categories.map { it.amount }),0.001)
        assertEquals(result.monthTotal,result.dailyCumulative.last().amount,0.001)
        assertEquals(result.monthTotal,result.activity.last().purchases,0.001)
        assertEquals(result.paymentsThisMonth,result.activity.last().payments,0.001)
        assertEquals(MoneyMath.sumMajor(result.active.map { it.remaining }),result.msiRemaining+result.regularRemaining,0.001)
        assertEquals(12,result.activity.size)
    }

    @Test fun `empty analytics and short previous months remain finite`() {
        val empty = DashboardCalculator.calculate(emptyList(),emptyList(),date("2026-03-31"),zone)
        assertEquals(0.0,empty.medianPurchase,0.0)
        assertEquals(0.0,empty.averagePurchase,0.0)
        val tx = Transaction(id=1,cardId=1,description="Febrero",amount=30.0,date=date("2026-02-28"))
        assertEquals(30.0,DashboardCalculator.calculate(listOf(tx),emptyList(),date("2026-03-31"),zone).previousComparableTotal,0.0)
    }

}
