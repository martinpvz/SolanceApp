package com.example.solanceapp.utils

import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Reminder
import com.example.solanceapp.data.model.Reminder.Until
import com.example.solanceapp.data.model.Transaction
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemindersTest {
    private val zone = ZoneId.systemDefault()
    private val monday = LocalDateTime.of(2026, 12, 28, 10, 0)
    private val card = CreditCard(1, "Oro", CardType.VISA, BankType.BBVA, "4821", 50_000.0, 12, 2)
    private fun millis(date: String, hour: Int = 12) = LocalDate.parse(date).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
    private fun buy(split: String, amount: Double = 2_000.0, months: Int = 0, date: String = "2026-12-21") = Transaction(1, 1, "Súper", amount, date = millis(date),
        split = split, isInstallment = months > 0, installmentMonths = months, installmentMonthlyAmount = if (months > 0) amount / months else 0.0)
    private fun notice(purchase: Transaction, vararg payments: Payment, now: String = "2026-12-26"): ReminderNotice {
        val allocation = PaymentAllocationCalculator.allocate(listOf(purchase), payments.toList()).getValue(1)
        return ReminderNotice(purchase, card, Reminders.debts(purchase, card, allocation, millis(now)), allocation.remainingAmount)
    }

    @Test fun `it is stored and read back, and garbage is no reminder`() {
        val reminder = Reminder(monday, weekly = true, until = Until.PEOPLE, snoozed = monday.plusDays(1))
        assertEquals("2026-12-28T10:00|W|PEOPLE|2026-12-29T10:00", reminder.format())
        assertEquals(reminder, Reminder.parse(reminder.format()))
        listOf("", "hola", "2026-99-99T10:00|W").forEach { assertNull(it, Reminder.parse(it)); assertEquals("", Reminder.normalize(it)) }
        assertEquals("Un valor de una versión futura no rompe nada", Until.REMOVED, Reminder.parse("2026-12-28T10:00||OTRO|")!!.until)
    }

    @Test fun `once goes away and weekly keeps its day even after weeks turned off`() {
        assertNull(Reminder(monday).after(monday))
        val weekly = Reminder(monday, weekly = true)
        assertEquals(monday.plusWeeks(1), weekly.after(monday)!!.at)
        assertEquals(monday.plusWeeks(3), weekly.after(monday.plusWeeks(2).plusHours(5))!!.at)
    }

    @Test fun `tomorrow does not move the weekday it repeats on`() {
        val fired = Reminder(monday, weekly = true, until = Until.PEOPLE)
        val snoozed = Reminder.snooze(fired.after(monday), fired, monday.plusHours(3))
        assertEquals(monday.plusDays(1), snoozed.next)
        val later = snoozed.after(monday.plusDays(1))!!
        assertEquals(monday.plusWeeks(1) to null, later.next to later.snoozed)
        // Uno de una sola vez ya se había quitado: vuelve para mañana, contando desde hoy.
        assertEquals(Reminder(monday.plusDays(5)), Reminder.snooze(null, Reminder(monday), monday.plusDays(4)))
    }

    @Test fun `an old backup does not ring at once`() {
        assertEquals("", Reminder.upcoming(Reminder(monday).format(), monday.plusDays(1)))
        assertEquals(monday.plusWeeks(1), Reminder.parse(Reminder.upcoming(Reminder(monday, true).format(), monday.plusDays(1)))!!.at)
        assertEquals(Reminder(monday).format(), Reminder.upcoming(Reminder(monday).format(), monday.minusDays(1)))
    }

    @Test fun `it stops when the reason is gone`() {
        val half = buy("|1;Papá|1")
        val owing = notice(half, Payment(1, 1, 1, 500.0, millis("2026-12-22"), person = "Papá"))
        assertEquals(listOf(ReminderDebt("Papá", 500.0, 1_000.0)), owing.debts)
        assertEquals(Until.PEOPLE, Reminders.until(false, owing.debts, owing.remaining))
        val settled = notice(half, Payment(1, 1, 1, 1_000.0, millis("2026-12-22"), person = "Papá"))
        val reminder = Reminder(monday, until = Until.PEOPLE)
        assertFalse(Reminders.isDone(reminder, owing.debts, owing.remaining))
        assertTrue("Él ya pagó aunque yo siga debiendo", Reminders.isDone(reminder, settled.debts, settled.remaining))

        val mine = notice(buy(""))
        assertEquals(Until.PAID, Reminders.until(true, mine.debts, mine.remaining))
        assertEquals("De una sola vez suena aunque ya esté pagada", Until.REMOVED, Reminders.until(false, mine.debts, mine.remaining))
        assertEquals("Ya pagada, se repite hasta quitarla", Until.REMOVED, Reminders.until(true, emptyList(), 0.0))
        assertFalse(Reminders.isDone(Reminder(monday, true), emptyList(), 0.0))
        // Pagué toda la tarjeta: a mí me sigue debiendo.
        assertEquals(1_000.0, notice(half, Payment(1, 1, null, 2_000.0, millis("2026-12-22"))).debts.single().amount, 0.0)
    }

    @Test fun `installments remind only the month that is due`() {
        val laptop = buy("|1;Papá|1", 12_000.0, 12, "2026-11-20").copy(description = "Laptop")
        val first = notice(laptop, now = "2026-12-26")
        assertEquals(listOf(500.0 to false), first.debts.map { it.amount to it.upToDate })
        assertEquals("Hola, te recuerdo la mensualidad de Laptop. Te tocan $500.00 este mes.", Reminders.message(first))
        val ahead = notice(laptop, Payment(1, 1, 1, 500.0, millis("2026-12-20"), person = "Papá"), now = "2026-12-26")
        assertEquals(listOf(500.0 to true), ahead.debts.map { it.amount to it.upToDate })
        assertEquals("Hola, te recuerdo la mensualidad de Laptop. La próxima es de $500.00.", Reminders.message(ahead))
    }

    @Test fun `the message says who and how much`() {
        val half = buy("|1;Papá|1")
        assertEquals("Hola, te recuerdo lo de Súper del 21 de diciembre. Te tocan $1,000.00.", Reminders.message(notice(half)))
        val partial = notice(half, Payment(1, 1, 1, 500.0, millis("2026-12-22"), person = "Papá"))
        assertEquals("Hola, te recuerdo lo de Súper del 21 de diciembre. Te faltan $500.00 de los $1,000.00 que te tocan.", Reminders.message(partial))
        assertFalse('$' in Reminders.message(partial, hideAmounts = true))
        val several = notice(buy("Ana|1;Luis|1;Papá|2"))
        assertEquals("Hola, les recuerdo lo de Súper del 21 de diciembre. Ana: $500.00, Luis: $500.00, Papá: $1,000.00.", Reminders.message(several))
        assertEquals("Ana, Luis y Papá", Reminders.names(several.people))
        assertEquals(2_000.0, several.amount, 0.0)
        assertEquals("Ya pagada, el aviso dice lo que costó", 2_000.0, notice(buy(""), Payment(1, 1, 1, 2_000.0, millis("2026-12-22"))).amount, 0.0)
    }

    @Test fun `the suggested days never repeat`() {
        // Sábado 26; el lunes 28 y el pago el 2 de enero.
        assertEquals(listOf("Mañana" to "2026-12-27", "El lunes" to "2026-12-28", "Día de pago · 2 ene" to "2027-01-02"),
            Reminders.days(card, millis("2026-12-26")).map { it.label.replace(".", "") to it.date.toString() })
        assertEquals("En domingo, mañana ya es lunes", listOf("2026-12-28", "2027-01-03", "2027-01-02"), Reminders.days(card, millis("2026-12-27")).map { it.date.toString() })
        (1..60L).forEach { offset ->
            val now = millis(LocalDate.of(2026, 12, 1).plusDays(offset).toString())
            val days = Reminders.days(card, now).map { it.date }
            assertEquals(days.distinct(), days)
            assertTrue(days.all { it.isAfter(LocalDate.of(2026, 12, 1).plusDays(offset)) })
        }
    }

    @Test fun `it is described in plain words`() {
        val today = LocalDate.of(2026, 12, 26)
        assertEquals("Lunes 28 a las 10:00, y cada semana", Reminders.describe(Reminder(monday, true), today))
        assertEquals("Mañana a las 10:00", Reminders.describe(Reminder(monday), today.plusDays(1)))
        assertEquals("Hoy a las 10:00", Reminders.describe(Reminder(monday), today.plusDays(2)))
        assertEquals("Sábado 2 de enero a las 10:00", Reminders.describe(Reminder(LocalDateTime.of(2027, 1, 2, 10, 0)), today))
    }
}
