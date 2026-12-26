package com.example.solanceapp.utils

import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.PaymentKind
import com.example.solanceapp.data.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class PersonSummariesTest {
    private fun at(day: String) = LocalDate.parse(day).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val now = at("2026-12-26")
    private val united = CreditCard(1, "United", CardType.VISA, BankType.BBVA, "1522", 50_000.0, 12, 2)
    private val oro = CreditCard(2, "Oro", CardType.VISA, BankType.BBVA, "4821", 50_000.0, 12, 2)
    private fun buy(id: Long, card: Long, name: String, amount: Double, day: String, split: String = "Papá|1", months: Int = 0) = Transaction(id, card, name, amount, date = at(day), split = split,
        isInstallment = months > 0, installmentMonths = months, installmentMonthlyAmount = if (months > 0) amount / months else 0.0)
    private fun of(purchases: List<Transaction>, vararg payments: Payment, name: String = "papá") = PersonSummaries.of(name, listOf(united, oro), purchases, payments.toList(), now)
    private fun text(summary: PersonSummary, hide: Boolean = false) = PersonSummaries.message(summary, hide, now)

    @Test fun `it joins what he owes on every card and leaves out the rest`() {
        val summary = of(listOf(
            buy(1, 1, "Mercado Libre", 540.59, "2026-12-26"), buy(2, 1, "Rappi", 378.0, "2026-12-25"), buy(3, 1, "Mío", 173.0, "2026-12-25", ""),
            buy(4, 2, "Costco", 1_200.0, "2026-12-20", "|1;Papá|1"), buy(5, 2, "De Ana", 900.0, "2026-12-20", "Ana|1"), buy(6, 2, "Mañana", 80.0, "2026-12-27"),
        ))
        assertEquals("El nombre, como se guardó", "Papá", summary.name)
        assertEquals(1_518.59, summary.total, 0.0)
        val nbsp = text(summary).replace('\u00a0', ' ')
        assertEquals("""
            Hola, Papá. Te paso el resumen de tus compras con mis tarjetas:

            United: $918.59
            • Mercado Libre, 26 de diciembre: $540.59
            • Rappi, 25 de diciembre: $378.00

            Oro: $600.00
            • Costco, 20 de diciembre: $600.00 (tu parte de $1,200.00)

            Total: $1,518.59
        """.trimIndent(), nbsp)
        assertFalse("La terminación de la tarjeta no se manda", "1522" in nbsp || "4821" in nbsp)
        assertFalse("Con los montos ocultos no va ninguno", '$' in text(summary, hide = true))
        assertTrue("Rappi" in text(summary, hide = true))
    }

    @Test fun `it matches what the card says after payments and refunds`() {
        val purchases = listOf(buy(1, 1, "Tenis", 1_000.0, "2026-12-01"), buy(2, 1, "Cena", 600.0, "2026-12-15", "|1;Papá|1|10000@5"), buy(3, 1, "Súper", 400.0, "2026-12-20"))
        val payments = listOf(Payment(1, 1, null, 1_100.0, at("2026-12-22"), person = "Papá"), Payment(2, 1, 3, 100.0, at("2026-12-23"), kind = PaymentKind.REFUND))
        val summary = PersonSummaries.of("Papá", listOf(united), purchases, payments, now)
        val card = SharedPurchases.onCard(united, purchases, PaymentAllocationCalculator.allocate(purchases, payments, now), now).single { it.name == "Papá" }
        assertEquals(card.owes, summary.total, 0.0)
        assertEquals(card.purchases, summary.purchases.size)
        assertTrue(text(summary), "ya pusiste" in text(summary))
        assertTrue("Todo pagado: no hay nada que mandar", of(purchases.take(1), Payment(1, 1, 1, 1_000.0, at("2026-12-22"), person = "Papá")).cards.isEmpty())
    }

    @Test fun `months still to come are not asked for yet`() {
        val phone = buy(1, 1, "Celular", 12_000.0, "2026-11-20", months = 12)
        val summary = of(listOf(phone, buy(2, 1, "Rappi", 378.0, "2026-12-25")))
        assertEquals(12_378.0, summary.total, 0.0)
        assertEquals(1_378.0, summary.now, 0.0)
        val message = text(summary)
        assertTrue(message, "• Celular, a 12 meses: $1,000.00 este mes (te faltan $12,000.00 en total)" in message)
        assertTrue(message, message.endsWith("Por ahora te tocan $1,378.00. Con los meses que faltan son $12,378.00."))
        // Ya puso la de este mes.
        val current = of(listOf(phone), Payment(1, 1, 1, 1_000.0, at("2026-12-22"), person = "Papá"))
        assertEquals(0.0, current.now, 0.0)
        assertTrue(text(current), "vas al corriente, la próxima es de $1,000.00" in text(current) && "Por ahora no te toca nada" in text(current))
    }

    @Test fun `a purchase from another year says which one`() {
        assertTrue("20 de diciembre de 2025" in text(of(listOf(buy(1, 1, "Viaje", 100.0, "2025-12-20")))))
    }
}
