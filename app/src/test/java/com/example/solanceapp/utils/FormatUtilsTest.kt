package com.example.solanceapp.utils

import org.junit.Test
import org.junit.Assert.*
import java.util.Calendar
import java.util.Locale

/**
 * Tests unitarios para FormatUtils.
 * 
 * Verifica que el formateo de moneda y fechas funcione correctamente
 * en diferentes escenarios y con diferentes valores.
 */
class FormatUtilsTest {

    @Test
    fun `formatCurrency formatea montos correctamente`() {
        // Arrange & Act & Assert
        assertEquals("$1,234.56", FormatUtils.formatCurrency(1234.56))
        assertEquals("$0.00", FormatUtils.formatCurrency(0.0))
        assertEquals("$1.00", FormatUtils.formatCurrency(1.0))
        assertEquals("$999,999.99", FormatUtils.formatCurrency(999999.99))
    }

    @Test
    fun `formatCurrency maneja números negativos`() {
        // Arrange & Act
        val result = FormatUtils.formatCurrency(-100.50)
        
        // Assert
        assertTrue(result.contains("100"))
        assertTrue(result.contains("50"))
    }

    @Test
    fun `formatCurrency maneja decimales correctamente`() {
        // Arrange & Act & Assert
        val result1 = FormatUtils.formatCurrency(123.456)
        val result2 = FormatUtils.formatCurrency(123.4)
        val result3 = FormatUtils.formatCurrency(123.0)
        
        // Verificar que tenga dos decimales
        assertTrue(result1.contains(".45") || result1.contains(".46")) // Redondeo
        assertTrue(result2.contains(".40"))
        assertTrue(result3.contains(".00"))
    }

    @Test
    fun `formatLongDate formatea fechas legibles`() {
        // Arrange - Crear fecha específica: 15 de diciembre 2024
        val calendar = Calendar.getInstance()
        calendar.set(2024, Calendar.DECEMBER, 15, 0, 0, 0)
        val timestamp = calendar.timeInMillis
        
        // Act
        val result = FormatUtils.formatLongDate(timestamp)
        
        // Assert
        assertTrue(result.contains("15"))
        assertTrue(result.contains("diciembre") || result.contains("dic"))
        assertTrue(result.contains("2024"))
    }

    @Test
    fun `formatShortDate formatea fechas cortas correctamente`() {
        // Arrange - Crear fecha específica: 25 de enero 2024
        val calendar = Calendar.getInstance()
        calendar.set(2024, Calendar.JANUARY, 25, 0, 0, 0)
        val timestamp = calendar.timeInMillis
        
        // Act
        val result = FormatUtils.formatShortDate(timestamp)
        
        // Assert
        assertTrue(result.contains("25"))
        assertTrue(result.contains("01"))
        assertTrue(result.contains("2024"))
    }

    @Test
    fun `formatMonthYear formatea mes y año correctamente`() {
        // Arrange - Crear fecha: marzo 2024
        val calendar = Calendar.getInstance()
        calendar.set(2024, Calendar.MARCH, 1, 0, 0, 0)
        val timestamp = calendar.timeInMillis
        
        // Act
        val result = FormatUtils.formatMonthYear(timestamp)
        
        // Assert
        assertTrue(result.contains("2024"))
        assertTrue(result.contains("mar") || result.contains("MAR"))
    }

    @Test
    fun `formatCurrency maneja montos grandes`() {
        // Arrange & Act
        val result = FormatUtils.formatCurrency(1_000_000.0)
        
        // Assert
        assertTrue(result.contains("1,000,000") || result.contains("1.000.000"))
    }

    @Test
    fun `formatos de fecha manejan timestamp actual`() {
        // Arrange
        val now = System.currentTimeMillis()
        
        // Act - Verificar que no lance excepciones
        val longDate = FormatUtils.formatLongDate(now)
        val shortDate = FormatUtils.formatShortDate(now)
        val monthYear = FormatUtils.formatMonthYear(now)
        
        // Assert
        assertNotNull(longDate)
        assertNotNull(shortDate)
        assertNotNull(monthYear)
        assertTrue(longDate.isNotEmpty())
        assertTrue(shortDate.isNotEmpty())
        assertTrue(monthYear.isNotEmpty())
    }

    @Test
    fun `formatCurrency maneja centavos correctamente`() {
        // Arrange & Act & Assert
        val result1 = FormatUtils.formatCurrency(0.99)
        val result2 = FormatUtils.formatCurrency(0.01)
        val result3 = FormatUtils.formatCurrency(0.50)
        
        assertTrue(result1.contains("0.99"))
        assertTrue(result2.contains("0.01"))
        assertTrue(result3.contains("0.50"))
    }
}
