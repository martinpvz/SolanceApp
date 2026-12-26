package com.example.solanceapp.utils

import com.example.solanceapp.data.model.Additionals
import com.example.solanceapp.data.model.AdditionalCard
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.PaymentKind
import com.example.solanceapp.data.model.Receipt
import com.example.solanceapp.data.model.Share
import com.example.solanceapp.data.model.Split
import com.example.solanceapp.data.model.Transaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

class SharedPurchasesTest {
    private fun at(day: String) = LocalDate.parse(day).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private val now = at("2026-12-20")
    private val half = "|1;Papá|1"
    private val card = CreditCard(1, "Oro", CardType.VISA, BankType.BBVA, "4821", 50_000.0, 12, 2)

    private fun buy(id: Long, amount: Double, day: String, split: String = half, months: Int = 0) =
        Transaction(id, 1, "Compra $id", amount, date = at(day), split = split, isInstallment = months > 0, installmentMonths = months)
    private fun pay(id: Long, amount: Double, purchase: Long? = 1, person: String? = null, day: String = "2026-12-15", kind: PaymentKind = PaymentKind.PAYMENT) =
        Payment(id, 1, purchase, amount, at(day), kind = kind, person = person)
    private fun allocate(purchases: List<Transaction>, vararg payments: Payment) = PaymentAllocationCalculator.allocate(purchases, payments.toList(), now)
    private fun TransactionPaymentAllocation.owes(name: String) = people.single { it.name == name }.owes

    // --- Reparto

    @Test fun `cents and percentages always add up`() {
        assertEquals(listOf(3334L, 3333L, 3333L), Split.portions(10_000, listOf(1, 1, 1)))
        assertEquals(listOf(34, 33, 33), Split.percents(listOf(Share("", 1), Share("Ana", 1), Share("Luis", 1))))
        val random = Random(7)
        repeat(500) {
            val weights = List(random.nextInt(1, 8)) { random.nextInt(1, 100) }
            val total = random.nextLong(1, 9_999_999)
            assertEquals(total, Split.portions(total, weights).sum())
        }
    }

    @Test fun `huge amounts are split without overflowing`() {
        assertEquals(listOf(50_000_000_000L, 50_000_000_000L), Split.divide(100_000_000_000L, listOf(9_000_000_000L, 9_000_000_000L)))
        assertEquals("El que debe el triple recibe el triple", listOf(2_500_000_000L, 7_500_000_000L), Split.divide(10_000_000_000L, listOf(3_000_000_000L, 9_000_000_000L)))
        val purchases = listOf(buy(1, 90_000_000.0, "2026-12-01", "Ana|1;Papá|3"))
        val people = SharedPurchases.onCard(card, purchases, allocate(purchases, pay(1, 80_000_000.0)), now)
        assertEquals(80_000_000.0, people.filterNot { it.isYou }.sumOf { it.toYou }, 0.001)
        assertEquals(60_000_000.0, people.single { it.name == "Papá" }.toYou, 0.01)
    }

    @Test fun `joining the same person never loses a share`() {
        val joined = Split.parse(Split.format(listOf(Share("", 500_000), Share("Papá", 800_000), Share("papá", 700_000))))
        assertEquals(listOf(25, 75), Split.percents(joined))
        assertEquals(joined, Split.parse(Split.normalize(Split.format(joined))))
    }

    @Test fun `what he paid too much covers what else he owes, not what is yours`() {
        // Le devolvieron toda la primera después de pagarla.
        val purchases = listOf(buy(1, 1_000.0, "2026-12-01", "Papá|1"), buy(2, 700.0, "2026-12-02", ""), buy(3, 600.0, "2026-12-03", "Papá|1"))
        val result = allocate(purchases, pay(1, 1_000.0, person = "Papá"), pay(2, 1_000.0, kind = PaymentKind.REFUND, day = "2026-12-16"))
        assertEquals(0.0, result.getValue(3).owes("Papá"), 0.0)
        assertEquals("Lo que ya no debe él te queda a favor", 300.0, result.getValue(2).remainingAmount, 0.0)
        assertEquals("No se cuenta dos veces", 0.0, result.getValue(1).people.single { it.name == "Papá" }.extra, 0.0)
        // Si tú ya habías pagado su parte, su pago lo deja a mano contigo.
        val half = listOf(buy(1, 1_000.0, "2026-12-01"), buy(2, 700.0, "2026-12-02", ""))
        val back = allocate(half, pay(1, 1_000.0, day = "2026-12-10"), pay(2, 500.0, person = "Papá"))
        assertEquals(0.0, back.getValue(1).owes("Papá"), 0.0)
        assertEquals(200.0, back.getValue(2).remainingAmount, 0.0)
    }

    @Test fun `anyone can reach the whole purchase except over who already paid`() {
        assertEquals(listOf(0, 100), com.example.solanceapp.ui.components.stepPercent(listOf(5, 95), 1, true))
        assertEquals(listOf(5, 95), com.example.solanceapp.ui.components.stepPercent(listOf(0, 100), 1, false))
        assertEquals("Quien ya puso dinero no se queda sin parte", listOf(0, 99, 1), com.example.solanceapp.ui.components.stepPercent(listOf(2, 97, 1), 1, true, listOf(0, 0, 1)))
        val random = Random(3)
        repeat(500) {
            var parts = Split.portions(100, List(random.nextInt(2, 6)) { random.nextInt(1, 9) }).map { it.toInt() }
            repeat(8) { parts = com.example.solanceapp.ui.components.stepPercent(parts, random.nextInt(parts.size), random.nextBoolean()) }
            assertTrue(parts.toString(), parts.sum() == 100 && parts.all { it in 0..100 })
        }
    }

    @Test fun `frequent people start with the family and remember who you add`() {
        val start = com.example.solanceapp.data.model.FrequentPeople()
        assertEquals(listOf("Papá", "Mamá", "Pareja", "Hermano", "Hermana"), start.suggestions(emptyList()))
        assertEquals("Lo usado va primero y no se repite por un acento", listOf("Luis", "Papá", "Mamá", "Pareja", "Hermano", "Hermana"), start.suggestions(listOf("Luis", "papa")))
        val edited = start.with("Tía Lupita").with("tia lupita").without("Hermana").without("Luis")
        assertEquals(listOf("tia lupita", "Papá", "Mamá", "Pareja", "Hermano"), edited.suggestions(listOf("Luis")))
        assertEquals("Volver a escribirla la regresa", true, "Luis" in edited.with("Luis").suggestions(emptyList()))
        assertEquals(edited, edited.with(" yo "))
        assertEquals("Sin nombre no hay a quién quitar", edited, edited.without(" "))
        val many = (1..150).fold(start) { list, n -> list.with("P$n") }
        assertEquals(100, many.saved.size)
        assertEquals("La última que se agregó siempre queda", "P150", many.saved.last())
    }

    @Test fun `the same person with and without an accent has one account`() {
        assertTrue(Split.same("Papa", "papá") && Split.same("JOSÉ", "jose"))
        assertFalse("La ñ es otra letra", Split.same("Toño", "Tono"))
        val purchases = listOf(buy(1, 1_000.0, "2026-12-01", "Papa|1"), buy(2, 600.0, "2026-12-02", "|1;Papá|1"))
        val result = allocate(purchases, pay(1, 1_200.0, purchase = null, person = "Papá"))
        assertEquals(listOf("Papá" to 100.0), SharedPurchases.owed(result.values))
        assertEquals(listOf("", "Papá"), SharedPurchases.onCard(card, purchases, result, now).map { it.name })
        assertEquals(listOf("Papá"), SharedPurchases.knownPeople(purchases, listOf(card)))
        listOf("Papa", "Papá").forEach { name ->
            val summary = PersonSummaries.of(name, listOf(card), purchases, listOf(pay(1, 1_200.0, purchase = null, person = "Papá")), now)
            assertEquals("Papá" to 100.0, summary.name to summary.total)
        }
        // Las dos formas dentro de una misma compra.
        assertEquals(listOf(Share("", 1), Share("Papá", 2)), Split.parse("|1;Papa|1;Papá|1"))
    }

    @Test fun `money he will give you later does not count yet`() {
        val future = buy(1, 1_000.0, "2026-12-01", "Papá|1|100000@${at("2026-12-25")}")
        assertEquals(1_000.0, allocate(listOf(future)).getValue(1).owes("Papá"), 0.0)
        assertEquals(0.0, PaymentAllocationCalculator.allocate(listOf(future), emptyList(), at("2026-12-26")).getValue(1).owes("Papá"), 0.0)
    }

    @Test fun `a split survives being stored and is empty when it is only yours`() {
        val shares = listOf(Share("", 50), Share("Papá", 50, listOf(Receipt(50_000, 9L))))
        assertEquals("|50;Papá|50|50000@9", Split.format(shares))
        assertEquals(shares, Split.parse(Split.format(shares)))
        assertEquals("", Split.format(listOf(Share("", 1))))
        assertEquals("", Split.normalize("basura;||;|"))
        assertEquals("Papá|1", Split.only("Papá"))
        assertEquals("Un nombre con signos no rompe lo guardado", "Ana Luisa|1", Split.only(" Ana|Luisa; "))
        assertEquals("«Yo» no es otra persona", "", Split.only("yo"))
        assertEquals("La misma persona escrita dos veces es una", "|1;papá|2", Split.format(listOf(Share("", 1), Share("papá", 1), Share("Papá", 1))))
    }

    @Test fun `the mark says whose it is`() {
        assertNull(Split.label(""))
        assertEquals("Papá", Split.label("Papá|1"))
        assertEquals("25% tuyo", Split.label("|1;Luis|1;Ana|1;Diego|1"))
        assertEquals("Ana y Luis", Split.label("Ana|1;Luis|1"))
        assertEquals("3 personas", Split.label("Ana|1;Luis|1;Diego|1"))
    }

    @Test fun `additional cards are cleaned`() {
        assertEquals(listOf(AdditionalCard("Papá", "4830")), Additionals.parse("Papá|4830;|1111;Ana|12;Luis|4830"))
        assertTrue(card.copy(additionals = "Papá|4830").hasEnding("4830"))
    }

    // --- Pagos

    @Test fun `dad pays 500 of his half and you still owe yours`() {
        val result = allocate(listOf(buy(1, 2_000.0, "2026-12-01")), pay(1, 500.0, person = "Papá")).getValue(1)
        assertEquals("La tarjeta baja de verdad", 1_500.0, result.remainingAmount, 0.0)
        assertEquals(500.0, result.owes("Papá"), 0.0)
        assertEquals(1_000.0, result.owes(""), 0.0)
        assertEquals(500.0, result.owedByOthers, 0.0)
    }

    @Test fun `paying everything yourself leaves dad owing you`() {
        val result = allocate(listOf(buy(1, 2_000.0, "2026-12-01")), pay(1, 2_000.0)).getValue(1)
        assertEquals(0.0, result.remainingAmount, 0.0)
        assertEquals(0.0, result.owes(""), 0.0)
        assertEquals(1_000.0, result.owes("Papá"), 0.0)
    }

    @Test fun `money given to you lowers his debt but not the card`() {
        val result = allocate(listOf(buy(1, 2_000.0, "2026-12-01", "|1;Papá|1|100000@5"))).getValue(1)
        assertEquals(2_000.0, result.remainingAmount, 0.0)
        assertEquals(0.0, result.owes("Papá"), 0.0)
        assertEquals("Ahora te toca pagarlo a ti", 2_000.0, result.owes(""), 0.0)
        // Aunque la compra sea toda de otra persona.
        val his = allocate(listOf(buy(1, 2_000.0, "2026-12-01", "Papá|1|200000@5"))).getValue(1)
        assertEquals(listOf("" to 2_000.0, "Papá" to 0.0), his.people.map { it.name to it.owes })
        assertEquals("Mientras no te dé nada, solo aparece él", listOf("Papá"), allocate(listOf(buy(1, 2_000.0, "2026-12-01", "Papá|1"))).getValue(1).people.map { it.name })
    }

    @Test fun `a refund is shared and paying too much is told`() {
        val result = allocate(listOf(buy(1, 2_000.0, "2026-12-01")), pay(1, 900.0, person = "papá"), pay(2, 400.0, kind = PaymentKind.REFUND)).getValue(1)
        val dad = result.people.single { !it.isYou }
        assertEquals(800.0, dad.share, 0.0)
        assertEquals(100.0, dad.extra, 0.0)
        assertEquals(700.0, result.remainingAmount, 0.0)
        assertEquals("Lo que él puso de más baja lo tuyo", 700.0, result.owes(""), 0.0)
    }

    @Test fun `your payments to the whole card cover yours first`() {
        val purchases = listOf(buy(1, 1_000.0, "2026-11-20", "Papá|1"), buy(2, 600.0, "2026-12-01", ""))
        val result = allocate(purchases, pay(1, 600.0, purchase = null))
        assertEquals(1_000.0, result.getValue(1).remainingAmount, 0.0)
        assertEquals(0.0, result.getValue(2).remainingAmount, 0.0)
        // Lo que sobra sí cubre lo de los demás, y te lo siguen debiendo a ti.
        val all = allocate(purchases, pay(1, 1_600.0, purchase = null))
        assertEquals(0.0, all.getValue(1).remainingAmount, 0.0)
        assertEquals(1_000.0, all.getValue(1).owes("Papá"), 0.0)
    }

    @Test fun `his payments to the whole card cover his purchases first`() {
        val purchases = listOf(buy(1, 500.0, "2026-11-20", ""), buy(2, 300.0, "2026-11-25", "Papá|1"), buy(3, 400.0, "2026-12-01"))
        val result = allocate(purchases, pay(1, 450.0, purchase = null, person = "PAPÁ"))
        assertEquals(500.0, result.getValue(1).remainingAmount, 0.0)
        assertEquals(0.0, result.getValue(2).owes("Papá"), 0.0)
        assertEquals(50.0, result.getValue(3).owes("Papá"), 0.0)
        assertEquals(200.0, result.getValue(3).owes(""), 0.0)
        val more = allocate(purchases, pay(1, 700.0, purchase = null, person = "Papá"))
        assertEquals("Lo que puso de más baja lo demás", 300.0, more.getValue(1).remainingAmount, 0.0)
    }

    @Test fun `without shared purchases payments work as always`() {
        val random = Random(3)
        repeat(100) {
            val purchases = List(5) { buy(it + 1L, random.nextInt(100, 90_000) / 100.0, "2026-1${random.nextInt(0, 3)}-0${random.nextInt(1, 9)}", "") }
            val payments = Array(4) { pay(it + 1L, random.nextInt(100, 90_000) / 100.0, (random.nextInt(0, 6)).toLong().takeIf { id -> id > 0 }) }
            val result = allocate(purchases, *payments)
            val left = MoneyMath.sumMinor(purchases.map { it.amount }) - MoneyMath.sumMinor(payments.map { it.amount })
            assertEquals(left.coerceAtLeast(0L), MoneyMath.sumMinor(result.values.map { it.remainingAmount }))
        }
    }

    // --- Meses sin intereses

    private fun plan(purchase: Transaction, person: String, billed: Int, vararg payments: Payment): PersonPlan {
        val allocation = allocate(listOf(purchase), *payments).getValue(purchase.id)
        return SharedPurchases.plan(purchase, allocation.people.single { it.name == person }, allocation.refunded, billed)
    }

    @Test fun `each one follows their own months`() {
        val laptop = buy(1, 12_000.0, "2026-10-05", months = 12)
        // Él paga su primera mensualidad; tú, tres de las tuyas.
        val payments = arrayOf(pay(1, 500.0, person = "Papá"), pay(2, 1_500.0))
        val dad = plan(laptop, "Papá", 3, *payments)
        val you = plan(laptop, "", 3, *payments)
        assertEquals(1 to 3, dad.coveredMonths to you.coveredMonths)
        assertEquals("Le faltan dos de las tres ya cobradas", 1_000.0, dad.dueNow, 0.0)
        assertEquals("Tú vas al corriente", 0.0, you.dueNow, 0.0)
        assertEquals(500.0, dad.pending.first(), 0.0)
        assertEquals(11, dad.pending.size)
        assertEquals(5_500.0, MoneyMath.sumMajor(dad.pending), 0.0)
    }

    @Test fun `half a month paid is remembered and a refund cancels from the last`() {
        val laptop = buy(1, 12_000.0, "2026-10-05", months = 12)
        val some = plan(laptop, "Papá", 2, pay(1, 700.0, person = "Papá"))
        assertEquals(300.0, some.pending.first(), 0.0)
        assertEquals(300.0, some.dueNow, 0.0)
        val refunded = plan(laptop, "Papá", 2, pay(1, 2_000.0, kind = PaymentKind.REFUND))
        assertEquals(10, refunded.months)
        assertEquals(5_000.0, MoneyMath.sumMajor(refunded.pending), 0.0)
        assertEquals(1_000.0, refunded.dueNow, 0.0)
    }

    @Test fun `what he gave you is the first thing you must pay`() {
        val laptop = buy(1, 12_000.0, "2026-10-05", "|1;Papá|1|50000@5", 12)
        val you = plan(laptop, "", 1)
        assertEquals("Tu mensualidad y la que él te dio", 1_000.0, you.dueNow, 0.0)
        assertEquals(0.0, plan(laptop, "Papá", 1).dueNow, 0.0)
    }

    @Test fun `months of everyone add up to the purchase whatever happens`() {
        val random = Random(11)
        repeat(400) { round ->
            val months = listOf(3, 6, 9, 12, 18, 24).random(random)
            val names = listOf("", "Papá", "Ana", "Luis").shuffled(random).take(random.nextInt(2, 5))
            val split = Split.format(names.map { Share(it, random.nextInt(1, 60)) })
            val purchase = buy(1, random.nextInt(1_000, 3_000_000) / 100.0, "2026-06-05", split, months)
            val payments = List(random.nextInt(0, 6)) {
                pay(it + 1L, random.nextInt(1, 200_000) / 100.0, 1L.takeIf { random.nextInt(3) > 0 }, names.random(random).ifEmpty { null },
                    kind = if (random.nextInt(6) == 0) PaymentKind.REFUND else PaymentKind.PAYMENT)
            }
            val allocation = allocate(listOf(purchase), *payments.toTypedArray()).getValue(1)
            val paid = MoneyMath.sumMinor(payments.map { it.amount })
            assertEquals("vuelta $round", (MoneyMath.toMinor(purchase.amount) - paid).coerceAtLeast(0L), MoneyMath.toMinor(allocation.remainingAmount))
            val shares = allocation.people.filter { it.percent > 0 || !it.isYou }
            assertEquals("vuelta $round", MoneyMath.toMinor(purchase.amount) - MoneyMath.toMinor(allocation.refunded), MoneyMath.sumMinor(shares.map { it.share }))
            // Nadie debe de menos: entre todos cubren lo que falta en la tarjeta.
            assertTrue("vuelta $round", MoneyMath.sumMinor(allocation.people.map { it.owes }) >= MoneyMath.toMinor(allocation.remainingAmount))
            allocation.people.forEach { person ->
                var before = 0.0
                (0..months).forEach { billed ->
                    val plan = SharedPurchases.plan(purchase, person, allocation.refunded, billed)
                    assertEquals("vuelta $round", person.owes, MoneyMath.sumMajor(plan.pending), 0.0)
                    assertTrue("vuelta $round", plan.dueNow in before..person.owes && plan.pending.all { it > 0 })
                    before = plan.dueNow
                }
                assertEquals("vuelta $round", person.owes, before, 0.0)
            }
        }
    }

    @Test fun `his payment to the card reaches what is already billed before future months`() {
        val laptop = buy(1, 12_000.0, "2026-11-05", "Papá|1", 12)
        val dinner = buy(2, 800.0, "2026-12-10", "Papá|1")
        val result = allocate(listOf(laptop, dinner), pay(1, 1_800.0, purchase = null, person = "Papá"))
        assertEquals(11_000.0, result.getValue(1).owes("Papá"), 0.0)
        assertEquals(0.0, result.getValue(2).owes("Papá"), 0.0)
    }

    // --- Tarjeta

    @Test fun `the card says what each one owes and since when`() {
        val shared = card.copy(additionals = "Papá|4830")
        val purchases = listOf(buy(1, 12_000.0, "2026-11-20", months = 12), buy(2, 300.0, "2026-12-01", ""), buy(3, 900.0, "2026-12-02", "Ana|1"), buy(4, 700.0, "2026-12-14", "Papá|1"))
        val allocations = allocate(purchases, pay(1, 900.0, purchase = 3))
        val people = SharedPurchases.onCard(shared, purchases, allocations, now)
        assertEquals(listOf("", "Papá", "Ana"), people.map { it.name })
        val (you, dad, ana) = people
        assertEquals(6_300.0, you.owes, 0.0)
        assertEquals(6_700.0, dad.owes, 0.0)
        assertEquals("Una mensualidad; la del 14 entra al siguiente corte", 500.0, dad.dueNow, 0.0)
        assertEquals("4830", dad.digits)
        assertEquals("Ya la pagaste tú", 900.0, ana.toYou, 0.0)
        assertTrue(SharedPurchases.onCard(card, listOf(purchases[1]), allocations, now).isEmpty())
        assertEquals(listOf("Papá" to 6_700.0, "Ana" to 900.0), SharedPurchases.owed(allocations.values))
        assertEquals(listOf("Papá", "Ana"), SharedPurchases.knownPeople(purchases, listOf(shared), 1))
    }

    @Test fun `an additional ending finds the account and who carries it`() {
        val shared = card.copy(additionals = "Papá|4830")
        assertEquals(shared, DetectedCardMatcher.match(listOf(shared, card.copy(id = 2, lastFourDigits = "1111")), "4830", "BBVA"))
        assertEquals("Papá", DetectedCardMatcher.holder(shared, "4830"))
        assertNull(DetectedCardMatcher.holder(shared, "4821"))
    }
}
