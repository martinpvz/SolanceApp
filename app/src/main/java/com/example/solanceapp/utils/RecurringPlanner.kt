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
    fun next(date: LocalDate, frequency: RecurringFrequency, anchorDay: Int): LocalDate {
        fun months(count: Long) = YearMonth.from(date).plusMonths(count).let { it.atDay(anchorDay.coerceAtMost(it.lengthOfMonth())) }
        return when (frequency) {
            RecurringFrequency.WEEKLY -> date.plusWeeks(1)
            RecurringFrequency.MONTHLY -> months(1)
            RecurringFrequency.BIMONTHLY -> months(2)
            RecurringFrequency.YEARLY -> months(12)
        }
    }

    /** Cargos que faltan entre dos días, ambos incluidos. */
    fun occurrences(expense: RecurringExpense, from: LocalDate, to: LocalDate): List<LocalDate> {
        if (!expense.active) return emptyList()
        return generateSequence(LocalDate.ofEpochDay(expense.nextDate)) { next(it, expense.frequency, expense.anchorDay) }
            .takeWhile { it <= to }.filter { it >= from }.toList()
    }

    private const val AMOUNT_TOLERANCE = 0.12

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
    ): List<RecurringExpense> = transactions
        .filterNot { it.isInstallment }
        .groupBy { it.cardId to suggestionKey(it.description) }
        .flatMap { (group, purchases) -> plans(purchases).map { group to it } }
        .mapNotNull { (group, purchases) ->
            val (cardId, key) = group
            if (key in dismissed || key.isBlank()) return@mapNotNull null
            if (existing.any { it.cardId == cardId && MerchantCatalog.similar(it.description, key) }) return@mapNotNull null
            val recent = purchases.map { Instant.ofEpochMilli(it.date).atZone(zone).toLocalDate() to it }
                .filter { it.first <= today }.sortedByDescending { it.first }
            val (lastDay, last) = recent.firstOrNull() ?: return@mapNotNull null
            if (ChronoUnit.DAYS.between(lastDay, today) > 40) return@mapNotNull null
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
        if (MerchantCatalog.find(purchases.first().description)?.category != "Suscripciones") return listOf(purchases)
        val groups = mutableListOf<MutableList<Transaction>>()
        purchases.sortedByDescending { it.date }.forEach { purchase ->
            groups.firstOrNull { abs(it.first().amount - purchase.amount) <= it.first().amount * AMOUNT_TOLERANCE }?.add(purchase)
                ?: groups.add(mutableListOf(purchase))
        }
        return groups
    }

    /** Identifica una sugerencia para no volver a mostrarla si se descarta. */
    fun suggestionKey(description: String): String = MerchantCatalog.find(description)?.name ?: MerchantCatalog.key(description)
}
