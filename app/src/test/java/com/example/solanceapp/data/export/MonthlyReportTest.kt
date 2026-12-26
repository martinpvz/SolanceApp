package com.example.solanceapp.data.export

import android.graphics.Bitmap
import android.graphics.Canvas
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.PaymentKind
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.utils.MoneyMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, sdk = [35])
class MonthlyReportTest {
    private val zone = ZoneId.of("America/Mexico_City")
    private val card = CreditCard(1, "Diaria", CardType.VISA, BankType.BBVA, "1234", 10_000.0, 15, 5)
    private fun day(month: Int, day: Int) = LocalDate.of(2026, month, day).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

    private val report = MonthlyReport.build(
        YearMonth.of(2026, 5), listOf(card),
        listOf(
            Transaction(1, 1, "=SUMA(A1), \"raro\"", 100.0, "General", day(5, 2), tags = "viaje", split = "|1;Papá|1"),
            Transaction(2, 1, "Steam", 370.0, "Entretenimiento", day(5, 3), originalAmount = 19.99, originalCurrency = "USD"),
            Transaction(3, 1, "Laptop", 12_000.0, "Tecnología", day(4, 3), isInstallment = true, installmentMonths = 12),
        ),
        listOf(Payment(1, 1, null, 500.0, day(5, 10)), Payment(2, 1, 2, 70.0, day(5, 12), kind = PaymentKind.REFUND)), zone, now = day(12, 31),
    )

    @Test fun `the spreadsheet has one row per movement and never a formula`() {
        assertEquals(370.0 + 100.0, report.bought, 0.0)
        assertEquals(70.0, report.refunded, 0.0)
        assertEquals(500.0, report.paid, 0.0)
        val lines = report.csv().removePrefix("\uFEFF").trimEnd().split("\r\n")
        assertEquals(5, lines.size)
        assertEquals("2026-05-02,Compra,\"'=SUMA(A1), \"\"raro\"\"\",General,Diaria 1234,100.00,,,#viaje,,Tú 50% · Papá 50%", lines[1])
        assertEquals("2026-05-03,Compra,Steam,Entretenimiento,Diaria 1234,370.00,,US$19.99,,,", lines[2])
        assertEquals("2026-05-12,Devolución,Steam,Entretenimiento,Diaria 1234,-70.00,,,,,", lines[4])
    }

    @Test fun `the totals always match the listed rows`() {
        val purchases = listOf(Transaction(1, 1, "Abrigo", 500.0, "Ropa y Accesorios", day(3, 20)), Transaction(2, 1, "Boletos", 900.0, "Viajes", day(4, 25)))
        val back = listOf(Payment(1, 1, 1, 500.0, day(4, 2), kind = PaymentKind.REFUND), Payment(2, 1, null, 80.0, day(4, 28), kind = PaymentKind.CASHBACK, category = "Viajes"))
        // El 10 de abril los boletos y la bonificación todavía no pasan.
        val april = MonthlyReport.build(YearMonth.of(2026, 4), listOf(card), purchases, back, zone, now = day(4, 10))
        assertEquals(listOf(-500.0), april.rows.map { it.amount })
        assertEquals(0.0, april.bought, 0.0)
        assertEquals(500.0, april.refunded, 0.0)
        assertEquals(emptyList<Pair<String, Double>>(), april.categories)
        val complete = MonthlyReport.build(YearMonth.of(2026, 4), listOf(card), purchases, back, zone, now = day(6, 1))
        assertEquals(MoneyMath.sumMajor(complete.rows.map { it.amount }), complete.bought - complete.refunded - complete.paid, 0.0)
        assertEquals(listOf("Viajes" to 900.0), complete.categories)
        assertEquals("' =1+1", MonthlyReport.text(" =1+1"))
    }

    /** El PDF se dibuja en un lienzo cualquiera: aquí en imágenes, porque Robolectric no trae el motor de PDF. */
    @Test fun `a long month continues on more pages`() {
        val many = MonthlyReport.build(YearMonth.of(2026, 5), listOf(card), (1L..120L).map { Transaction(it, 1, "Compra número $it", 10.0, "General", day(5, 1 + (it % 28).toInt())) }, emptyList(), zone, now = day(12, 31))
        fun pages(value: MonthlyReport): List<Bitmap> = buildList {
            value.draw { Bitmap.createBitmap(MonthlyReport.PAGE_WIDTH, MonthlyReport.PAGE_HEIGHT, Bitmap.Config.ARGB_8888).also { page -> page.eraseColor(android.graphics.Color.WHITE); add(page) }.let(::Canvas) }
        }
        assertEquals(1, pages(report).size)
        val long = pages(many)
        assertTrue("120 renglones ocupan varias hojas: ${long.size}", long.size in 5..7)
        val dir = File(System.getenv("RENDER_DIR") ?: "build/renders").apply { mkdirs() }
        listOf("report" to pages(report).first(), "report_last" to long.last()).forEach { (name, page) -> File(dir, "$name.png").outputStream().use { page.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }
}
