package com.example.solanceapp.utils

import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Split
import com.example.solanceapp.data.model.Transaction

/** Cómo va una persona en una compra. Sin [name] eres tú. */
data class PersonBalance(
    val name: String,
    val percent: Int,
    /** Lo que le toca, ya sin lo que devolvió la tienda. */
    val share: Double,
    /** Lo que ya puso: a la tarjeta y, si no eres tú, también lo que te dio. */
    val paid: Double,
    /**
     * Lo que le falta. Lo tuyo es lo que queda en la tarjeta menos lo que deben los demás: si alguien te
     * dio su parte a ti, pagarla ya te toca a ti.
     */
    val owes: Double,
    /** Puso más de lo que le tocaba. */
    val extra: Double = 0.0,
) {
    val isYou: Boolean get() = name.isEmpty()
    val label: String get() = name.ifEmpty { "Tú" }
    val settled: Boolean get() = MoneyMath.toMinor(owes) <= 0L
}

/** Cuentas de una compra repartida mientras se le asignan los pagos. En centavos. */
internal class SharedPurchase(private val purchase: Transaction, asOfMillis: Long = Long.MAX_VALUE) {
    private val shares = Split.parse(purchase.split)
    private val weights = shares.map { it.weight }
    private val put = LongArray(shares.size) { i -> shares[i].receipts.filter { it.date <= asOfMillis }.sumOf { it.amount } }
    private var portions = Split.portions(MoneyMath.toMinor(purchase.amount), weights)
    private var back = 0L

    private fun index(person: String) = shares.indexOfFirst { !it.isYou && Split.same(it.name, person) }

    fun refunded(amount: Long) {
        back = amount
        portions = Split.portions(MoneyMath.toMinor(purchase.amount) - amount, weights)
    }

    fun paid(person: String, amount: Long) {
        index(person).takeIf { it >= 0 }?.let { put[it] += amount }
    }

    /** Lo que le falta a [person]; con [months], solo de las mensualidades cobradas hasta entonces. */
    fun owes(person: String, months: Int?): Long = index(person).let { i ->
        if (i < 0) 0L else ((if (months == null) portions[i] else portionThrough(purchase, weights, months, back)[i]) - put[i]).coerceAtLeast(0L)
    }

    fun owedByOthers(): Long = shares.indices.filterNot { shares[it].isYou }.sumOf { (portions[it] - put[it]).coerceAtLeast(0L) }

    fun balances(remaining: Long): List<PersonBalance> {
        val percents = Split.percents(shares)
        val others = shares.indices.filterNot { shares[it].isYou }.map { i ->
            balance(shares[i].name, percents[i], portions[i], put[i], (portions[i] - put[i]).coerceAtLeast(0L))
        }
        val mine = shares.indexOfFirst { it.isYou }
        val share = if (mine < 0) 0L else portions[mine]
        val owes = (remaining - owedByOthers()).coerceAtLeast(0L)
        // Aunque no sea tuya, si te dieron el dinero o pagaste por ellos, te toca saberlo.
        val you = balance("", if (mine < 0) 0 else percents[mine], share, (share - owes).coerceAtLeast(0L), owes)
        return if (mine >= 0 || owes > 0L) listOf(you) + others else others
    }

    private fun balance(name: String, percent: Int, share: Long, paid: Long, owes: Long) = PersonBalance(name, percent, MoneyMath.fromMinor(share),
        MoneyMath.fromMinor(paid), MoneyMath.fromMinor(owes), MoneyMath.fromMinor((paid - share).coerceAtLeast(0L)))
}

/** Lo que le toca a cada quien de las primeras [months] mensualidades, sin las que canceló una devolución. */
private fun portionThrough(purchase: Transaction, weights: List<Int>, months: Int, refunded: Long): List<Long> {
    val billed = (1..months).sumOf { MoneyMath.toMinor(InstallmentManager.getInstallmentTargetAmount(purchase, it)) }
    return Split.portions(minOf(billed, MoneyMath.toMinor(purchase.amount) - refunded), weights)
}

/** Las mensualidades de una persona en una compra a meses. */
data class PersonPlan(
    /** Lo que le falta de cada mensualidad, de la primera sin cubrir a la última. */
    val pending: List<Double>,
    val coveredMonths: Int,
    val months: Int,
    /** Lo que ya se cobró en este corte y no ha puesto. */
    val dueNow: Double,
)

/** Una persona en toda la tarjeta. */
data class CardPerson(val name: String, val owes: Double, val dueNow: Double, val purchases: Int, val digits: String? = null,
    /** De lo que debe, lo que ya pagaste tú por esa persona. */
    val toYou: Double = 0.0,
) {
    val isYou: Boolean get() = name.isEmpty()
    val label: String get() = name.ifEmpty { "Tú" }
}

object SharedPurchases {
    /**
     * Cada persona lleva sus propios meses: que una adelante no significa que la otra ya pagó.
     * [billed] son las mensualidades cobradas hasta el corte que toca pagar.
     */
    fun plan(purchase: Transaction, person: PersonBalance, refunded: Double, billed: Int): PersonPlan {
        val shares = Split.parse(purchase.split)
        val index = shares.indexOfFirst { if (person.isYou) it.isYou else Split.same(it.name, person.name) }
        val back = MoneyMath.toMinor(refunded)
        val owes = MoneyMath.toMinor(person.owes)
        val last = InstallmentManager.lastBilledMonth(purchase, refunded)
        val share = MoneyMath.toMinor(person.share)
        fun through(month: Int): Long = if (index < 0) 0L else minOf(share, portionThrough(purchase, shares.map { it.weight }, month, back)[index])
        // Puede ser negativo: te dieron dinero que todavía no pasa a la tarjeta, y es lo primero que toca pagar.
        val paid = share - owes
        fun due(month: Int): Long = (through(month) - paid).coerceIn(0L, owes)
        var before = 0L
        val pending = (1..last).mapNotNull { month ->
            val due = if (month == last) owes else due(month)
            (due - before).takeIf { it > 0L }?.let { before = due; MoneyMath.fromMinor(it) }
        }
        return PersonPlan(pending, (1..last).count { due(it) == 0L && (it < last || owes == 0L) }, last, MoneyMath.fromMinor(if (billed >= last) owes else if (billed <= 0) 0L else due(billed)))
    }

    /** Mensualidades de [purchase] que ya entran en el corte por pagar. */
    fun billedMonths(purchase: Transaction, card: CreditCard, now: Long): Int = InstallmentManager.billedMonths(
        purchase, BillingPeriodUtils.getCurrentBillingPeriodAt(card.cutoffDay, card.paymentDueDay, now), card.cutoffDay, card.paymentDueDay)

    /**
     * Quién debe qué en una tarjeta: tú, luego cada persona con algo pendiente o con tarjeta adicional.
     * Vacío si la tarjeta es solo tuya.
     */
    fun onCard(
        card: CreditCard, transactions: List<Transaction>, allocations: Map<Long, TransactionPaymentAllocation>,
        now: Long = System.currentTimeMillis(),
    ): List<CardPerson> {
        val period = BillingPeriodUtils.getCurrentBillingPeriodAt(card.cutoffDay, card.paymentDueDay, now)
        class Sum(var name: String) { var owes = 0L; var due = 0L; var toYou = 0L; var count = 0 }
        val people = LinkedHashMap<String, Sum>()
        fun of(name: String) = people.getOrPut(Split.key(name)) { Sum(name) }.also { it.name = Split.spelling(listOf(it.name, name)) }
        val additionals = card.additionalCards
        additionals.forEach { of(it.name) }
        var mine = 0L
        transactions.filter { it.date <= now }.forEach { purchase ->
            val allocation = allocations[purchase.id] ?: return@forEach
            // Lo que ya pagaste por otros no baja lo tuyo: por eso se suma compra por compra.
            mine += MoneyMath.toMinor(if (allocation.people.isEmpty()) allocation.remainingAmount else allocation.people.first().takeIf { it.isYou }?.owes ?: 0.0)
            val others = allocation.people.filterNot { it.isYou || it.settled }
            val covered = (MoneyMath.sumMinor(others.map { it.owes }) - MoneyMath.toMinor(allocation.remainingAmount)).coerceAtLeast(0L)
            val advanced = if (covered == 0L) emptyList() else Split.divide(covered, others.map { MoneyMath.toMinor(it.owes) })
            others.forEachIndexed { index, person ->
                of(person.name).apply {
                    toYou += advanced.getOrElse(index) { 0L }
                    owes += MoneyMath.toMinor(person.owes)
                    count++
                    due += MoneyMath.toMinor(when {
                        purchase.isInstallment -> plan(purchase, person, allocation.refunded, InstallmentManager.billedMonths(purchase, period, card.cutoffDay, card.paymentDueDay)).dueNow
                        purchase.date <= period.endDate -> person.owes
                        else -> 0.0
                    })
                }
            }
        }
        if (people.isEmpty()) return emptyList()
        val others = people.values.map { sum ->
            CardPerson(sum.name, MoneyMath.fromMinor(sum.owes), MoneyMath.fromMinor(sum.due), sum.count, additionals.firstOrNull { Split.same(it.name, sum.name) }?.digits, MoneyMath.fromMinor(sum.toYou))
        }.sortedByDescending { it.owes }
        return listOf(CardPerson("", MoneyMath.fromMinor(mine), 0.0, 0)) + others
    }

    /** Lo que te debe cada persona en todas tus tarjetas, de más a menos. */
    fun owed(allocations: Collection<TransactionPaymentAllocation>): List<Pair<String, Double>> = allocations.flatMap { it.people }
        .filterNot { it.isYou || it.settled }.groupBy { Split.key(it.name) }
        .map { (_, same) -> Split.spelling(same.map { it.name }) to MoneyMath.sumMajor(same.map { it.owes }) }.sortedByDescending { it.second }

    /** Nombres ya usados, para no volver a escribirlos: primero los de esta tarjeta y luego los más frecuentes. */
    fun knownPeople(transactions: List<Transaction>, cards: List<CreditCard>, cardId: Long? = null): List<String> {
        val here = cards.filter { it.id == cardId }.flatMap { it.additionalCards }.map { it.name }
        val used = transactions.flatMap { Split.parse(it.split) }.filterNot { it.isYou }.map { it.name }
            .groupBy(Split::key).values.sortedByDescending { it.size }.map(Split::spelling)
        return Split.distinct(here + used + cards.flatMap { it.additionalCards }.map { it.name })
    }
}
