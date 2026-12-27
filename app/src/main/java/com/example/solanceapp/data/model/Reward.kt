package com.example.solanceapp.data.model

import java.math.BigDecimal

enum class RewardKind(val label: String, val one: String, val many: String) {
    CASHBACK("Cashback", "", ""), MILES("Millas", "milla", "millas"), POINTS("Puntos", "punto", "puntos")
}

/**
 * Lo que da una tarjeta por comprar. En cashback [rules] son porcentajes; en millas y puntos, cuántas dan por cada
 * [every] pesos. Con [dollars] la tasa es por dólar, y [every] es un tipo de cambio fijo o cero para usar el de cada día.
 */
data class Reward(
    val kind: RewardKind,
    /** Por categoría, como en [Cashback]: el asterisco es el de todas las compras. */
    val rules: Map<String, Double>,
    val program: String = "",
    val every: Double = 1.0,
    val dollars: Boolean = false,
    /** Lo que valen mil, en pesos. Cero = no se sabe. */
    val thousandWorth: Double = 0.0,
    /** Si las compras a meses también dan. */
    val installments: Boolean = false,
) {
    /** Necesita el tipo de cambio de cada día. */
    val followsDollar: Boolean get() = dollars && every <= 0

    fun rate(category: String?): Double = rules[category] ?: rules[Cashback.BASE] ?: 0.0

    /** De cada cien pesos, cuántos regresan: así se compara contra otra tarjeta. Cero si no se sabe cuánto valen. */
    fun percent(category: String?, dollar: Double?): Double =
        if (kind == RewardKind.CASHBACK) rate(category) else (if (followsDollar) dollar else every)?.let { rate(category) / it * thousandWorth / 10 } ?: 0.0

    /** «1% de cashback», «2 millas por dólar en Viajes», «1.7 puntos por cada $10». Nulo si no da nada. */
    fun describe(category: String?): String? {
        val rate = rate(category).takeIf { it > 0 } ?: return null
        val where = if (category != null && category in rules) " en $category" else ""
        if (kind == RewardKind.CASHBACK) return "${plain(rate)}% de cashback$where"
        val unit = if (rate == 1.0) kind.one else kind.many
        return "${plain(rate)} $unit " + (if (dollars) "por dólar" else if (every == 1.0) "por peso" else "por cada $${plain(every)}") + where
    }

    companion object {
        const val MAX_PROGRAM = 30
        /** Los programas más comunes en México, para no escribirlos. */
        fun programs(kind: RewardKind): List<String> = when (kind) {
            RewardKind.CASHBACK -> emptyList()
            RewardKind.MILES -> listOf("MileagePlus", "Aeroméxico Rewards")
            RewardKind.POINTS -> listOf("Recompensa Total Banorte", "Puntos BBVA", "Puntos Premia Banamex", "Membership Rewards", "Aeroméxico Rewards", "Unique Rewards", "Scotia Rewards")
        }

        internal fun plain(value: Double): String = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

        /** "MILES|MileagePlus|18.5|1|250|0|*=2;Viajes=3". Los porcentajes de cashback siguen en su propio campo. */
        fun format(reward: Reward?): String = when {
            reward == null || reward.kind == RewardKind.CASHBACK && !reward.installments -> ""
            else -> listOf(
                reward.kind.name, reward.program.replace(Regex("[|\\s]+"), " ").trim().take(MAX_PROGRAM).trim(), plain(reward.every), if (reward.dollars) "1" else "0",
                plain(reward.thousandWorth), if (reward.installments) "1" else "0", if (reward.kind == RewardKind.CASHBACK) "" else Cashback.format(reward.rules),
            ).joinToString("|")
        }

        /** Nulo si la tarjeta no da nada o lo guardado no se entiende. */
        fun parse(stored: String, cashback: String): Reward? {
            val fields = stored.split('|', limit = 7)
            val kind = RewardKind.entries.firstOrNull { it.name == fields[0] } ?: RewardKind.CASHBACK
            val installments = fields.getOrNull(5) == "1"
            if (kind == RewardKind.CASHBACK) return Cashback.parse(cashback).takeIf { it.isNotEmpty() }?.let { Reward(kind, it, installments = installments) }
            fun number(index: Int) = fields.getOrNull(index)?.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }
            return Reward(
                kind, Cashback.parse(fields.getOrNull(6).orEmpty()).ifEmpty { return null }, fields[1],
                number(2)?.takeIf { it > 0 || fields[3] == "1" } ?: return null, fields[3] == "1", number(4) ?: 0.0, installments,
            )
        }
    }
}
