package com.example.solanceapp.ui

import com.example.solanceapp.ui.components.pickedMillis
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class DateFieldTest {
    private val zone = ZoneId.of("America/Mexico_City")
    private val today = LocalDate.of(2026, 3, 10)
    private fun at(date: LocalDate, hour: Int) = date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    /** Elegir hoy por la mañana no puede dejar la compra en el futuro: no contaría hasta mediodía. */
    @Test fun todayIsNeverInTheFuture() {
        assertEquals(at(today, 8), pickedMillis(today, at(today, 8), zone))
        assertEquals(at(today, 12), pickedMillis(today, at(today, 18), zone))
    }

    @Test fun otherDaysStayAtNoon() {
        assertEquals(at(today.minusDays(3), 12), pickedMillis(today.minusDays(3), at(today, 8), zone))
        assertEquals(at(today.plusDays(2), 12), pickedMillis(today.plusDays(2), at(today, 8), zone))
    }
}
