package com.example.solanceapp.utils

import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Reward
import com.example.solanceapp.data.model.RewardKind
import com.example.solanceapp.data.model.Split
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.rates.DollarTable
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale
import kotlin.math.floor

/** Lo ganado en un programa. [year] es lo de todo el año [calendarYear]. */
data class RewardTotal(val kind: RewardKind, val name: String, val amount: Double, val year: Double, /** En pesos; nulo si no se sabe cuánto vale. */ val worth: Double?,
    /** Hay compras en pesos sin contar: da por dólar y todavía no se sabe a cuánto está. */
    val missingRate: Boolean = false,
    val calendarYear: Int = 0,
)

/** Cuánto da cada compra. Es un cálculo con lo registrado: el banco puede redondear o excluir algunas. */
object RewardsCalculator {
    fun earned(reward: Reward?, spend: Spend, table: DollarTable): Double = earnedOrNull(reward, spend, table) ?: 0.0

    /** Nulo si hace falta el tipo de cambio y no se tiene. */
    private fun earnedOrNull(reward: Reward?, spend: Spend, table: DollarTable): Double? {
        val purchase = spend.transaction ?: return 0.0
        if (reward == null || spend.amount <= 0 || purchase.isInstallment && !reward.installments) return 0.0
        val rate = reward.rate(purchase.category)
        if (rate <= 0) return 0.0
        if (reward.kind == RewardKind.CASHBACK) return spend.amount * rate / 100
        // Si se compró en dólares ya se sabe cuántos fueron.
        val dollars = purchase.originalAmount?.takeIf { reward.dollars && purchase.originalCurrency == "USD" && it > 0 }
        if (dollars != null) return dollars * spend.amount / purchase.amount * rate
        return spend.amount / (if (reward.followsDollar) table.on(purchase.date) ?: return null else reward.every) * rate
    }

    /** Lo de una compra, ya sin lo que se devolvió. */
    fun earned(card: CreditCard, purchase: Transaction, table: DollarTable, refunded: Double = 0.0): Double =
        earned(card.reward, Spend(purchase.date, purchase.category, purchase.amount - refunded, refunded, purchase), table)

    /** Lo ganado con una tarjeta en un ciclo y en el año en curso, aunque el ciclo cierre en el siguiente. Nulo si no da nada. */
    fun onCard(card: CreditCard, spending: List<Spend>, start: Long, end: Long, table: DollarTable, zone: ZoneId = ZoneId.systemDefault(), now: Long = System.currentTimeMillis()): RewardTotal? {
        val reward = card.reward ?: return null
        val year = Instant.ofEpochMilli(now).atZone(zone).year
        val amount = spending.filter { it.date in start..end }.sumOf { earned(reward, it, table) }
        fun inYear(spend: Spend) = Instant.ofEpochMilli(spend.date).atZone(zone).year == year
        return RewardTotal(reward.kind, reward.program, amount, spending.filter(::inYear).sumOf { earned(reward, it, table) }, worth(reward, amount),
            missingRate = spending.any { (it.date in start..end || inYear(it)) && earnedOrNull(reward, it, table) == null }, calendarYear = year)
    }

    /** Lo ganado en [month], junto por programa: dos tarjetas pueden sumar al mismo. */
    fun byProgram(cards: List<CreditCard>, spending: List<Spend>, month: YearMonth, table: DollarTable, zone: ZoneId = ZoneId.systemDefault()): List<RewardTotal> {
        val rewards = cards.mapNotNull { card -> card.reward?.let { card to it } }
        if (rewards.isEmpty()) return emptyList()
        val byCard = spending.filter { it.transaction != null }.groupBy { it.transaction!!.cardId }
        fun monthOf(spend: Spend) = YearMonth.from(Instant.ofEpochMilli(spend.date).atZone(zone))
        return rewards.map { (card, reward) ->
            val earned = byCard[card.id].orEmpty().map { monthOf(it) to earnedOrNull(reward, it, table) }.filter { it.first.year == month.year }
            val amount = earned.filter { it.first == month }.sumOf { it.second ?: 0.0 }
            // Sin programa no se sabe si dos tarjetas juntan lo mismo: cada una va aparte. El cashback siempre es dinero.
            val name = if (reward.kind == RewardKind.CASHBACK) "" else reward.program.ifEmpty { card.cardNickname }
            val program = Triple(reward.kind, Split.key(reward.program), card.id.takeIf { reward.kind != RewardKind.CASHBACK && reward.program.isEmpty() })
            program to RewardTotal(reward.kind, name, amount, earned.sumOf { it.second ?: 0.0 }, worth(reward, amount), earned.any { it.second == null }, month.year)
        }.groupBy({ it.first }, { it.second }).values.map { same ->
            same.first().copy(name = Split.spelling(same.map { it.name }), missingRate = same.any { it.missingRate }, amount = same.sumOf { it.amount }, year = same.sumOf { it.year }, worth = if (same.any { it.worth == null }) null else same.sumOf { it.worth!! })
        }.filter { it.missingRate || isAny(it.kind, it.year) }.sortedWith(compareBy<RewardTotal> { it.kind != RewardKind.MILES }.thenByDescending { it.amount })
    }

    private fun worth(reward: Reward, amount: Double): Double? = when {
        reward.kind == RewardKind.CASHBACK -> amount
        reward.thousandWorth > 0 -> amount * reward.thousandWorth / 1_000
        else -> null
    }

    /** Millas y puntos completos; el cashback, en centavos. */
    private fun whole(kind: RewardKind, amount: Double): Double =
        if (kind == RewardKind.CASHBACK) MoneyMath.normalize(amount) else floor(amount + 1e-6)

    /** «$12.84» o «1,240». */
    fun number(kind: RewardKind, amount: Double): String =
        if (kind == RewardKind.CASHBACK) FormatUtils.formatCurrency(whole(kind, amount)) else String.format(Locale.US, "%,d", whole(kind, amount).toLong())

    /** Lo que va después de [number]: «de cashback», «milla» o «puntos». */
    fun unit(kind: RewardKind, amount: Double): String = when {
        kind == RewardKind.CASHBACK -> "de cashback"
        whole(kind, amount) == 1.0 -> kind.one
        else -> kind.many
    }

    /** «millas MileagePlus». Si el programa ya empieza así («Puntos BBVA»), no se repite. */
    fun label(total: RewardTotal, hidden: Boolean): String {
        // Oculto siempre va en plural: «1 milla» diría cuántas son.
        val unit = if (hidden && total.kind != RewardKind.CASHBACK) total.kind.many else unit(total.kind, total.amount)
        val repeated = total.kind != RewardKind.CASHBACK && Split.key(total.name).substringBefore(' ') in setOf(total.kind.one, total.kind.many)
        return if (repeated) total.name else "$unit ${total.name}".trim()
    }

    fun isAny(kind: RewardKind, amount: Double): Boolean = whole(kind, amount) > 0
}
