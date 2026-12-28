package com.example.solanceapp.utils

import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Reward
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.model.WaiverPeriod
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Cuánto falta gastar para que la tarjeta no cobre su comisión. */
data class WaiverProgress(val spent: Double, val goal: Double, val fee: Double, val deadline: LocalDate, val period: WaiverPeriod) {
    val missing: Double get() = MoneyMath.normalize(goal - spent).coerceAtLeast(0.0)
    fun daysLeft(today: LocalDate): Int = ChronoUnit.DAYS.between(today, deadline).toInt()
}

object FeeWaiver {
    /** Días antes del límite en que vale la pena avisar. */
    const val WARNING_DAYS = 10

    /** Próximo mes de aniversario; nulo si la comisión no es anual. */
    fun nextFee(card: CreditCard, today: LocalDate = LocalDate.now()): LocalDate? {
        val month = card.annualFeeMonth?.takeIf { card.annualFee > 0 } ?: return null
        val candidate = LocalDate.of(today.year, month, 1)
        return if (candidate > today) candidate else candidate.plusYears(1)
    }

    fun progress(
        card: CreditCard, transactions: List<Transaction>, payments: List<Payment>,
        today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault(),
    ): WaiverProgress? {
        val rule = card.waiverPeriod?.takeIf { card.waiverSpend > 0 && card.annualFee > 0 } ?: return null
        fun day(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        val (start, end) = when (rule) {
            WaiverPeriod.MONTHLY -> BillingPeriodUtils.getOpenBillingPeriodAt(card.cutoffDay, card.paymentDueDay,
                today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()).let { day(it.startDate) to day(it.endDate) }
            // El año corre de aniversario a aniversario; sin mes elegido, es el año natural.
            WaiverPeriod.YEARLY -> (nextFee(card, today) ?: LocalDate.of(today.year + 1, 1, 1)).let { it.minusYears(1) to it.minusDays(1) }
        }
        val spent = NetSpending.entries(transactions.filter { it.cardId == card.id }, payments.filter { it.cardId == card.id },
            now = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1)
            .filter { it.transaction != null && day(it.date) in start..end }.map { it.amount }
        return WaiverProgress(MoneyMath.sumMajor(spent), card.waiverSpend, card.annualFee, end, rule)
    }

    fun shouldWarn(progress: WaiverProgress, today: LocalDate = LocalDate.now()): Boolean =
        progress.missing > 0 && progress.daysLeft(today) in 0..WARNING_DAYS
}

/** Qué se gana al pagar hoy con una tarjeta. */
data class CardAdvice(val card: CreditCard, val days: Int, val dueDate: Long, val reward: Reward?, val waiver: WaiverProgress?, val fits: Boolean) {
    fun reason(category: String?): String = listOfNotNull(
        if (days == 1) "1 día para pagar" else "$days días para pagar",
        reward?.describe(category),
        waiver?.takeIf { it.missing > 0 }?.let { "te ayuda a no pagar comisión" },
    ).joinToString(" · ")
}

/** Lo que se necesita saber de las tarjetas para recomendar una. */
class AdvisorData(val cards: List<CreditCard>, val available: Map<Long, Double>, val waivers: Map<Long, WaiverProgress>, val dollar: Double? = null) {
    fun rank(amount: Double? = null, category: String? = null, installments: Boolean = false): List<CardAdvice> =
        CardAdvisor.rank(cards, available, waivers, amount, category, dollar = dollar, installments = installments)

    fun with(dollar: Double?) = AdvisorData(cards, available, waivers, dollar)

    companion object {
        fun of(cards: List<CreditCard>, transactions: List<Transaction>, payments: List<Payment>, dollar: Double? = null): AdvisorData {
            val purchases = transactions.groupBy { it.cardId }
            val paid = payments.groupBy { it.cardId }
            fun <T> perCard(value: (CreditCard, List<Transaction>, List<Payment>) -> T) =
                cards.associate { it.id to value(it, purchases[it.id].orEmpty(), paid[it.id].orEmpty()) }
            return AdvisorData(
                cards, perCard { card, bought, payed -> FinanceCalculator.calculate(card, bought, payed).availableCredit },
                perCard { card, bought, payed -> FeeWaiver.progress(card, bought, payed) }.mapNotNull { (id, progress) -> progress?.let { id to it } }.toMap(), dollar,
            )
        }
    }
}

/** Ordena las tarjetas de la que más conviene a la que menos para una compra de hoy. */
object CardAdvisor {
    /** Tener el dinero un día más vale cerca de 0.03 % (11 % al año): así se comparan los días contra lo que regresa. */
    private const val PERCENT_PER_DAY = 0.03
    private const val WAIVER_BONUS = 1.0

    fun rank(
        cards: List<CreditCard>, availableByCard: Map<Long, Double>, waivers: Map<Long, WaiverProgress>,
        amount: Double? = null, category: String? = null, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault(), dollar: Double? = null, installments: Boolean = false,
    ): List<CardAdvice> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return cards.map { card ->
            val due = BillingPeriodUtils.getPeriodForTransaction(now, card.cutoffDay, card.paymentDueDay).paymentDueDate
            val available = availableByCard[card.id] ?: card.creditLimit
            CardAdvice(
                card, ChronoUnit.DAYS.between(today, Instant.ofEpochMilli(due).atZone(zone).toLocalDate()).toInt(), due,
                card.reward?.takeIf { !installments || it.installments }, waivers[card.id], available > 0 && available >= (amount ?: 0.0),
            )
        }.sortedWith(compareByDescending<CardAdvice> { it.fits }.thenByDescending {
            it.days * PERCENT_PER_DAY + (it.reward?.percent(category, dollar) ?: 0.0) + if ((it.waiver?.missing ?: 0.0) > 0) WAIVER_BONUS else 0.0
        }.thenBy { it.card.id })
    }
}
