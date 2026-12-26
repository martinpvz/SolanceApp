package com.example.solanceapp.data.model

import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Recordatorio de una compra. Se guarda como "2026-12-28T10:00|W|PEOPLE|2026-12-29T10:00": cuándo toca, si se repite
 * cada semana, cuándo deja de tener caso y para cuándo se pospuso. La hora es la del reloj: si cambia la zona, no se mueve.
 */
data class Reminder(
    val at: LocalDateTime,
    val weekly: Boolean = false,
    val until: Until = Until.REMOVED,
    /** «Mañana» en el aviso: se recuerda entonces, sin cambiar el día de la semana en que se repite. */
    val snoozed: LocalDateTime? = null,
) {
    enum class Until {
        /** Hasta que se quite. */
        REMOVED,
        /** Hasta que quede pagada. */
        PAID,
        /** Hasta que los demás pongan su parte. */
        PEOPLE,
    }

    val next: LocalDateTime get() = snoozed?.let { minOf(it, at) } ?: at

    fun nextMillis(zone: ZoneId = ZoneId.systemDefault()): Long = next.atZone(zone).toInstant().toEpochMilli()

    fun format(): String = listOf(at.minutes(), if (weekly) "W" else "", until.name, snoozed?.minutes() ?: "").joinToString("|")

    /** Lo que queda después de avisar; nulo si no se repite. */
    fun after(now: LocalDateTime): Reminder? = when {
        // Sonó el pospuesto: el de siempre sigue en su día.
        at.isAfter(now) -> copy(snoozed = snoozed?.takeIf { it.isAfter(now) })
        !weekly -> null
        else -> copy(at = at.plusWeeks(ChronoUnit.WEEKS.between(at, now) + 1), snoozed = null)
    }

    companion object {
        val DEFAULT_TIME: LocalTime = LocalTime.of(10, 0)

        private fun LocalDateTime.minutes() = truncatedTo(ChronoUnit.MINUTES).toString()
        private fun date(value: String?): LocalDateTime? = value?.takeIf { it.isNotEmpty() }?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }

        fun parse(stored: String): Reminder? {
            val fields = stored.split('|')
            return Reminder(
                at = date(fields[0]) ?: return null,
                weekly = fields.getOrNull(1) == "W",
                until = Until.entries.firstOrNull { it.name == fields.getOrNull(2) } ?: Until.REMOVED,
                snoozed = date(fields.getOrNull(3)),
            )
        }

        fun normalize(stored: String): String = parse(stored)?.format().orEmpty()

        /** Al restaurar un respaldo: lo que ya pasó no suena de golpe. */
        fun upcoming(stored: String, now: LocalDateTime): String =
            parse(stored)?.let { if (it.next.isAfter(now)) it else it.after(now) }?.format().orEmpty()

        /** «Mañana» desde un aviso. [current] es lo que la compra tiene ahora y [fired] lo que sonó. */
        fun snooze(current: Reminder?, fired: Reminder, now: LocalDateTime): Reminder {
            val tomorrow = now.toLocalDate().plusDays(1).atTime(fired.at.toLocalTime())
            return current?.copy(snoozed = tomorrow) ?: fired.copy(at = tomorrow, weekly = false, snoozed = null)
        }
    }
}
