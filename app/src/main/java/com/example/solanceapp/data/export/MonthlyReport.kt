package com.example.solanceapp.data.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Split
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.ForeignCurrency
import com.example.solanceapp.utils.MoneyMath
import java.io.OutputStream
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Un mes completo para llevarlo fuera de la app: en hoja de cálculo o para imprimir.
 * Los totales salen de los mismos renglones que se listan: sumarlos da siempre lo que dice arriba.
 */
class MonthlyReport private constructor(
    val month: YearMonth, val rows: List<Row>, val bought: Double, val refunded: Double, val paid: Double,
    val categories: List<Pair<String, Double>>,
) {
    /** [amount] es negativo cuando el dinero regresa. */
    data class Row(
        val date: String, val type: String, val concept: String, val category: String, val card: String, val amount: Double,
        val months: Int = 0, val original: String = "", val tags: String = "", val notes: String = "",
        /** De quién es la compra o quién hizo el pago; vacío si eres tú. */
        val person: String = "",
    )

    val title: String get() = month.format(DateTimeFormatter.ofPattern("MMMM yyyy", FormatUtils.mexicanLocale)).replaceFirstChar(Char::titlecase)

    fun csv(): String = buildString {
        // La marca inicial hace que Excel respete los acentos.
        append('\uFEFF')
        append("Fecha,Tipo,Concepto,Categoría,Tarjeta,Importe MXN,Meses,Importe original,Etiquetas,Notas,De quién\r\n")
        rows.forEach { row ->
            append(listOf(row.date, row.type, text(row.concept), text(row.category), text(row.card), MoneyMath.formatInput(row.amount),
                if (row.months > 0) row.months.toString() else "", text(row.original), text(row.tags), text(row.notes), text(row.person)).joinToString(",")).append("\r\n")
        }
    }

    fun pdf(output: OutputStream) {
        val document = PdfDocument()
        try {
            var open: PdfDocument.Page? = null
            draw { number ->
                open?.let(document::finishPage)
                document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, number).create()).also { open = it }.canvas
            }
            open?.let(document::finishPage)
            document.writeTo(output)
        } finally {
            document.close()
        }
    }

    /** [newPage] entrega el lienzo de cada hoja. */
    internal fun draw(newPage: (Int) -> Canvas) = Layout(newPage).draw(this)

    /** Escribe de arriba abajo y abre otra hoja cuando ya no cabe. */
    private class Layout(private val newPage: (Int) -> Canvas) {
        private var number = 0
        private lateinit var page: Canvas
        private var y = 0f
        private val normal = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9.5f; color = INK }
        private val bold = Paint(normal).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        private val soft = Paint(normal).apply { color = SOFT }
        private val heading = Paint(bold).apply { textSize = 13f }
        private val big = Paint(bold).apply { textSize = 22f }
        private val rule = Paint().apply { color = LINE; strokeWidth = .6f }

        private fun space(height: Float) {
            if (number > 0 && y + height <= HEIGHT - MARGIN) return
            page = newPage(++number)
            page.drawText("$number", WIDTH - MARGIN - soft.measureText("$number"), HEIGHT - 24f, soft)
            y = MARGIN
        }

        private fun left(value: String, x: Float, width: Float, paint: Paint) {
            val fits = paint.breakText(value, true, width, null)
            page.drawText(if (fits < value.length) value.take((fits - 1).coerceAtLeast(0)) + "…" else value, x, y, paint)
        }

        private fun right(value: String, x: Float, paint: Paint) = page.drawText(value, x - paint.measureText(value), y, paint)

        fun draw(report: MonthlyReport) {
            val end = WIDTH - MARGIN
            space(120f)
            y += 18f; left("Resumen de ${report.title.lowercase()}", MARGIN, 500f, big)
            y += 30f
            listOf("Compraste" to report.bought, "Te devolvieron" to report.refunded, "Pagaste a tus tarjetas" to report.paid).forEachIndexed { index, (label, amount) ->
                page.drawText(label, MARGIN + index * 175f, y, soft)
                y += 17f; left(FormatUtils.formatCurrency(amount), MARGIN + index * 175f, 165f, heading); y -= 17f
            }
            y += 46f; left("En qué compraste", MARGIN, 400f, heading); y += 8f
            report.categories.forEach { (name, amount) ->
                space(18f); y += 16f
                left(name, MARGIN, 300f, normal); right(FormatUtils.formatCurrency(amount), end, normal)
            }
            // El título nunca se queda solo al pie de la hoja.
            space(34f + 8f + 30f); y += 34f; left("Movimientos", MARGIN, 400f, heading); y += 8f
            report.rows.forEach { row ->
                space(30f); y += 16f
                left(row.date, MARGIN, 58f, soft)
                val amount = FormatUtils.formatCurrency(row.amount)
                val paint = if (row.amount < 0) soft else bold
                right(amount, end, paint)
                left(row.concept, MARGIN + 64f, 230f, bold)
                // La tarjeta usa lo que deje libre el importe.
                left(row.card, MARGIN + 300f, end - paint.measureText(amount) - 10f - (MARGIN + 300f), soft)
                y += 11f
                left(listOf(row.type, row.category, if (row.months > 0) "${row.months} meses" else "", row.original, row.tags, row.person).filter { it.isNotBlank() }.joinToString(" · "),
                    MARGIN + 64f, 400f, soft)
                page.drawLine(MARGIN, y + 5f, end, y + 5f, rule); y += 3f
            }
        }

        private companion object {
            const val WIDTH = PAGE_WIDTH
            const val HEIGHT = PAGE_HEIGHT
            const val MARGIN = 48f
            val INK = Color.rgb(24, 26, 22)
            val SOFT = Color.rgb(104, 108, 98)
            val LINE = Color.rgb(222, 224, 216)
        }
    }

    companion object {
        /** Carta, en puntos. */
        internal const val PAGE_WIDTH = 612
        internal const val PAGE_HEIGHT = 792

        fun build(month: YearMonth, cards: List<CreditCard>, transactions: List<Transaction>, payments: List<Payment>, zone: ZoneId = ZoneId.systemDefault(),
            now: Long = System.currentTimeMillis()): MonthlyReport {
            fun day(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
            // Lo que tiene fecha futura todavía no pasa.
            fun here(millis: Long) = millis <= now && YearMonth.from(day(millis)) == month
            val names = cards.associate { it.id to "${it.cardNickname} ${it.lastFourDigits}" }
            val byId = transactions.associateBy { it.id }
            val bought = transactions.filter { here(it.date) }
            val received = payments.filter { here(it.date) }
            val purchases = bought.map {
                it.date to Row(day(it.date).toString(), "Compra", it.description, it.category, names[it.cardId].orEmpty(), it.amount, it.installmentMonths,
                    it.originalCurrency?.let { code -> it.originalAmount?.let { amount -> ForeignCurrency.format(amount, code) } }.orEmpty(),
                    it.tagList.joinToString(" ") { tag -> "#$tag" }, it.notes, Split.describe(it.split))
            }
            val credits = received.map {
                val purchase = it.transactionId?.let(byId::get)
                it.date to Row(day(it.date).toString(), it.kind.label, purchase?.description ?: if (it.isPayment) "Pago a la tarjeta" else it.kind.label,
                    if (it.isPayment) "" else purchase?.category ?: it.category.orEmpty(), names[it.cardId].orEmpty(), -it.amount, notes = it.notes, person = it.person.orEmpty())
            }
            return MonthlyReport(
                month, (purchases + credits).sortedBy { it.first }.map { it.second },
                MoneyMath.sumMajor(bought.map { it.amount }), MoneyMath.sumMajor(received.filterNot { it.isPayment }.map { it.amount }),
                MoneyMath.sumMajor(received.filter { it.isPayment }.map { it.amount }),
                bought.groupBy { it.category }.map { (name, items) -> name to MoneyMath.sumMajor(items.map { it.amount }) }.sortedByDescending { it.second },
            )
        }

        /** Un texto que empieza como fórmula se abriría como fórmula: el apóstrofo lo deja en texto. */
        internal fun text(value: String): String {
            val safe = if (value.firstOrNull()?.let { it in "\t\r" } == true || value.trimStart().firstOrNull()?.let { it in "=+-@" } == true) "'$value" else value
            return if (safe.any { it in ",\"\n\r" }) "\"${safe.replace("\"", "\"\"")}\"" else safe
        }
    }
}
