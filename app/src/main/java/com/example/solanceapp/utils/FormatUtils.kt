package com.example.solanceapp.utils

import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Formato único de moneda y fechas.
 *
 * Los formateadores de fecha son inmutables y resuelven la zona horaria en cada llamada:
 * si el teléfono cambia de zona con la app abierta, las fechas siguen siendo correctas.
 */
object FormatUtils {
    val mexicanLocale: Locale = Locale.forLanguageTag("es-MX")

    /** NumberFormat no es seguro entre hilos y los cálculos corren fuera del principal. */
    private val currencyFormatter = object : ThreadLocal<NumberFormat>() {
        override fun initialValue(): NumberFormat = NumberFormat.getCurrencyInstance(mexicanLocale)
    }

    private val longDate = pattern("d 'de' MMMM, yyyy")
    private val shortDate = pattern("dd/MM/yyyy")
    private val monthYear = pattern("MMM yyyy")
    private val dayMonth = pattern("d MMM")
    private val dayMonthYear = pattern("d MMM yyyy")
    private val weekdayDate = pattern("EEEE d 'de' MMMM")
    private val time = pattern("HH:mm")

    private fun pattern(value: String) = DateTimeFormatter.ofPattern(value, mexicanLocale)

    private fun DateTimeFormatter.at(timestamp: Long): String =
        format(Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()))

    /** "$1,234.56" */
    fun formatCurrency(amount: Double): String = currencyFormatter.get()!!.format(amount)

    /** "$1,234": para espacios reducidos; el detalle siempre muestra centavos. */
    fun formatCurrencyCompact(amount: Double): String {
        val abs = kotlin.math.abs(amount)
        val sign = if (amount < 0) "-" else ""
        return sign + when {
            abs >= 1_000_000 -> String.format(Locale.US, "$%.1fM", abs / 1_000_000)
            abs >= 10_000 -> String.format(Locale.US, "$%.1fk", abs / 1_000)
            else -> String.format(Locale.US, "$%,.0f", abs)
        }
    }

    /** "15 de diciembre, 2024" */
    fun formatLongDate(timestamp: Long): String = longDate.at(timestamp)

    /** "15/12/2024" */
    fun formatShortDate(timestamp: Long): String = shortDate.at(timestamp)

    /** "dic 2024" */
    fun formatMonthYear(timestamp: Long): String = monthYear.at(timestamp)

    /** "15 dic" */
    fun formatDayMonth(timestamp: Long): String = dayMonth.at(timestamp)

    /** "15 dic 2024" */
    fun formatDayMonthYear(timestamp: Long): String = dayMonthYear.at(timestamp)

    /** "domingo 15 de diciembre" */
    fun formatWeekdayDate(timestamp: Long): String = weekdayDate.at(timestamp)

    /** "14:30" */
    fun formatTime(timestamp: Long): String = time.at(timestamp)

    /** Días de calendario entre hoy y la fecha: mañana siempre es 1, sin importar la hora. */
    fun daysUntil(timestamp: Long, today: LocalDate = LocalDate.now()): Int = ChronoUnit.DAYS.between(
        today, Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate(),
    ).toInt()

    /** "hoy", "mañana", "en 5 días", "hace 2 días" */
    fun relativeDays(days: Int): String = when {
        days == 0 -> "hoy"
        days == 1 -> "mañana"
        days > 1 -> "en $days días"
        days == -1 -> "ayer"
        else -> "hace ${-days} días"
    }
}
