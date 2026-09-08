package com.example.solanceapp.notification

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class NotificationHelperTest {
    private val zone = ZoneId.of("America/Mexico_City")

    @Test
    fun `reminder can fall in previous month`() {
        val now = ZonedDateTime.of(2026, 6, 20, 10, 0, 0, 0, zone)
        val result = NotificationHelper.calculateNotificationTimeAt(
            targetDay = 1,
            daysBefore = 3,
            nowMillis = now.toInstant().toEpochMilli(),
            zoneId = zone,
        )

        val actual = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(result), zone)
        assertEquals(2026, actual.year)
        assertEquals(6, actual.monthValue)
        assertEquals(28, actual.dayOfMonth)
        assertEquals(9, actual.hour)
    }

    @Test
    fun `day 31 is clamped for short month`() {
        val now = ZonedDateTime.of(2026, 1, 31, 10, 0, 0, 0, zone)
        val result = NotificationHelper.calculateNotificationTimeAt(
            targetDay = 31,
            daysBefore = 0,
            nowMillis = now.toInstant().toEpochMilli(),
            zoneId = zone,
        )

        val actual = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(result), zone)
        assertEquals(2026, actual.year)
        assertEquals(2, actual.monthValue)
        assertEquals(28, actual.dayOfMonth)
    }
}
