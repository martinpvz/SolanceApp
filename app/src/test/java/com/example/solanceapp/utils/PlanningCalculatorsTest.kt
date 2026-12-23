package com.example.solanceapp.utils

import com.example.solanceapp.data.model.CategoryBudget
import com.example.solanceapp.data.model.RecurringExpense
import com.example.solanceapp.data.model.RecurringFrequency
import com.example.solanceapp.data.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class PlanningCalculatorsTest {
    private val zone = ZoneId.systemDefault()
    private fun millis(day: String) = LocalDate.parse(day).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
    private fun tx(id: Long, name: String, amount: Double, day: String, category: String = "General", msi: Boolean = false) =
        Transaction(id, 1, name, amount, category, millis(day), isInstallment = msi, installmentMonths = if (msi) 3 else 0)

    @Test fun `a charge on the 31st returns to the 31st after a short month`() {
        val february = RecurringPlanner.next(LocalDate.parse("2027-01-31"), RecurringFrequency.MONTHLY, 31)
        assertEquals(LocalDate.parse("2027-02-28"), february)
        assertEquals(LocalDate.parse("2027-03-31"), RecurringPlanner.next(february, RecurringFrequency.MONTHLY, 31))
        assertEquals(LocalDate.parse("2028-02-29"), RecurringPlanner.next(LocalDate.parse("2027-02-28"), RecurringFrequency.YEARLY, 29))
        assertEquals(LocalDate.parse("2027-01-08"), RecurringPlanner.next(LocalDate.parse("2027-01-01"), RecurringFrequency.WEEKLY, 1))
        assertEquals(LocalDate.parse("2027-03-01"), RecurringPlanner.next(LocalDate.parse("2027-01-01"), RecurringFrequency.BIMONTHLY, 1))
    }

    @Test fun `occurrences include both ends and skip paused charges`() {
        val expense = RecurringExpense(cardId = 1, description = "Gym", amount = 100.0, frequency = RecurringFrequency.WEEKLY,
            nextDate = LocalDate.parse("2027-01-01").toEpochDay())
        val from = LocalDate.parse("2027-01-08")
        assertEquals(2, RecurringPlanner.occurrences(expense, from, from.plusDays(7)).size)
        assertTrue(RecurringPlanner.occurrences(expense.copy(active = false), from, from.plusDays(7)).isEmpty())
    }

    @Test fun `monthly cost puts every frequency on the same scale`() {
        val base = RecurringExpense(cardId = 1, description = "x", amount = 1_200.0, nextDate = 0)
        assertEquals(5_200.0, base.copy(frequency = RecurringFrequency.WEEKLY).monthlyCost, 0.001)
        assertEquals(600.0, base.copy(frequency = RecurringFrequency.BIMONTHLY).monthlyCost, 0.001)
        assertEquals(100.0, base.copy(frequency = RecurringFrequency.YEARLY).monthlyCost, 0.001)
    }

    @Test fun `suggests monthly charges but not frequent merchants`() {
        val today = LocalDate.parse("2026-12-20")
        val history = listOf(
            tx(1, "Netflix", 249.0, "2026-10-14"), tx(2, "NETFLIX.COM", 249.0, "2026-11-14"), tx(3, "Netflix", 249.0, "2026-12-14"),
            tx(4, "Starbucks", 89.0, "2026-11-10"), tx(5, "Starbucks", 89.0, "2026-11-20"), tx(6, "Starbucks", 89.0, "2026-12-10"),
            tx(7, "Laptop", 1_000.0, "2026-11-12", msi = true), tx(8, "Laptop", 1_000.0, "2026-12-12", msi = true),
            tx(9, "Telmex", 389.0, "2026-10-05"), tx(10, "Telmex", 402.0, "2026-11-05"), tx(11, "Telmex", 395.0, "2026-12-05"),
        )
        val found = RecurringPlanner.suggest(history, emptyList(), today = today)
        assertEquals(setOf("Netflix", "Telmex"), found.map { it.description }.toSet())
        val netflix = found.first { it.description == "Netflix" }
        assertEquals(LocalDate.parse("2027-01-14").toEpochDay(), netflix.nextDate)
        assertEquals("Suscripciones", netflix.category)
        assertTrue(RecurringPlanner.suggest(history, listOf(netflix), setOf(RecurringPlanner.suggestionKey("Telmex")), today).isEmpty())
    }

    @Test fun `budget counts only its category and month and MSI in full`() {
        val now = millis("2026-12-20")
        val status = BudgetCalculator.statuses(
            listOf(CategoryBudget("Ropa y Accesorios", 1_000.0)),
            listOf(
                tx(1, "a", 500.0, "2026-12-02", "Ropa y Accesorios"), tx(2, "b", 300.0, "2026-12-03", "Ropa y Accesorios", msi = true),
                tx(3, "c", 900.0, "2026-11-30", "Ropa y Accesorios"), tx(4, "d", 900.0, "2026-12-05", "Salud"),
                tx(5, "futura", 900.0, "2026-12-25", "Ropa y Accesorios"),
            ), YearMonth.of(2026, 12), now,
        ).single()
        assertEquals(800.0, status.spent, 0.0)
        assertEquals(80, status.level)
        assertEquals(200.0, status.remaining, 0.0)
    }

    @Test fun `each budget threshold is announced once per month`() {
        val month = YearMonth.of(2026, 12)
        val near = BudgetStatus("Salud", 100.0, 85.0)
        val over = BudgetStatus("Salud", 100.0, 100.0)
        val budget = CategoryBudget("Salud", 100.0)
        assertEquals(1, BudgetCalculator.pendingAlerts(listOf(budget), listOf(near), month).size)
        val alerted = budget.copy(alertedMonth = "2026-12", alertedLevel = 80)
        assertTrue(BudgetCalculator.pendingAlerts(listOf(alerted), listOf(near), month).isEmpty())
        assertEquals(1, BudgetCalculator.pendingAlerts(listOf(alerted), listOf(over), month).size)
        assertEquals(1, BudgetCalculator.pendingAlerts(listOf(alerted), listOf(near), month.plusMonths(1)).size)
    }

    @Test fun `dashboard of a past month ignores later purchases`() {
        val now = millis("2026-12-20")
        val summary = DashboardCalculator.calculate(
            listOf(tx(1, "nov", 700.0, "2026-11-30"), tx(2, "dic", 900.0, "2026-12-02"), tx(3, "oct", 350.0, "2026-10-31")),
            emptyList(), now = now, month = YearMonth.of(2026, 11),
        )
        assertEquals(700.0, summary.monthTotal, 0.0)
        assertEquals(30, summary.elapsedDays)
        assertEquals("Se compara contra octubre completo", 350.0, summary.previousComparableTotal, 0.0)
        assertTrue(!summary.isCurrentMonth && summary.monthLabel.startsWith("noviembre"))
        assertEquals("La gráfica de meses llega hasta hoy", 900.0, summary.activity.last().purchases, 0.0)
    }

    @Test fun `two plans of the same service are two suggestions`() {
        val history = (0L..2L).flatMap { month ->
            val day = "2026-${10 + month}-05"
            listOf(tx(month * 2 + 1, "Apple", 49.0, day, "Suscripciones"), tx(month * 2 + 2, "Apple", 129.0, day, "Suscripciones"))
        }
        val found = RecurringPlanner.suggest(history, emptyList(), today = LocalDate.parse("2026-12-20"))
        assertEquals(setOf(49.0, 129.0), found.map { it.amount }.toSet())
    }

    @Test fun `accepting or dismissing one plan keeps the other one of the same service`() {
        val today = LocalDate.parse("2026-12-20")
        val history = (0L..2L).flatMap { month ->
            val day = "2026-${10 + month}-05"
            listOf(tx(month * 2 + 1, "Apple", 49.0, day, "Suscripciones"), tx(month * 2 + 2, "Apple", 129.0, day, "Suscripciones"))
        }
        val small = RecurringPlanner.suggest(history, emptyList(), today = today).first { it.amount == 49.0 }
        assertEquals(listOf(129.0), RecurringPlanner.suggest(history, listOf(small), today = today).map { it.amount })
        assertEquals(listOf(129.0), RecurringPlanner.suggest(history, emptyList(), setOf(RecurringPlanner.dismissalKey(small)), today).map { it.amount })
        assertTrue("Lo descartado antes de separar por importe sigue descartado",
            RecurringPlanner.suggest(history, emptyList(), setOf(RecurringPlanner.suggestionKey("Apple")), today).isEmpty())
    }

    @Test fun `a subscription that changed its price is not suggested again`() {
        val history = listOf(tx(1, "Netflix", 249.0, "2026-09-14"), tx(2, "Netflix", 329.0, "2026-11-14"), tx(3, "Netflix", 329.0, "2026-12-14"))
        val known = RecurringExpense(cardId = 1, description = "Netflix", amount = 249.0, nextDate = LocalDate.parse("2027-01-14").toEpochDay())
        val today = LocalDate.parse("2026-12-20")
        assertEquals(1, RecurringPlanner.suggest(history, emptyList(), today = today).size)
        assertTrue(RecurringPlanner.suggest(history, listOf(known), today = today).isEmpty())
    }

    @Test fun `the year chart stays complete while looking at an old month`() {
        val now = millis("2026-12-20")
        listOf(0L, 9L, 12L, 30L).forEach { ago ->
            val activity = DashboardCalculator.calculate(emptyList(), emptyList(), now, zone, month = YearMonth.parse("2026-12").minusMonths(ago)).activity
            assertEquals("Hace $ago meses", 12, activity.dropLast(ago.toInt()).size)
        }
    }
}
