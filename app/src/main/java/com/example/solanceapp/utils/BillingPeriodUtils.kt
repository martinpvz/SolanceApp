package com.example.solanceapp.utils

import java.util.*

data class BillingPeriod(
    val startDate: Long,
    val endDate: Long,
    val paymentDueDate: Long,
    val periodName: String
) : java.io.Serializable

object BillingPeriodUtils {
    
    /**
     * Calcula el próximo día de corte basado en el día actual y el día de corte de la tarjeta.
     * El "próximo corte" es el corte más cercano en el futuro.
     * 
     * Ejemplo: Corte día 2
     * - Si hoy es Oct 1: Próximo corte es Oct 2
     * - Si hoy es Oct 3: Próximo corte es Nov 2
     */
    fun getNextCutoffDate(cutoffDay: Int): Date {
        return getNextCutoffDateAt(cutoffDay, System.currentTimeMillis())
    }

    fun getNextCutoffDateAt(cutoffDay: Int, nowMillis: Long): Date {
        requireValidDays(cutoffDay, 1)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        var cutoff = clampedCutoffEndOfMonth(cal, cutoffDay)
        if (nowMillis > cutoff) {
            cal.add(Calendar.MONTH, 1)
            cutoff = clampedCutoffEndOfMonth(cal, cutoffDay)
        }
        return Date(cutoff)
    }
    
    /**
     * Calcula el próximo día de pago basado en el día de corte y el día de pago.
     * El "próximo pago" es el pago más cercano en el futuro.
     * 
     * Ejemplo: Corte día 2, Pago día 15
     * - Si hoy es Oct 5: Próximo pago es Oct 15
     * - Si hoy es Oct 16: Próximo pago es Nov 15
     */
    fun getNextPaymentDate(cutoffDay: Int, paymentDueDay: Int): Date {
        return getNextPaymentDateAt(cutoffDay, paymentDueDay, System.currentTimeMillis())
    }

    fun getNextPaymentDateAt(cutoffDay: Int, paymentDueDay: Int, nowMillis: Long): Date {
        return Date(getCurrentBillingPeriodAt(cutoffDay, paymentDueDay, nowMillis).paymentDueDate)
    }
    
    /**
     * Obtiene el período de facturación actual.
     * El "período actual" es el que tiene el próximo pago pendiente.
     *
     * Convenciones:
     * - Período: `(corteAnterior, corteActual]` → empieza el día SIGUIENTE al corte anterior.
     * - paymentDueDay > cutoffDay: el pago cae en el mismo mes calendario que el cutoff.
     * - paymentDueDay <= cutoffDay: el pago cae en el mes SIGUIENTE al cutoff (convención bancaria).
     */
    fun getCurrentBillingPeriod(cutoffDay: Int, paymentDueDay: Int): BillingPeriod {
        return getCurrentBillingPeriodAt(cutoffDay, paymentDueDay, System.currentTimeMillis())
    }

    fun getCurrentBillingPeriodAt(cutoffDay: Int, paymentDueDay: Int, nowMillis: Long): BillingPeriod {
        requireValidDays(cutoffDay, paymentDueDay)
        val anchor = Calendar.getInstance().apply { timeInMillis = nowMillis }

        // Evaluar también el corte del mes anterior es indispensable cuando el
        // pago cae el mes siguiente al corte (p. ej. corte 28, pago 5).
        val candidates = (-2..2).map { offset ->
            val month = (anchor.clone() as Calendar).apply { add(Calendar.MONTH, offset) }
            buildPeriod(clampedCutoffEndOfMonth(month, cutoffDay), cutoffDay, paymentDueDay)
        }.distinctBy { it.endDate }

        return candidates
            .filter { it.paymentDueDate >= nowMillis }
            .minByOrNull { it.paymentDueDate }
            ?: candidates.maxBy { it.paymentDueDate }
    }

    /** Período de compras abierto que contiene la fecha indicada. */
    fun getOpenBillingPeriodAt(cutoffDay: Int, paymentDueDay: Int, nowMillis: Long): BillingPeriod {
        requireValidDays(cutoffDay, paymentDueDay)
        return getPeriodForTransaction(nowMillis, cutoffDay, paymentDueDay)
    }

    private fun requireValidDays(cutoffDay: Int, paymentDueDay: Int) {
        require(cutoffDay in 1..31) { "El día de corte debe estar entre 1 y 31" }
        require(paymentDueDay in 1..31) { "El día de pago debe estar entre 1 y 31" }
    }

    /** Corte del mes del calendar dado, ajustado a meses cortos, en HH:MM:SS.SSS = 23:59:59.999. */
    private fun clampedCutoffEndOfMonth(yearMonthCal: Calendar, cutoffDay: Int): Long {
        val c = yearMonthCal.clone() as Calendar
        val maxDay = c.getActualMaximum(Calendar.DAY_OF_MONTH)
        c.set(Calendar.DAY_OF_MONTH, minOf(cutoffDay, maxDay))
        c.set(Calendar.HOUR_OF_DAY, 23)
        c.set(Calendar.MINUTE, 59)
        c.set(Calendar.SECOND, 59)
        c.set(Calendar.MILLISECOND, 999)
        return c.timeInMillis
    }

    /**
     * Construye un BillingPeriod a partir del timestamp del cutoff (endDate del período).
     * Calcula startDate (día siguiente al corte anterior, 00:00:00.000) y paymentDueDate
     * respetando la convención `paymentDueDay <= cutoffDay → mes siguiente`.
     */
    private fun buildPeriod(cutoffEndDate: Long, cutoffDay: Int, paymentDueDay: Int): BillingPeriod {
        // startDate: corte anterior + 1 día (00:00:00.000)
        val startCal = Calendar.getInstance().apply {
            timeInMillis = cutoffEndDate
            add(Calendar.MONTH, -1)
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, minOf(cutoffDay, maxDay))
            // sumar 1 día para empezar al día siguiente del corte
            add(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // paymentDueDate: mismo mes si paymentDueDay > cutoffDay; mes siguiente en otro caso
        val payCal = Calendar.getInstance().apply {
            timeInMillis = cutoffEndDate
            if (paymentDueDay <= cutoffDay) {
                add(Calendar.MONTH, 1)
            }
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, minOf(paymentDueDay, maxDay))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }

        return BillingPeriod(
            startDate = startCal.timeInMillis,
            endDate = cutoffEndDate,
            paymentDueDate = payCal.timeInMillis,
            periodName = FormatUtils.formatMonthYear(cutoffEndDate),
        )
    }

    /** Comprueba si una fecha cae dentro del rango de compras de un período (entre cortes). */
    fun isWithinBillingWindow(date: Long, period: BillingPeriod): Boolean {
        return date in period.startDate..period.endDate
    }

    /**
     * Obtiene el período al que pertenece una transacción.
     * Una transacción pertenece al período cuyo corte viene después de la fecha de la transacción.
     * 
     * Ejemplo: Corte día 2
     * - Transacción del 1 de Oct: Pertenece al período con corte Oct 2
     * - Transacción del 3 de Oct: Pertenece al período con corte Nov 2
     */
    fun getPeriodForTransaction(transactionDate: Long, cutoffDay: Int, paymentDueDay: Int): BillingPeriod {
        val cal = Calendar.getInstance().apply { timeInMillis = transactionDate }
        var endCutoff = clampedCutoffEndOfMonth(cal, cutoffDay)
        // Si la transacción cae después del corte de su mes, pertenece al período cuyo corte es el del mes siguiente.
        if (transactionDate > endCutoff) {
            cal.add(Calendar.MONTH, 1)
            endCutoff = clampedCutoffEndOfMonth(cal, cutoffDay)
        }
        return buildPeriod(endCutoff, cutoffDay, paymentDueDay)
    }
    
    /**
     * Obtiene una lista de períodos disponibles (últimos 12 meses + próximo)
     */
    fun getAvailablePeriods(cutoffDay: Int, paymentDueDay: Int): List<BillingPeriod> {
        val currentPeriod = getCurrentBillingPeriod(cutoffDay, paymentDueDay)
        val anchor = Calendar.getInstance().apply { timeInMillis = currentPeriod.endDate }
        return (1 downTo -11).map { offset ->
            val month = (anchor.clone() as Calendar).apply { add(Calendar.MONTH, offset) }
            buildPeriod(clampedCutoffEndOfMonth(month, cutoffDay), cutoffDay, paymentDueDay)
        }
    }
    
    /**
     * Formatea una fecha para mostrar
     */
    fun formatDate(date: Long): String {
        return FormatUtils.formatLongDate(date)
    }
    
    /**
     * Formatea una fecha corta
     */
    fun formatShortDate(date: Long): String {
        return FormatUtils.formatShortDate(date)
    }
    
    /**
     * Calcula días hasta una fecha
     */
    fun daysUntil(targetDate: Long): Int {
        val zone = java.time.ZoneId.systemDefault()
        val today = java.time.LocalDate.now(zone)
        val target = java.time.Instant.ofEpochMilli(targetDate).atZone(zone).toLocalDate()
        return java.time.temporal.ChronoUnit.DAYS.between(today, target).toInt()
    }

    fun isBeforeCalendarDay(date: Long, other: Long): Boolean {
        val zone = java.time.ZoneId.systemDefault()
        val first = java.time.Instant.ofEpochMilli(date).atZone(zone).toLocalDate()
        val second = java.time.Instant.ofEpochMilli(other).atZone(zone).toLocalDate()
        return first.isBefore(second)
    }
}
