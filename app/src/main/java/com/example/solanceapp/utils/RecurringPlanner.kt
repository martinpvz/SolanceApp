package com.example.solanceapp.utils

import com.example.solanceapp.data.model.RecurringExpense
import com.example.solanceapp.data.model.RecurringFrequency
import com.example.solanceapp.data.model.Transaction
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** Fechas de los gastos recurrentes y búsqueda de patrones en las compras. */
object RecurringPlanner {
    fun next(date: LocalDate, frequency: RecurringFrequency, anchorDay: Int): LocalDate = step(date, frequency, anchorDay, 1)

    /** El cobro anterior a [date]. Quien cobra el 31 regresa al 31 aunque febrero lo haya adelantado. */
    fun previous(date: LocalDate, frequency: RecurringFrequency, anchorDay: Int): LocalDate = step(date, frequency, anchorDay, -1)

    private fun step(date: LocalDate, frequency: RecurringFrequency, anchorDay: Int, sign: Int): LocalDate {
        fun months(count: Long) = YearMonth.from(date).plusMonths(count).let { it.atDay(anchorDay.coerceAtMost(it.lengthOfMonth())) }
        return when (frequency) {
            RecurringFrequency.WEEKLY -> date.plusWeeks(1L * sign)
            RecurringFrequency.MONTHLY -> months(1L * sign)
            RecurringFrequency.BIMONTHLY -> months(2L * sign)
            RecurringFrequency.YEARLY -> months(12L * sign)
        }
    }

    /** Cargos que faltan entre dos días, ambos incluidos. */
    fun occurrences(expense: RecurringExpense, from: LocalDate, to: LocalDate): List<LocalDate> {
        if (!expense.active) return emptyList()
        return generateSequence(LocalDate.ofEpochDay(expense.nextDate)) { next(it, expense.frequency, expense.anchorDay) }
            .takeWhile { it <= to }.filter { it >= from }.toList()
    }

    private const val AMOUNT_TOLERANCE = 0.12
    private const val MAX_SILENCE_DAYS = 40L

    private fun near(expected: Double, amount: Double) = abs(expected - amount) <= expected * AMOUNT_TOLERANCE

    /** Servicios que pueden cobrar varias suscripciones con el mismo nombre. */
    private fun hasPlans(description: String) = MerchantCatalog.find(description)?.category == "Suscripciones"

    /**
     * Compras que se repiten cada mes y todavía no están dadas de alta. Pide un ritmo mensual
     * comprobado: dos cargos iguales, o tres parecidos si el importe varía (luz, teléfono).
     */
    fun suggest(
        transactions: List<Transaction>,
        existing: List<RecurringExpense>,
        dismissed: Set<String> = emptySet(),
        today: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<RecurringExpense> = candidates(transactions, dismissed, today, zone).toMutableList().apply {
        existing.forEach { known ->
            val same = filter { it.cardId == known.cardId && MerchantCatalog.similar(known.description, it.description) }
            if (same.none { hasPlans(it.description) }) removeAll(same.toSet())
            // Cada suscripción dada de alta tapa su propio plan. Si ya nadie cobra ese importe, es que cambió de precio.
            else (same.firstOrNull { near(known.amount, it.amount) } ?: same.minByOrNull { abs(it.amount - known.amount) }?.takeUnless {
                val since = today.minusDays(MAX_SILENCE_DAYS).atStartOfDay(zone).toInstant().toEpochMilli()
                transactions.any { it.cardId == known.cardId && it.date >= since && near(known.amount, it.amount) && MerchantCatalog.similar(it.description, known.description) }
            })?.let(::remove)
        }
    }

    private fun candidates(transactions: List<Transaction>, dismissed: Set<String>, today: LocalDate, zone: ZoneId) = transactions
        .filterNot { it.isInstallment }
        .groupBy { it.cardId to suggestionKey(it.description) }
        .flatMap { (group, purchases) -> plans(purchases).map { group to it } }
        .mapNotNull { (group, purchases) ->
            val (cardId, key) = group
            if (key in dismissed || key.isBlank()) return@mapNotNull null
            val recent = purchases.map { Instant.ofEpochMilli(it.date).atZone(zone).toLocalDate() to it }
                .filter { it.first <= today }.sortedByDescending { it.first }
            val (lastDay, last) = recent.firstOrNull() ?: return@mapNotNull null
            if (ChronoUnit.DAYS.between(lastDay, today) > MAX_SILENCE_DAYS) return@mapNotNull null
            // Descartar un plan no descarta los demás del mismo servicio.
            if (dismissed.any { it.startsWith("$key|") && near(it.substringAfterLast('|').toDoubleOrNull() ?: 0.0, last.amount) }) return@mapNotNull null
            // Cadena de cargos separados por un mes, del más nuevo hacia atrás.
            val chain = mutableListOf(recent.first())
            recent.drop(1).forEach { entry ->
                if (ChronoUnit.DAYS.between(entry.first, chain.last().first) in 26..35 &&
                    abs(entry.second.amount - last.amount) <= last.amount * AMOUNT_TOLERANCE) chain += entry
            }
            // Con varias compras de más entre medio es un comercio frecuente; una suelta en muchos meses no cambia nada.
            val inSpan = recent.count { it.first >= chain.last().first }
            val exact = chain.all { MoneyMath.toMinor(it.second.amount) == MoneyMath.toMinor(last.amount) }
            if (inSpan - chain.size > chain.size / 4 || chain.size < (if (exact) 2 else 3)) return@mapNotNull null
            val anchor = chain.maxOf { it.first.dayOfMonth }.takeIf { it >= 29 } ?: lastDay.dayOfMonth
            var upcoming = next(lastDay, RecurringFrequency.MONTHLY, anchor)
            while (upcoming < today) upcoming = next(upcoming, RecurringFrequency.MONTHLY, anchor)
            RecurringExpense(
                cardId = cardId, description = last.description, amount = last.amount,
                category = last.category.takeIf { it != "General" } ?: MerchantCatalog.suggestCategory(last.description) ?: "Suscripciones",
                nextDate = upcoming.toEpochDay(), anchorDay = anchor,
            )
        }
        .sortedByDescending { it.amount }

    /** Dos planes del mismo servicio (iCloud y Apple TV se cobran como "Apple") se distinguen por su importe. */
    private fun plans(purchases: List<Transaction>): List<List<Transaction>> {
        if (!hasPlans(purchases.first().description)) return listOf(purchases)
        val groups = mutableListOf<MutableList<Transaction>>()
        purchases.sortedByDescending { it.date }.forEach { purchase ->
            groups.firstOrNull { near(it.first().amount, purchase.amount) }?.add(purchase)
                ?: groups.add(mutableListOf(purchase))
        }
        return groups
    }

    /** Lo que se guarda al descartar: el comercio, y también el importe si puede tener varios planes. */
    fun dismissalKey(expense: RecurringExpense): String =
        suggestionKey(expense.description) + if (hasPlans(expense.description)) "|${expense.amount}" else ""

    /** Identifica al comercio de una sugerencia. */
    fun suggestionKey(description: String): String = MerchantCatalog.find(description)?.name ?: MerchantCatalog.key(description)
}
