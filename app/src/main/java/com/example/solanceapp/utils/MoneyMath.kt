package com.example.solanceapp.utils

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/**
 * Operaciones monetarias centralizadas.
 *
 * La base de datos histórica usa REAL por compatibilidad, pero todo valor que entra
 * al dominio se normaliza inmediatamente a centavos. Los cálculos se realizan en
 * Long para que sumas, comparaciones y repartos sean deterministas.
 */
object MoneyMath {
    const val CENTS_PER_UNIT = 100L

    fun requireValidMajor(value: Double, fieldName: String = "monto"): Double {
        require(value.isFinite()) { "$fieldName debe ser un número finito" }
        return fromMinor(toMinor(value))
    }

    fun isValidPositiveMajor(value: Double): Boolean = value.isFinite() && value > 0.0

    fun toMinor(value: Double): Long {
        require(value.isFinite()) { "El monto debe ser un número finito" }
        return BigDecimal.valueOf(value)
            .setScale(2, RoundingMode.HALF_UP)
            .movePointRight(2)
            .longValueExact()
    }

    fun fromMinor(value: Long): Double = BigDecimal.valueOf(value, 2).toDouble()

    fun normalize(value: Double): Double = fromMinor(toMinor(value))

    fun formatInput(value: Double): String = String.format(Locale.US, "%.2f", normalize(value))

    private val input = Regex("\\d{0,9}(?:\\.\\d{0,2})?")

    /** Lo que se puede teclear en un importe: hasta nueve cifras y dos decimales. */
    fun isValidInput(text: String): Boolean = input.matches(text)

    /** Texto para un campo editable: "2500" o "2500.50", nunca "2500.0". */
    fun formatEditable(value: Double): String = formatInput(value).removeSuffix(".00")

    fun sumMinor(values: Iterable<Double>): Long = values.sumOf(::toMinor)

    fun sumMajor(values: Iterable<Double>): Double = fromMinor(sumMinor(values))

    /**
     * Reparte un total en mensualidades exactas. El residuo se aplica a la última,
     * de modo que las cuotas siempre sumen exactamente el monto original.
     */
    fun splitInstallments(totalMajor: Double, months: Int): List<Double> {
        require(months > 0) { "El número de meses debe ser mayor a cero" }
        val totalMinor = toMinor(requireValidMajor(totalMajor))
        require(totalMinor > 0L) { "El monto MSI debe ser mayor a cero" }

        val base = totalMinor / months
        val remainder = totalMinor - (base * months)
        return List(months) { index ->
            val cents = if (index == months - 1) base + remainder else base
            fromMinor(cents)
        }
    }

    fun installmentAmount(totalMajor: Double, months: Int, monthNumber: Int): Double {
        if (monthNumber !in 1..months || months <= 0 || !isValidPositiveMajor(totalMajor)) return 0.0
        val totalMinor = toMinor(totalMajor)
        if (totalMinor <= 0L) return 0.0
        val base = totalMinor / months
        return fromMinor(if (monthNumber == months) totalMinor - base * (months - 1) else base)
    }
}
