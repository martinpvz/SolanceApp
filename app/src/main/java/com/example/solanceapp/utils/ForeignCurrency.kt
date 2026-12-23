package com.example.solanceapp.utils

import com.example.solanceapp.data.model.Transaction
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/** Compras hechas en otra moneda: se guardan en pesos y el importe original queda como dato. */
object ForeignCurrency {
    /** Las que más aparecen en tarjetas mexicanas; cualquier otra llega desde el aviso del banco. */
    val common = listOf("USD", "EUR", "CAD", "GBP", "COP", "JPY", "BRL")

    fun isValid(code: String): Boolean = code != "MXN" && runCatching { Currency.getInstance(code) }.isSuccess

    fun format(amount: Double, code: String): String {
        val symbol = when (code) { "USD" -> "US$"; "EUR" -> "€"; "GBP" -> "£"; "CAD" -> "CA$"; "BRL" -> "R$"; else -> "$code " }
        val digits = runCatching { Currency.getInstance(code).defaultFractionDigits }.getOrDefault(2).coerceAtLeast(0)
        return symbol + NumberFormat.getNumberInstance(Locale.US).apply { minimumFractionDigits = digits; maximumFractionDigits = 2 }.format(amount)
    }

    /** Pesos por unidad en la última compra con esa moneda; nulo si no hay ninguna. La app no consulta cotizaciones. */
    fun lastRate(transactions: List<Transaction>, code: String): Double? = transactions
        .filter { it.originalCurrency == code && (it.originalAmount ?: 0.0) > 0 }.maxByOrNull { it.date }
        ?.let { it.amount / it.originalAmount!! }
}
