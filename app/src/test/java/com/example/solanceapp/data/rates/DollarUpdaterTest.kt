package com.example.solanceapp.data.rates

import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.repository.FinanceRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [35])
class DollarUpdaterTest {
    @get:Rule val folder = TemporaryFolder()
    private val zone = ZoneId.systemDefault()
    private val asked = mutableListOf<String>()
    private val rates = DollarRates()
    private val finance = mockk<FinanceRepository>()
    private val file by lazy { File(folder.root, "dollar.txt") }
    private val card = CreditCard(1, "Viajera", CardType.VISA, BankType.BANORTE, "1234", 50_000.0, 15, 5)
    private fun at(day: String) = LocalDate.parse(day).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
    private fun row(day: String, rate: Double, quote: String = "MXN") = """{"date":"$day","base":"USD","quote":"$quote","rate":$rate}"""
    private fun updater(answer: (String) -> String) = DollarUpdater(file, finance, rates) { asked += it; answer(it) }

    @Test fun `rates are read, absurd ones ignored and weekends use the last one`() {
        val table = DollarTable(DollarUpdater.parse("[${row("2026-12-23", 19.9072)},${row("2026-12-24", 19.851)},${row("2026-12-22", 0.05)},${row("2026-12-21", 1.0, "USD")}]"))
        assertEquals(19.851, table.on(at("2026-12-27"))!!, 0.0)
        assertEquals(19.9072, table.on(at("2026-12-23"))!!, 0.0)
        assertEquals("Antes del primero vale el primero", 19.9072, table.on(at("2026-12-01"))!!, 0.0)
        assertEquals(table.format(), DollarTable.parse(table.format()).format())
        assertTrue(DollarTable.parse("basura\n5=\n=3\n7=NaN\n8=900").isEmpty)
        assertNull(DollarTable().on(at("2026-12-27")))
    }

    @Test fun `it asks only for dates and only for what is missing`() = runBlocking {
        val updater = updater { if ("from=2025-12-25" in it) "[${row("2025-12-26", 18.0)},${row("2026-12-24", 19.851)}]" else "[${row("2026-12-28", 19.9)}]" }
        assertTrue(updater.refresh(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-12-27"), now = 100_000_000))
        assertEquals("https://api.frankfurter.dev/v2/rates?from=2025-12-25&base=USD&quotes=MXN&providers=BANXICO", asked.single())
        assertTrue("Acaba de consultarse", updater.refresh(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-12-27"), now = 100_000_001))
        assertEquals(1, asked.size)
        assertTrue(updater.refresh(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-12-28"), now = 200_000_000))
        assertTrue("from=2026-12-21" in asked.last())
        assertEquals("Lo anterior se conserva", 18.0, rates.table.value.on(at("2026-01-02"))!!, 0.0)
        assertEquals("Y se guarda para usarse sin internet", 19.9, DollarTable.parse(file.readText()).latest!!, 0.0)
    }

    @Test fun `an incomplete row does not lose the rest`() {
        val rows = """[{"date":"2026-12-22","base":"USD","quote":"MXN","rate":null},{"base":"USD"},7,{"date":"ayer","base":"USD","quote":"MXN","rate":19},${row("2026-12-24", 19.851)}]"""
        assertEquals(mapOf(LocalDate.parse("2026-12-24").toEpochDay() to 19.851), DollarUpdater.parse(rows))
    }

    @Test fun `a source with less history is asked for it only once`() = runBlocking {
        val today = LocalDate.parse("2026-12-27"); val from = LocalDate.parse("2020-01-01")
        assertTrue(updater { "[${row("2024-05-02", 17.0)},${row("2026-12-24", 19.851)}]" }.refresh(from, today, now = 100_000_000))
        // Al abrir la app otra vez se lee lo guardado y solo se pide lo nuevo.
        val again = updater { "[${row("2026-12-24", 19.851)}]" }; again.load()
        val before = rates.table.value
        assertTrue(again.refresh(from, today, now = 200_000_000)); assertTrue(again.refresh(from, today, now = 200_000_001))
        assertEquals(2, asked.size)
        assertTrue("from=2026-12-21" in asked.last())
        assertTrue("Si no hay nada nuevo, nadie recalcula", before === rates.table.value)
        assertEquals(listOf("dollar.txt"), folder.root.list()!!.toList())
        // Un archivo de la versión anterior, sin esa línea, también se entiende.
        file.writeText("20811=19.851"); again.load()
        assertEquals(19.851, rates.table.value.latest!!, 0.0)
    }

    @Test fun `returning to the app during a download does not start another`() = runBlocking {
        every { finance.getAllCards() } returns flowOf(listOf(card.copy(rewards = "MILES|A|0|1|0|0|*=2")))
        every { finance.getAllTransactions() } returns flowOf(emptyList())
        val today = LocalDate.now(); var running = 0
        val updater = DollarUpdater(file, finance, rates) {
            asked += it; assertEquals(1, ++running); kotlinx.coroutines.delay(300); running--
            "[${row(today.withDayOfYear(1).minusDays(1).toString(), 18.0)},${row(today.toString(), 19.5)}]"
        }
        val job = launch { updater.watch() }
        repeat(4) { kotlinx.coroutines.delay(50); updater.check() }
        withTimeout(5_000) { rates.table.first { !it.isEmpty } }; kotlinx.coroutines.delay(400)
        assertEquals(1, asked.size)
        job.cancel()
    }

    @Test fun `without Banxico another source answers and without internet nothing breaks`() = runBlocking {
        val day = LocalDate.parse("2026-12-27")
        assertTrue(updater { if ("BANXICO" in it) "[]" else "[${row("2026-12-24", 19.8)}]" }.refresh(day.withDayOfYear(1), day))
        assertEquals(19.8, rates.table.value.latest!!, 0.0)
        assertFalse(updater { throw IOException("sin red") }.refresh(LocalDate.parse("2024-01-01"), day))
        assertFalse(updater { "<html>" }.refresh(LocalDate.parse("2024-01-01"), day))
        assertEquals(19.8, rates.table.value.latest!!, 0.0)
    }

    @Test fun `nothing is asked until a card gives by dollar`() = runBlocking {
        val today = LocalDate.now()
        val cards = MutableStateFlow(listOf(card, card.copy(id = 2, rewards = "MILES|A|18|1|0|0|*=2"), card.copy(id = 3, cashback = "*=1")))
        every { finance.getAllCards() } returns cards
        every { finance.getAllTransactions() } returns flowOf(listOf(Transaction(1, 1, "Hotel", 100.0, date = at("2024-05-08"))))
        val updater = updater { "[${row(today.toString(), 19.5)},${row("2023-12-26", 17.0)}]" }
        val job = launch { updater.watch() }
        repeat(20) { kotlinx.coroutines.yield() }; kotlinx.coroutines.delay(200)
        assertTrue(asked.isEmpty())
        cards.value = listOf(card.copy(rewards = "MILES|A|0|1|0|0|*=2"))
        withTimeout(5_000) { rates.table.first { !it.isEmpty } }
        assertTrue("Desde el año de la primera compra", "from=2023-12-25" in asked.single())
        job.cancel()
    }
}
