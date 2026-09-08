package com.example.solanceapp.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.After
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class BillingPeriodUtilsTest {

    private lateinit var previousTimeZone: TimeZone
    private val mexicoCity = TimeZone.getTimeZone("America/Mexico_City")

    @Before
    fun setup() {
        previousTimeZone = TimeZone.getDefault()
        TimeZone.setDefault(mexicoCity)
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(previousTimeZone)
    }

    private fun ts(year: Int, month1: Int, day: Int, hour: Int = 12): Long {
        // month1: 1-12
        val cal = Calendar.getInstance(mexicoCity).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month1 - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    @Test
    fun currentPeriod_paymentLessThanCutoff_isAligned() {
        // Corte 28, Pago 5, hoy 2024-10-01
        val now = ts(2024, 10, 1)
        val period = BillingPeriodUtils.getCurrentBillingPeriodAt(cutoffDay = 28, paymentDueDay = 5, nowMillis = now)

        val endCal = Calendar.getInstance(TimeZone.getTimeZone("America/Mexico_City")).apply { timeInMillis = period.endDate }
        val payCal = Calendar.getInstance(TimeZone.getTimeZone("America/Mexico_City")).apply { timeInMillis = period.paymentDueDate }

        assertEquals(28, endCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(Calendar.SEPTEMBER, endCal.get(Calendar.MONTH))
        assertEquals(2024, endCal.get(Calendar.YEAR))
        assertEquals(5, payCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(Calendar.OCTOBER, payCal.get(Calendar.MONTH))
    }

    @Test
    fun currentPeriod_afterDue_advancesToNextCutoff() {
        val period = BillingPeriodUtils.getCurrentBillingPeriodAt(
            cutoffDay = 28,
            paymentDueDay = 5,
            nowMillis = ts(2024, 10, 6),
        )
        val end = Calendar.getInstance(mexicoCity).apply { timeInMillis = period.endDate }
        val due = Calendar.getInstance(mexicoCity).apply { timeInMillis = period.paymentDueDate }

        assertEquals(Calendar.OCTOBER, end.get(Calendar.MONTH))
        assertEquals(28, end.get(Calendar.DAY_OF_MONTH))
        assertEquals(Calendar.NOVEMBER, due.get(Calendar.MONTH))
        assertEquals(5, due.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun cutoff31_clampsWithoutChangingConfiguredRule() {
        val february = BillingPeriodUtils.getPeriodForTransaction(
            transactionDate = ts(2024, 2, 20),
            cutoffDay = 31,
            paymentDueDay = 10,
        )
        val cutoff = Calendar.getInstance(mexicoCity).apply { timeInMillis = february.endDate }

        assertEquals(Calendar.FEBRUARY, cutoff.get(Calendar.MONTH))
        assertEquals(29, cutoff.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun currentPeriod_paymentGreaterThanCutoff_isAligned() {
        // Corte 2, Pago 15, hoy 2024-10-05
        val now = ts(2024, 10, 5)
        val period = BillingPeriodUtils.getCurrentBillingPeriodAt(cutoffDay = 2, paymentDueDay = 15, nowMillis = now)

        val startCal = Calendar.getInstance(TimeZone.getTimeZone("America/Mexico_City")).apply { timeInMillis = period.startDate }
        val endCal = Calendar.getInstance(TimeZone.getTimeZone("America/Mexico_City")).apply { timeInMillis = period.endDate }
        val payCal = Calendar.getInstance(TimeZone.getTimeZone("America/Mexico_City")).apply { timeInMillis = period.paymentDueDate }

        assertEquals(3, startCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(2, endCal.get(Calendar.DAY_OF_MONTH))
        assertEquals(15, payCal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun calendarDayComparisonIgnoresTimeButRespectsPreviousDay() {
        assertFalse(BillingPeriodUtils.isBeforeCalendarDay(
            ts(2024, 10, 15, 0),
            ts(2024, 10, 15, 23),
        ))
        assertTrue(BillingPeriodUtils.isBeforeCalendarDay(
            ts(2024, 10, 14, 23),
            ts(2024, 10, 15, 0),
        ))
    }
}
