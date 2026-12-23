package com.example.solanceapp.utils

import com.example.solanceapp.data.model.RecurringFrequency
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.Cashback
import com.example.solanceapp.data.model.CategoryBudget
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.DetectedPurchase
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.PaymentKind
import com.example.solanceapp.data.model.RecurringExpense
import com.example.solanceapp.data.model.Tags
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.model.WaiverPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** Los cálculos que llegaron con la versión 2.3. */
class FeatureCalculatorsTest {
    private val zone = ZoneId.systemDefault()
    private val card = CreditCard(1, "Diaria", CardType.VISA, BankType.BBVA, "1234", 50_000.0, cutoffDay = 15, paymentDueDay = 5)
    private fun at(day: String, hour: Int = 12) = LocalDate.parse(day).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
    private fun buy(id: Long, amount: Double, day: String, name: String = "Tienda $id", category: String = "Hogar", months: Int = 0, cardId: Long = 1, tags: String = "") =
        Transaction(id, cardId, name, amount, category, at(day), isInstallment = months > 0, installmentMonths = months, tags = tags)

    // --- Devoluciones

    @Test fun `a refund lowers spending in the month of its purchase and is not a payment`() {
        val now = at("2026-12-20")
        val purchases = listOf(buy(1, 1_000.0, "2026-11-20", category = "Tecnología"), buy(2, 300.0, "2026-12-02"))
        val payments = listOf(
            Payment(1, 1, transactionId = 1, amount = 400.0, date = at("2026-12-10"), kind = PaymentKind.REFUND),
            Payment(2, 1, amount = 50.0, date = at("2026-12-11"), kind = PaymentKind.CASHBACK, category = "Hogar"),
            Payment(3, 1, amount = 200.0, date = at("2026-12-12")),
        )
        val summary = DashboardCalculator.calculate(purchases, payments, now, zone, listOf(card))
        assertEquals(250.0, summary.monthTotal, 0.0)
        assertEquals(600.0, summary.previousMonthTotal, 0.0)
        assertEquals("Solo el pago de verdad", 200.0, summary.paymentsThisMonth, 0.0)
        assertEquals(200.0, summary.generalPayments, 0.0)
        assertEquals(50.0, summary.refundsThisMonth, 0.0)
        assertEquals("El saldo de la tarjeta sí baja con todo", 650.0, summary.cards.single().financials.currentBalance, 0.0)
        val budget = BudgetCalculator.statuses(listOf(CategoryBudget("Hogar", 500.0)), purchases, YearMonth.parse("2026-12"), now, zone, payments).single()
        assertEquals(250.0, budget.spent, 0.0)
    }

    // --- Próximos meses

    @Test fun `future months add installments, purchases and subscriptions by due date`() {
        val now = at("2026-12-20")
        // Corte 15 y pago 5: lo del 20 de diciembre corta en enero y se paga en febrero.
        val purchases = listOf(buy(1, 1_200.0, "2026-12-18", months = 3), buy(2, 500.0, "2026-12-01"))
        val netflix = RecurringExpense(1, 1, "Netflix", 200.0, nextDate = LocalDate.parse("2027-01-10").toEpochDay())
        val projection = FutureCommitments.project(listOf(card), purchases, emptyList(), listOf(netflix), 6, now, zone)
        fun month(text: String) = projection.months.first { it.month == YearMonth.parse(text) }
        assertEquals(0.0, month("2026-12").total, 0.0)
        assertEquals(500.0, month("2027-01").regular, 0.0)
        assertEquals(400.0, month("2027-02").msi, 0.0)
        assertEquals(200.0, month("2027-02").subscriptions, 0.0)
        assertEquals(400.0, month("2027-04").msi, 0.0)
        assertEquals(200.0, month("2027-05").total, 0.0)
        assertEquals(YearMonth.parse("2027-05"), projection.freeMonth)
        assertEquals(YearMonth.parse("2027-04"), projection.plans.single().lastMonth)
        assertEquals(3, projection.plans.single().monthsLeft)
    }

    @Test fun `what was already paid covers the first months`() {
        val now = at("2026-12-20")
        val purchases = listOf(buy(1, 1_200.0, "2026-12-01", months = 3))
        val paid = listOf(Payment(1, 1, amount = 500.0, date = at("2026-12-19")))
        val projection = FutureCommitments.project(listOf(card), purchases, paid, emptyList(), 6, now, zone)
        assertEquals(listOf(0.0, 0.0, 300.0, 400.0, 0.0, 0.0), projection.months.map { it.total })
        assertEquals("Suma lo mismo que se debe", 700.0, MoneyMath.sumMajor(projection.months.map { it.total }), 0.0)
    }

    // --- Qué tarjeta conviene

    @Test fun `the card that just closed gives more days unless cashback is worth more`() {
        val now = at("2026-12-16")
        val fresh = card
        val closing = card.copy(id = 2, cutoffDay = 17, paymentDueDay = 7)
        fun best(cards: List<CreditCard>, amount: Double? = null, category: String? = null, available: Map<Long, Double> = emptyMap()) =
            CardAdvisor.rank(cards, available, emptyMap(), amount, category, now, zone).first()
        assertEquals(1L, best(listOf(closing, fresh)).card.id)
        assertEquals(51, best(listOf(closing, fresh)).days)
        val rewarding = closing.copy(cashback = "Supermercado=5")
        assertEquals(1L, best(listOf(rewarding, fresh), category = "Hogar").card.id)
        assertEquals(2L, best(listOf(rewarding, fresh), category = "Supermercado").card.id)
        assertEquals("Sin crédito suficiente no se recomienda", 2L, best(listOf(closing, fresh), amount = 900.0, available = mapOf(1L to 500.0)).card.id)
    }

    @Test fun `cashback rules survive being stored`() {
        val rules = mapOf(Cashback.BASE to 1.5, "Comida y Bebidas" to 4.0)
        assertEquals(rules, Cashback.parse(Cashback.format(rules)))
        assertEquals(4.0, Cashback.percent(Cashback.format(rules), "Comida y Bebidas"), 0.0)
        assertEquals(1.5, Cashback.percent(Cashback.format(rules), "Viajes"), 0.0)
        assertEquals(0.0, Cashback.percent("", "Viajes"), 0.0)
        assertTrue(Cashback.parse("basura;a=b;*=-2;=3").isEmpty())
    }

    // --- Comisión

    @Test fun `the monthly goal counts this cycle and warns only near the cutoff`() {
        val waived = card.copy(annualFee = 100.0, waiverPeriod = WaiverPeriod.MONTHLY, waiverSpend = 200.0)
        val purchases = listOf(buy(1, 80.0, "2026-12-20"), buy(2, 900.0, "2026-12-10"), buy(3, 500.0, "2026-12-21", cardId = 2))
        val progress = FeeWaiver.progress(waived, purchases, emptyList(), LocalDate.parse("2026-12-22"), zone)!!
        assertEquals(80.0, progress.spent, 0.0)
        assertEquals(120.0, progress.missing, 0.0)
        assertEquals(LocalDate.parse("2027-01-15"), progress.deadline)
        assertFalse(FeeWaiver.shouldWarn(progress, LocalDate.parse("2026-12-22")))
        assertTrue(FeeWaiver.shouldWarn(progress, LocalDate.parse("2027-01-05")))
        assertNull(FeeWaiver.progress(card, purchases, emptyList()))
    }

    @Test fun `the yearly goal runs between anniversaries`() {
        val waived = card.copy(annualFee = 900.0, annualFeeMonth = 3, waiverPeriod = WaiverPeriod.YEARLY, waiverSpend = 1_000.0)
        val purchases = listOf(buy(1, 600.0, "2026-03-02"), buy(2, 700.0, "2026-02-27"))
        val progress = FeeWaiver.progress(waived, purchases, emptyList(), LocalDate.parse("2026-12-20"), zone)!!
        assertEquals(600.0, progress.spent, 0.0)
        assertEquals(LocalDate.parse("2027-02-28"), progress.deadline)
        assertEquals(LocalDate.parse("2027-03-01"), FeeWaiver.nextFee(waived, LocalDate.parse("2026-12-20")))
    }

    // --- Alertas

    @Test fun `a dearer subscription charge is noticed`() {
        val spotify = RecurringExpense(1, 1, "Spotify", 129.0, nextDate = LocalDate.parse("2027-01-14").toEpochDay())
        val notice = DetectedPurchase(id = 9, amount = 149.0, merchant = "Spotify", cardId = 1, bankName = "BBVA", postedAt = at("2026-12-15"))
        val rise = PriceWatch.find(listOf(spotify), emptyList(), listOf(notice), zone = zone).single()
        assertEquals(149.0, rise.newAmount, 0.0)
        assertEquals(16, rise.percent)
        assertEquals(1, PriceWatch.find(listOf(spotify), listOf(buy(1, 149.0, "2026-12-14", "Spotify")), emptyList(), zone = zone).size)
        fun none(recurring: List<RecurringExpense>, purchases: List<Transaction> = emptyList(), ignored: Set<String> = emptySet()) =
            assertTrue(PriceWatch.find(recurring, purchases, listOf(notice), ignored, zone).isEmpty())
        none(listOf(spotify), ignored = setOf(rise.key))
        none(listOf(spotify.copy(amount = 149.0)))
        none(listOf(spotify, spotify.copy(id = 2, amount = 149.0)))
        assertTrue("El doble no es una subida", PriceWatch.find(listOf(spotify), listOf(buy(1, 300.0, "2026-12-14", "Spotify")), emptyList(), zone = zone).isEmpty())
        assertTrue("Otra fecha no es su cobro", PriceWatch.find(listOf(spotify), listOf(buy(1, 149.0, "2026-12-26", "Spotify")), emptyList(), zone = zone).isEmpty())
    }

    @Test fun `a charge on the 31st looks back to the 31st`() {
        val february = LocalDate.parse("2027-02-28")
        assertEquals(LocalDate.parse("2027-01-31"), RecurringPlanner.previous(february, RecurringFrequency.MONTHLY, 31))
        assertEquals(LocalDate.parse("2026-12-31"), RecurringPlanner.previous(february, RecurringFrequency.BIMONTHLY, 31))
        assertEquals(LocalDate.parse("2027-02-21"), RecurringPlanner.previous(february, RecurringFrequency.WEEKLY, 31))
        assertEquals(LocalDate.parse("2027-03-31"), RecurringPlanner.next(february, RecurringFrequency.MONTHLY, 31))
    }

    @Test fun `two equal charges in two days are suspicious except for transport and coffee`() {
        fun suspects(vararg list: Transaction) = DuplicateCharges.find(list.toList()).keys
        val first = buy(1, 850.0, "2026-12-10", "Liverpool")
        assertEquals(setOf(2L), suspects(first, buy(2, 850.0, "2026-12-11", "Liverpool")))
        assertTrue(suspects(first, buy(2, 850.0, "2026-12-13", "Liverpool")).isEmpty())
        assertTrue(suspects(first, buy(2, 850.0, "2026-12-11", "Amazon")).isEmpty())
        assertTrue(suspects(first, buy(2, 850.0, "2026-12-11", "Liverpool", cardId = 2)).isEmpty())
        assertTrue(suspects(first, buy(2, 850.0, "2026-12-11", "Liverpool").copy(duplicateReviewed = true)).isEmpty())
        assertTrue(suspects(buy(1, 6.0, "2026-12-10", "Metrobús", "Transporte"), buy(2, 6.0, "2026-12-10", "Metrobús", "Transporte")).isEmpty())
    }

    // --- Estado de cuenta

    @Test fun `the statement review adds up and points at the odd line`() {
        val purchases = listOf(buy(1, 300.0, "2026-10-20"), buy(2, 1_200.0, "2026-11-20", months = 12), buy(3, 450.0, "2026-12-01"), buy(4, 80.0, "2026-12-20"))
        val payments = listOf(Payment(1, 1, amount = 300.0, date = at("2026-12-03")), Payment(2, 1, transactionId = 3, amount = 50.0, date = at("2026-12-04"), kind = PaymentKind.REFUND))
        val period = BillingPeriodUtils.getPeriodForTransaction(at("2026-12-10"), card.cutoffDay, card.paymentDueDay)
        val review = StatementReviewer.build(card, purchases, payments, period)
        assertEquals(setOf("t2", "t3", "p1", "p2"), review.lines.map { it.key }.toSet())
        assertEquals(300.0, review.previousBalance, 0.0)
        assertEquals(500.0, review.total, 0.0)
        assertEquals(0.0, review.difference(500.0), 0.0)
        assertEquals("Al banco le falta la mensualidad", "t2", review.explains(400.0, emptySet())?.key)
        assertNull(review.explains(400.0, setOf("t2")))
    }

    @Test fun `two refunds on the same day are two lines`() {
        val purchase = buy(1, 1_000.0, "2026-12-01")
        val refunds = listOf(300.0, 400.0).mapIndexed { index, amount -> Payment(index + 1L, 1, transactionId = 1, amount = amount, date = at("2026-12-04"), kind = PaymentKind.REFUND) }
        val period = BillingPeriodUtils.getPeriodForTransaction(at("2026-12-10"), card.cutoffDay, card.paymentDueDay)
        val review = StatementReviewer.build(card, listOf(purchase), refunds, period)
        assertEquals(setOf("t1", "p1", "p2"), review.lines.map { it.key }.toSet())
        assertEquals(300.0, review.total, 0.0)
        assertEquals("Los renglones suman lo que dice el corte", review.total, review.previousBalance + review.lines.sumOf { it.amount }, 0.0)
    }

    // --- Etiquetas

    @Test fun `tags are cleaned and totalled`() {
        assertEquals("viaje-oaxaca trabajo", Tags.join(listOf("#Viaje Oaxaca", "trabajo", " trabajo ", "##")))
        val purchases = listOf(buy(1, 100.0, "2026-12-01", tags = "viaje"), buy(2, 50.0, "2026-12-02", tags = "viaje trabajo").copy(reimbursable = true),
            buy(3, 70.0, "2026-10-02").copy(reimbursable = true, reimbursedAt = 5L))
        val summary = DashboardCalculator.calculate(purchases, emptyList(), at("2026-12-20"), zone)
        assertEquals(listOf("viaje" to 150.0, "trabajo" to 50.0), summary.tags.map { it.label to it.amount })
        assertEquals(50.0, summary.receivable, 0.0)
    }

    @Test fun `a different store in between does not hide a repeated charge and a refund solves it`() {
        val first = buy(1, 850.0, "2026-12-10", "Liverpool")
        val other = buy(2, 850.0, "2026-12-10", "Amazon")
        val second = buy(3, 850.0, "2026-12-11", "Liverpool")
        assertEquals(mapOf(3L to first), DuplicateCharges.find(listOf(first, other, second)))
        fun refund(purchase: Long, amount: Double) = listOf(Payment(1, 1, transactionId = purchase, amount = amount, date = at("2026-12-12"), kind = PaymentKind.REFUND))
        assertTrue(DuplicateCharges.find(listOf(first, second), refund(3, 850.0)).isEmpty())
        assertTrue(DuplicateCharges.find(listOf(first, second), refund(1, 850.0)).isEmpty())
        assertEquals("Una devolución parcial no lo resuelve", 1, DuplicateCharges.find(listOf(first, second), refund(3, 100.0)).size)
    }

    @Test fun `a subscription already charged as usual did not go up`() {
        val spotify = RecurringExpense(1, 1, "Spotify", 129.0, nextDate = LocalDate.parse("2027-01-14").toEpochDay(), lastTransactionId = 5)
        val usual = buy(5, 129.0, "2026-12-14", "Spotify")
        val dearer = DetectedPurchase(id = 9, amount = 149.0, merchant = "Spotify", cardId = 1, bankName = "BBVA", postedAt = at("2026-12-15"))
        fun rises(purchase: Transaction, confirmed: Set<Long> = emptySet(), recurring: List<RecurringExpense> = listOf(spotify), notice: DetectedPurchase = dearer) =
            PriceWatch.find(recurring, listOf(purchase), listOf(notice), zone = zone, confirmed = confirmed)
        assertEquals("La que anotó la app sola puede estar mal", 1, rises(usual).size)
        assertTrue("El banco ya la confirmó", rises(usual, setOf(5)).isEmpty())
        assertTrue("La anotó la persona", rises(usual.copy(id = 6)).isEmpty())
        assertEquals("Un plan apagado no cuenta", 1, rises(usual, recurring = listOf(spotify, spotify.copy(id = 2, amount = 149.0, active = false))).size)
        assertEquals("subió un poco", rises(usual, notice = dearer.copy(amount = 129.5)).single().change)
    }

    @Test fun `a card without a fee has nothing to waive and one day is singular`() {
        val free = card.copy(annualFee = 0.0, waiverPeriod = WaiverPeriod.MONTHLY, waiverSpend = 200.0)
        assertNull(FeeWaiver.progress(free, emptyList(), emptyList(), LocalDate.parse("2026-12-22"), zone))
        assertEquals("1 día para pagar", CardAdvice(card, 1, 0, 0.0, null, true).reason(null))
    }
}
