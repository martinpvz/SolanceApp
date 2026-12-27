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

/** Lo ganado en un programa. [year] es lo de todo el año al que pertenece [amount]. */
data class RewardTotal(val kind: RewardKind, val name: String, val amount: Double, val year: Double, /** En pesos; nulo si no se sabe cuánto vale. */ val worth: Double?,
    /** Da por dólar y todavía no se ha podido consultar a cuánto está. */
    val missingRate: Boolean = false,
)

/** Cuánto da cada compra. Es un cálculo con lo registrado: el banco puede redondear o excluir algunas. */
object RewardsCalculator {
    fun earned(reward: Reward?, spend: Spend, table: DollarTable): Double {
        val purchase = spend.transaction ?: return 0.0
        if (reward == null || spend.amount <= 0 || purchase.isInstallment && !reward.installments) return 0.0
        val rate = reward.rate(purchase.category)
        if (reward.kind == RewardKind.CASHBACK) return spend.amount * rate / 100
        // Si se compró en dólares ya se sabe cuántos fueron.
        val dollars = purchase.originalAmount?.takeIf { reward.dollars && purchase.originalCurrency == "USD" && it > 0 }
        if (dollars != null) return dollars * spend.amount / purchase.amount * rate
        return spend.amount / (if (reward.followsDollar) table.on(purchase.date) ?: return 0.0 else reward.every) * rate
    }

    /** Lo de una compra, ya sin lo que se devolvió. */
    fun earned(card: CreditCard, purchase: Transaction, table: DollarTable, refunded: Double = 0.0): Double =
        earned(card.reward, Spend(purchase.date, purchase.category, purchase.amount - refunded, refunded, purchase), table)

    /** Lo ganado con una tarjeta entre dos fechas y en el año de la última. Nulo si no da nada. */
    fun onCard(card: CreditCard, spending: List<Spend>, start: Long, end: Long, table: DollarTable, zone: ZoneId = ZoneId.systemDefault()): RewardTotal? {
        val reward = card.reward ?: return null
        val year = Instant.ofEpochMilli(end).atZone(zone).year
        val amount = spending.filter { it.date in start..end }.sumOf { earned(reward, it, table) }
        return RewardTotal(reward.kind, reward.program, amount, spending.filter { Instant.ofEpochMilli(it.date).atZone(zone).year == year }.sumOf { earned(reward, it, table) }, worth(reward, amount),
            missingRate = reward.followsDollar && table.isEmpty)
    }

    /** Lo ganado en [month], junto por programa: dos tarjetas pueden sumar al mismo. */
    fun byProgram(cards: List<CreditCard>, spending: List<Spend>, month: YearMonth, table: DollarTable, zone: ZoneId = ZoneId.systemDefault()): List<RewardTotal> {
        val rewards = cards.mapNotNull { card -> card.reward?.let { card to it } }
        if (rewards.isEmpty()) return emptyList()
        val byCard = spending.filter { it.transaction != null }.groupBy { it.transaction!!.cardId }
        fun monthOf(spend: Spend) = YearMonth.from(Instant.ofEpochMilli(spend.date).atZone(zone))
        return rewards.map { (card, reward) ->
            val earned = byCard[card.id].orEmpty().map { monthOf(it) to earned(reward, it, table) }
            val amount = earned.filter { it.first == month }.sumOf { it.second }
            // Sin programa no se sabe si dos tarjetas juntan lo mismo: cada una va aparte. El cashback siempre es dinero.
            val name = if (reward.kind == RewardKind.CASHBACK) "" else reward.program.ifEmpty { card.cardNickname }
            RewardTotal(reward.kind, name, amount, earned.filter { it.first.year == month.year }.sumOf { it.second }, worth(reward, amount))
        }.groupBy { it.kind to Split.key(it.name) }.values.map { same ->
            same.first().copy(amount = same.sumOf { it.amount }, year = same.sumOf { it.year }, worth = if (same.any { it.worth == null }) null else same.sumOf { it.worth!! })
        }.filter { whole(it.kind, it.year) > 0 }.sortedWith(compareBy<RewardTotal> { it.kind != RewardKind.MILES }.thenByDescending { it.amount })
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

    fun isAny(kind: RewardKind, amount: Double): Boolean = whole(kind, amount) > 0
}
