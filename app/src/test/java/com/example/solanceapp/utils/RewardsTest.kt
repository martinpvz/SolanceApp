package com.example.solanceapp.utils

import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.Cashback
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.PaymentKind
import com.example.solanceapp.data.model.Reward
import com.example.solanceapp.data.model.RewardKind
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.rates.DollarTable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** Millas, puntos y cashback ganados. */
class RewardsTest {
    private val zone = ZoneId.systemDefault()
    private fun at(day: String) = LocalDate.parse(day).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
    private val now = at("2026-12-20")
    private fun day(day: String) = LocalDate.parse(day).toEpochDay()
    // El viernes 11 a 18 y el lunes 14 a 20.
    private val table = DollarTable(mapOf(day("2026-12-11") to 18.0, day("2026-12-14") to 20.0))
    private val perDollar = Reward(RewardKind.MILES, mapOf(Cashback.BASE to 2.0, "Viajes" to 3.0), "MileagePlus", every = 0.0, dollars = true)
    private val perTen = Reward(RewardKind.POINTS, mapOf(Cashback.BASE to 1.7), "Recompensa Total Banorte", every = 10.0)

    private fun card(reward: Reward?, id: Long = 1, cashback: String = "", name: String = "Diaria") =
        CreditCard(id, name, CardType.VISA, BankType.BANORTE, "1234", 50_000.0, 15, 5, cashback = cashback, rewards = Reward.format(reward))
    private fun buy(amount: Double, day: String, category: String = "Hogar", id: Long = 1, cardId: Long = 1, months: Int = 0, usd: Double? = null) =
        Transaction(id, cardId, "Tienda", amount, category, at(day), isInstallment = months > 0, installmentMonths = months, originalAmount = usd, originalCurrency = if (usd != null) "USD" else null)

    @Test fun `what a card gives survives being stored`() {
        listOf(perDollar, perTen, perDollar.copy(every = 18.5, installments = true, thousandWorth = 250.0)).forEach { assertEquals(it, Reward.parse(Reward.format(it), "")) }
        assertEquals("Un nombre no puede romper lo guardado", "Mi club", Reward.parse(Reward.format(perTen.copy(program = " Mi|club\n")), "")?.program)
        // El cashback que ya estaba guardado sigue igual, y solo se escribe algo nuevo si da a meses.
        assertEquals(Reward(RewardKind.CASHBACK, mapOf(Cashback.BASE to 1.0)), card(null, cashback = "*=1").reward)
        val monthly = Reward(RewardKind.CASHBACK, mapOf(Cashback.BASE to 1.0), installments = true)
        assertEquals("", Reward.format(monthly.copy(installments = false)))
        assertEquals(monthly, Reward.parse(Reward.format(monthly), "*=1"))
    }

    @Test fun `damaged rewards count as none`() {
        listOf("", "basura", "MILES", "MILES|A", "MILES|A|x|0|0|0|*=2", "MILES|A|0|0|0|0|*=2", "MILES|A|10|0|0|0|", "POINTS|A|-3|0|0|0|*=1", "CASHBACK|||||1|")
            .forEach { assertNull(it, Reward.parse(it, "")) }
    }

    @Test fun `miles per dollar use the rate of each purchase day`() {
        val card = card(perDollar)
        assertEquals(200.0, RewardsCalculator.earned(card, buy(1_800.0, "2026-12-11"), table), 1e-9)
        assertEquals("En domingo vale el del viernes", 200.0, RewardsCalculator.earned(card, buy(1_800.0, "2026-12-13"), table), 1e-9)
        assertEquals(180.0, RewardsCalculator.earned(card, buy(1_800.0, "2026-12-15"), table), 1e-9)
        assertEquals("En viajes da más", 300.0, RewardsCalculator.earned(card, buy(2_000.0, "2026-12-15", "Viajes"), table), 1e-9)
        assertEquals("Con tipo de cambio fijo no importa el día", 144.0, RewardsCalculator.earned(card(perDollar.copy(every = 25.0)), buy(1_800.0, "2026-12-11"), table), 1e-9)
        assertEquals("Sin tipo de cambio no se inventa", 0.0, RewardsCalculator.earned(card, buy(1_800.0, "2026-12-11"), DollarTable()), 0.0)
    }

    @Test fun `a purchase made in dollars needs no rate`() {
        val hotel = buy(2_000.0, "2026-12-15", usd = 95.0)
        assertEquals(190.0, RewardsCalculator.earned(card(perDollar), hotel, DollarTable()), 1e-9)
        assertEquals("Lo devuelto no da millas", 95.0, RewardsCalculator.earned(card(perDollar), hotel, DollarTable(), refunded = 1_000.0), 1e-9)
    }

    @Test fun `points by pesos, months and full refunds`() {
        assertEquals(170.0, RewardsCalculator.earned(card(perTen), buy(1_000.0, "2026-12-15"), table), 1e-9)
        assertEquals(0.0, RewardsCalculator.earned(card(perTen), buy(1_000.0, "2026-12-15"), table, refunded = 1_000.0), 0.0)
        val monthly = buy(1_000.0, "2026-12-15", months = 6)
        assertEquals(0.0, RewardsCalculator.earned(card(perTen), monthly, table), 0.0)
        assertEquals(170.0, RewardsCalculator.earned(card(perTen.copy(installments = true)), monthly, table), 1e-9)
        assertEquals(10.0, RewardsCalculator.earned(card(null, cashback = "*=1"), buy(1_000.0, "2026-12-15"), table), 1e-9)
        assertEquals(0.0, RewardsCalculator.earned(card(null), buy(1_000.0, "2026-12-15"), table), 0.0)
    }

    @Test fun `two cards of the same program add up and purchases already there count`() {
        val cards = listOf(card(perDollar), card(perDollar.copy(program = "mileageplus "), 2), card(perTen.copy(program = ""), 3, name = "Oro"), card(null, 4, "*=1"), card(null, 5))
        val purchases = listOf(
            buy(2_000.0, "2026-12-15", id = 1), buy(1_000.0, "2026-12-16", id = 2, cardId = 2), buy(1_800.0, "2026-03-02", id = 3),
            buy(500.0, "2026-12-16", id = 4, cardId = 3), buy(255.5, "2026-12-16", id = 5, cardId = 4), buy(900.0, "2026-12-16", id = 6, cardId = 5),
            buy(9_000.0, "2026-12-28", id = 7), buy(1_800.0, "2025-12-15", id = 8),
        )
        val payments = listOf(Payment(1, 1, transactionId = 1, amount = 1_000.0, date = at("2026-12-17"), kind = PaymentKind.REFUND), Payment(2, 1, amount = 300.0, date = at("2026-12-17"), kind = PaymentKind.CASHBACK))
        val totals = RewardsCalculator.byProgram(cards, NetSpending.entries(purchases, payments, now), YearMonth.parse("2026-12"), table, zone)
        assertEquals(listOf("MileagePlus", "Oro", ""), totals.map { it.name })
        assertEquals("100 de cada una; ni la futura ni la bonificación cuentan", 200.0, totals[0].amount, 1e-9)
        assertEquals("Con las de marzo", 400.0, totals[0].year, 1e-9)
        assertEquals(85.0, totals[1].amount, 1e-9)
        assertEquals("$2.56 de cashback", "${RewardsCalculator.number(totals[2].kind, totals[2].amount)} ${RewardsCalculator.unit(totals[2].kind, totals[2].amount)}")
        assertTrue(RewardsCalculator.byProgram(cards, emptyList(), YearMonth.parse("2026-12"), table, zone).isEmpty())
    }

    @Test fun `a card shows its cycle, its year and what they are worth`() {
        val spending = NetSpending.entries(listOf(buy(2_000.0, "2026-12-16"), buy(1_800.0, "2026-12-11", id = 2)), emptyList(), now)
        val total = RewardsCalculator.onCard(card(perDollar.copy(thousandWorth = 250.0)), spending, at("2026-12-15"), at("2027-01-14"), table, zone, now)!!
        assertEquals(200.0, total.amount, 1e-9)
        assertEquals(50.0, total.worth!!, 1e-9)
        assertEquals("El ciclo cierra en enero, pero el año es el de hoy", 400.0, total.year, 1e-9)
        assertEquals(2026, total.calendarYear)
        assertTrue(RewardsCalculator.onCard(card(perDollar), spending, at("2026-12-15"), at("2027-01-14"), DollarTable(), zone, now)!!.missingRate)
        assertNull(RewardsCalculator.onCard(card(null), spending, 0, now, table, zone))
    }

    @Test fun `without a rate only purchases in pesos are missing`() {
        val hotel = buy(2_000.0, "2026-12-16", usd = 95.0)
        fun total(vararg purchases: Transaction) = RewardsCalculator.onCard(card(perDollar), NetSpending.entries(purchases.toList(), emptyList(), now), at("2026-12-15"), at("2027-01-14"), DollarTable(), zone, now)!!
        assertEquals(190.0 to false, total(hotel).let { it.amount to it.missingRate })
        assertEquals("Lo que sí se sabe se muestra", 190.0 to true, total(hotel, buy(500.0, "2026-12-17", id = 2)).let { it.amount to it.missingRate })
        assertEquals("A meses no da: no falta nada", false, total(hotel, buy(500.0, "2026-12-17", id = 2, months = 3)).missingRate)
        val program = RewardsCalculator.byProgram(listOf(card(perDollar)), NetSpending.entries(listOf(buy(500.0, "2026-12-17")), emptyList(), now), YearMonth.parse("2026-12"), DollarTable(), zone).single()
        assertTrue("Análisis puede avisarlo", program.missingRate)
    }

    @Test fun `cards without a program never mix and names are not repeated`() {
        val none = perTen.copy(program = "")
        val cards = listOf(card(none, 1, name = "Oro"), card(none, 2, name = "Oro"), card(perTen.copy(program = "Oro"), 3), card(perTen.copy(program = "Aeromexico Rewards"), 4), card(perTen.copy(program = "Aeroméxico Rewards"), 5))
        val spending = NetSpending.entries((1L..5L).map { buy(100.0 * it, "2026-12-15", id = it, cardId = it) }, emptyList(), now)
        val totals = RewardsCalculator.byProgram(cards, spending, YearMonth.parse("2026-12"), table, zone)
        assertEquals(listOf("Aeroméxico Rewards" to 153.0, "Oro" to 51.0, "Oro" to 34.0, "Oro" to 17.0), totals.map { it.name to Math.round(it.amount * 100) / 100.0 })
        fun label(name: String, amount: Double = 5.0, hidden: Boolean = false, kind: RewardKind = RewardKind.POINTS) = RewardsCalculator.label(RewardTotal(kind, name, amount, amount, null), hidden)
        assertEquals(listOf("Puntos BBVA", "puntos Unique Rewards", "punto", "puntos", "de cashback"), listOf(label("Puntos BBVA"), label("Unique Rewards"), label("", 1.0), label("", 1.0, hidden = true), label("", 1.0, true, RewardKind.CASHBACK)))
    }

    @Test fun `impossible numbers from a backup cannot break the advice`() {
        assertNull(Reward.parse("POINTS|A|1e-300|0|1e300|0|*=1", ""))
        val huge = Reward.parse("POINTS|A|10|0|1e300|0|*=1", "")!!
        assertEquals(0.0, huge.percent(null, null), 0.0)
        assertTrue("Un dólar imposible se cambia por el de cada día", Reward.parse("MILES|A|1e-9|1|250|0|*=1", "")!!.followsDollar)
        assertEquals(0.0, perDollar.copy(thousandWorth = 250.0).percent(null, 0.0), 0.0)
        assertEquals(150.0, Reward.parse(Reward.format(perTen.copy(rules = mapOf(Cashback.BASE to 150.0), every = 1_000.0)), "")!!.rate(null), 0.0)
        assertTrue("En cashback el tope sigue en cien", Cashback.parse("*=150").isEmpty())
    }

    @Test fun `a purchase in installments ignores rewards that do not apply`() {
        val cash = card(null, 1, "*=5"); val monthly = card(Reward(RewardKind.CASHBACK, mapOf(Cashback.BASE to 1.0), installments = true), 2, "*=1")
        fun best(installments: Boolean) = CardAdvisor.rank(listOf(cash, monthly), emptyMap(), emptyMap(), null, null, now, zone, installments = installments)
        assertEquals(1L, best(false).first().card.id)
        assertEquals(2L, best(true).first().card.id)
        assertNull(best(true).last().reward)
    }

    @Test fun `miles are compared with cashback only when their worth is known`() {
        val cash = card(null, 1, "*=1"); val miles = card(perDollar, 2)
        fun best(second: CreditCard) = CardAdvisor.rank(listOf(cash, second), emptyMap(), emptyMap(), null, null, now, zone, 20.0).first()
        assertEquals(1L, best(miles).card.id)
        // 2 millas por dólar a 20 pesos, con mil en 250: regresan 2.5 de cada 100.
        assertEquals(2.5, perDollar.copy(thousandWorth = 250.0).percent(null, 20.0), 1e-9)
        assertEquals(2L, best(card(perDollar.copy(thousandWorth = 250.0), 2)).card.id)
        assertEquals("2 millas por dólar", perDollar.describe(null))
        assertEquals("3 millas por dólar en Viajes", perDollar.describe("Viajes"))
        assertEquals("1.7 puntos por cada $10", perTen.describe("Hogar"))
        assertEquals("1 punto por peso", perTen.copy(rules = mapOf(Cashback.BASE to 1.0), every = 1.0).describe(null))
        assertNull(perTen.copy(rules = mapOf("Viajes" to 1.0)).describe("Hogar"))
    }

    @Test fun `numbers are whole and singular when needed`() {
        assertEquals("1,240", RewardsCalculator.number(RewardKind.MILES, 1_240.9))
        assertEquals("Un redondeo no quita una milla", "3", RewardsCalculator.number(RewardKind.MILES, 0.1 * 3 * 10))
        assertEquals("milla", RewardsCalculator.unit(RewardKind.MILES, 1.4))
        assertEquals("puntos", RewardsCalculator.unit(RewardKind.POINTS, 0.0))
    }
}
