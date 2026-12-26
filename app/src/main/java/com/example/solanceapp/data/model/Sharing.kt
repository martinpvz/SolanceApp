package com.example.solanceapp.data.model

import java.math.BigInteger
import java.text.Normalizer
import java.util.Locale

/** Dinero que alguien te dio a ti por una compra, sin pasar por la tarjeta. En centavos. */
data class Receipt(val amount: Long, val date: Long)

/** Parte de una compra. Sin [name] es la tuya. El peso es relativo: 1, 1 y 1 es un tercio cada quien. */
data class Share(val name: String, val weight: Int, val receipts: List<Receipt> = emptyList()) {
    val isYou: Boolean get() = name.isEmpty()
    val received: Long get() = receipts.sumOf { it.amount }
}

/**
 * De quién es una compra. Se guarda como "|50;Papá|50|50000@1766700000000": nombre, peso y lo que ya te dio.
 * Vacío = toda tuya. Es para llevar la cuenta: en la tarjeta sigue siendo una sola compra.
 */
object Split {
    const val MAX_PEOPLE = 12
    private const val MAX_WEIGHT = 1_000_000
    private val reserved = Regex("[|;@,\\s]+")
    private val you = setOf("yo", "tú", "tu", "mi", "mí", "mío", "mio")

    /** Vacío si no sirve como nombre de otra persona. */
    fun cleanName(raw: String): String = raw.replace(reserved, " ").trim().take(24).trim().takeUnless { it.lowercase(Locale.ROOT) in you }.orEmpty()

    private val accents = Regex("[\\p{M}&&[^\u0303]]+")

    /** Lo que distingue a una persona: «papa» y «Papá» son la misma, pero la ñ es otra letra. */
    fun key(name: String): String =
        (if (name.all { it.code < 128 }) name else Normalizer.normalize(name, Normalizer.Form.NFD).replace(accents, "")).trim().lowercase(Locale.ROOT)

    fun same(a: String, b: String): Boolean = a.equals(b, ignoreCase = true) || key(a) == key(b)

    /** De las formas en que se escribió a una misma persona, la que lleva acentos. */
    fun spelling(names: List<String>): String = names.firstOrNull { name -> name.any { it.code >= 128 } } ?: names.first()

    /** Cada persona una sola vez, en el orden en que aparece. */
    fun distinct(names: List<String>): List<String> = names.groupBy(::key).values.map(::spelling)

    /** Dos veces la misma persona es una sola, con lo de ambas. */
    private fun merge(shares: List<Share>): List<Share> = shares.groupBy { key(it.name) }.values
        .map { same -> same.singleOrNull() ?: Share(spelling(same.map { it.name }), same.sumOf { it.weight }, same.flatMap { it.receipts }) }

    fun parse(stored: String): List<Share> = merge(stored.split(';').filter { '|' in it }.mapNotNull { part ->
        val fields = part.split('|')
        val weight = fields[1].toIntOrNull()?.takeIf { it in 0..MAX_WEIGHT } ?: return@mapNotNull null
        Share(fields[0], weight, fields.getOrNull(2).orEmpty().split(',').mapNotNull { receipt ->
            val amount = receipt.substringBefore('@').toLongOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
            Receipt(amount, receipt.substringAfter('@', "").toLongOrNull() ?: return@mapNotNull null)
        })
    })

    fun format(shares: List<Share>): String {
        val merged = merge(shares.map { if (it.isYou) it else it.copy(name = cleanName(it.name)) })
            .filter { it.weight > 0 || it.receipts.isNotEmpty() }
        if (merged.none { !it.isYou } || merged.sumOf { it.weight } <= 0) return ""
        // Al juntar personas el peso puede pasar del tope que se acepta al leer: se reduce sin cambiar la proporción.
        val heaviest = merged.maxOf { it.weight }
        fun weight(value: Int) = if (heaviest <= MAX_WEIGHT || value == 0) value else (value.toLong() * MAX_WEIGHT / heaviest).toInt().coerceAtLeast(1)
        return merged.sortedBy { !it.isYou }.joinToString(";") { share ->
            listOfNotNull(share.name, weight(share.weight).toString(), share.receipts.takeIf { it.isNotEmpty() }?.joinToString(",") { "${it.amount}@${it.date}" }).joinToString("|")
        }
    }

    fun normalize(stored: String): String = format(parse(stored))

    fun only(name: String?): String = name?.let { format(listOf(Share(it, 1))) }.orEmpty()

    fun equal(names: List<String>): String = format(names.map { Share(it, 1) })

    /** El mismo reparto para otra compra, sin lo que ya se pagó de esta. */
    fun template(stored: String): String = format(parse(stored).map { it.copy(receipts = emptyList()) })

    fun rename(stored: String, from: String, to: String): String = format(parse(stored).map { if (!it.isYou && same(it.name, from)) it.copy(name = to) else it })

    /** Reparte sin perder ni inventar centavos: el que sobra va a quien más se quedó corto. */
    fun portions(total: Long, weights: List<Int>): List<Long> = divide(total, weights.map { it.toLong() })

    /** Como [portions], para repartir según otras cantidades en centavos. */
    fun divide(total: Long, weights: List<Long>): List<Long> {
        val sum = weights.sum()
        if (sum <= 0L) return weights.map { 0L }
        // Con cantidades enormes la multiplicación no cabe en un Long.
        val parts = if (total <= Long.MAX_VALUE / weights.max().coerceAtLeast(1L)) weights.map { total * it / sum to total * it % sum }
        else weights.map { BigInteger.valueOf(total).multiply(BigInteger.valueOf(it)).divideAndRemainder(BigInteger.valueOf(sum)) }.map { (part, rest) -> part.toLong() to rest.toLong() }
        val base = parts.map { it.first }
        val extra = weights.indices.sortedByDescending { parts[it].second }.take((total - base.sum()).toInt()).toSet()
        return base.mapIndexed { index, amount -> if (index in extra) amount + 1 else amount }
    }

    /** Porcentajes enteros que siempre suman 100. */
    fun percents(shares: List<Share>): List<Int> = portions(100, shares.map { it.weight }).map { it.toInt() }

    /** «Papá», «50% tuyo», «Ana y Luis» o «3 personas»; nulo si la compra es solo tuya. */
    fun label(stored: String): String? {
        val shares = parse(stored).filter { it.weight > 0 }
        val others = shares.filterNot { it.isYou }
        return when {
            others.isEmpty() -> null
            others.size < shares.size -> "${percents(shares)[shares.indexOfFirst { it.isYou }]}% tuyo"
            others.size == 1 -> others.single().name
            others.size == 2 -> "${others[0].name} y ${others[1].name}"
            else -> "${others.size} personas"
        }
    }

    /** «Papá 50% · Tú 50%», para el reporte. */
    fun describe(stored: String): String = parse(stored).let { shares ->
        shares.zip(percents(shares)).joinToString(" · ") { (share, percent) -> "${share.name.ifEmpty { "Tú" }} $percent%" }
    }
}

/**
 * Las personas que se ofrecen al repartir: las de siempre y las que se agregaron. [hidden] son las que se quitaron de la lista.
 * Quitar a alguien de aquí no toca sus compras.
 */
data class FrequentPeople(val saved: List<String> = emptyList(), val hidden: Set<String> = emptySet()) {
    /** Primero las que ya se usaron, luego las agregadas y al final las de siempre. */
    fun suggestions(used: List<String>): List<String> = Split.distinct((used.filterNot(::isHidden).take(MAX_USED) + saved + PRESETS).filterNot(::isHidden))

    fun with(name: String): FrequentPeople = Split.cleanName(name).let { clean ->
        if (clean.isEmpty()) this else FrequentPeople((saved.filterNot { Split.same(it, clean) } + clean).takeLast(MAX), hidden - Split.key(clean))
    }

    fun without(name: String): FrequentPeople = Split.key(name).let { key ->
        if (key.isEmpty()) this else FrequentPeople(saved.filterNot { Split.same(it, name) }, (hidden - key + key).toList().takeLast(MAX).toSet())
    }

    /** Lo que viene de un respaldo, sin nombres vacíos, repetidos ni listas sin fin. Quien está en la lista no puede estar quitado. */
    fun cleaned(): FrequentPeople {
        val names = Split.distinct(saved.map(Split::cleanName).filter { it.isNotEmpty() }).take(MAX)
        return FrequentPeople(names, hidden.map { Split.key(Split.cleanName(it)) }.filter { it.isNotEmpty() }.toSet().minus(names.map(Split::key).toSet()).take(MAX).toSet())
    }

    private fun isHidden(name: String) = Split.key(name) in hidden

    companion object {
        val PRESETS = listOf("Papá", "Mamá", "Pareja", "Hermano", "Hermana")
        private const val MAX_USED = 8
        private const val MAX = 100
    }
}

/** Tarjeta adicional: otra terminación que carga a la misma cuenta. */
data class AdditionalCard(val name: String, val digits: String)

/** Se guardan como "Papá|4830;Ana|1200". */
object Additionals {
    fun parse(stored: String): List<AdditionalCard> = stored.split(';').mapNotNull { part ->
        val name = Split.cleanName(part.substringBefore('|'))
        part.substringAfter('|', "").takeIf { name.isNotEmpty() && it.length == 4 && it.all(Char::isDigit) }?.let { AdditionalCard(name, it) }
    }.distinctBy { it.digits }

    fun format(cards: List<AdditionalCard>): String = parse(cards.joinToString(";") { "${Split.cleanName(it.name)}|${it.digits}" }).joinToString(";") { "${it.name}|${it.digits}" }
}
