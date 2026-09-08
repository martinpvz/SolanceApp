package com.example.solanceapp.utils

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

/**
 * Utilidades centralizadas para formateo de moneda y fechas.
 * 
 * Este objeto proporciona funciones consistentes de formateo en toda la aplicación,
 * evitando duplicación de código y uso de APIs deprecated.
 */
object FormatUtils {
    
    /** Locale mexicano para formateo */
    private val mexicanLocale = Locale.forLanguageTag("es-MX")
    
    /** Formateador de moneda en pesos mexicanos */
    private val currencyFormatter = NumberFormat.getCurrencyInstance(mexicanLocale)
    
    /** Formateador de fecha larga (ej: "15 de diciembre, 2024") */
    private val longDateFormatter = SimpleDateFormat(
        "d 'de' MMMM, yyyy",
        mexicanLocale
    )
    
    /** Formateador de fecha corta (ej: "15/12/2024") */
    private val shortDateFormatter = SimpleDateFormat(
        "dd/MM/yyyy",
        mexicanLocale
    )
    
    /** Formateador de mes y año (ej: "dic 2024") */
    private val monthYearFormatter = SimpleDateFormat(
        "MMM yyyy",
        mexicanLocale
    )
    
    /**
     * Formatea un monto como moneda mexicana.
     * 
     * @param amount El monto a formatear
     * @return String formateado como moneda (ej: "$1,234.56")
     */
    fun formatCurrency(amount: Double): String = currencyFormatter.format(amount)
    
    /**
     * Formatea un timestamp como fecha larga legible.
     * 
     * @param timestamp Timestamp en milisegundos
     * @return String formateado (ej: "15 de diciembre, 2024")
     */
    fun formatLongDate(timestamp: Long): String = longDateFormatter.format(Date(timestamp))
    
    /**
     * Formatea un timestamp como fecha corta.
     * 
     * @param timestamp Timestamp en milisegundos
     * @return String formateado (ej: "15/12/2024")
     */
    fun formatShortDate(timestamp: Long): String = shortDateFormatter.format(Date(timestamp))
    
    /**
     * Formatea un timestamp como mes y año.
     * 
     * @param timestamp Timestamp en milisegundos
     * @return String formateado (ej: "dic 2024")
     */
    fun formatMonthYear(timestamp: Long): String = monthYearFormatter.format(Date(timestamp))
}
