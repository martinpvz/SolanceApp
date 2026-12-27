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
        val total = RewardsCalculator.onCard(card(perDollar.copy(thousandWorth = 250.0)), spending, at("2026-12-15"), at("2027-01-14"), table, zone)!!
        assertEquals(200.0, total.amount, 1e-9)
        assertEquals(50.0, total.worth!!, 1e-9)
        assertEquals("El ciclo termina el año que entra", 0.0, total.year, 0.0)
        assertTrue(RewardsCalculator.onCard(card(perDollar), spending, at("2026-12-15"), at("2027-01-14"), DollarTable(), zone)!!.missingRate)
        assertNull(RewardsCalculator.onCard(card(null), spending, 0, now, table, zone))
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
