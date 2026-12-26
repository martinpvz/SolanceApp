package com.example.solanceapp.utils

import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Split
import com.example.solanceapp.data.model.Transaction
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Lo que una persona debe de una compra. */
data class PersonPurchase(
    val purchase: Transaction,
    /** Todo lo que le falta, con los meses por venir. */
    val owes: Double,
    /** Lo que le toca ya. A meses y al corriente, su próxima mensualidad. */
    val now: Double,
    val upToDate: Boolean,
    val paid: Double,
    val percent: Int,
    /** El precio, ya sin lo que devolvió la tienda. */
    val price: Double,
)

data class PersonCardDebt(val card: CreditCard, val purchases: List<PersonPurchase>) {
    val total: Double get() = MoneyMath.sumMajor(purchases.map { it.owes })
}

/** Lo que una persona te debe en todas tus tarjetas. */
data class PersonSummary(val name: String, val cards: List<PersonCardDebt>) {
    val purchases: List<PersonPurchase> get() = cards.flatMap { it.purchases }
    val total: Double get() = MoneyMath.sumMajor(cards.map { it.total })
    /** Sin las mensualidades que todavía no le tocan. */
    val now: Double get() = MoneyMath.sumMajor(purchases.filterNot { it.upToDate }.map { it.now })
    /** Hay mensualidades que vencen después: lo de ahora no es todo. */
    val hasLater: Boolean get() = MoneyMath.toMinor(now) < MoneyMath.toMinor(total)
}

object PersonSummaries {
    /** Las tarjetas en su orden de siempre y las compras de la más reciente a la más vieja. */
    fun of(name: String, cards: List<CreditCard>, transactions: List<Transaction>, payments: List<Payment>, now: Long = System.currentTimeMillis()): PersonSummary {
        val byCard = transactions.groupBy { it.cardId }
        val paymentsByCard = payments.groupBy { it.cardId }
        val spellings = mutableListOf<String>()
        val debts = cards.mapNotNull { card ->
            val all = byCard[card.id].orEmpty()
            fun Transaction.isShared() = Split.parse(split).any { !it.isYou && Split.same(it.name, name) }
            val shared = all.filter { it.date <= now && it.isShared() }.ifEmpty { return@mapNotNull null }
            // Sus pagos sin compra se reparten entre todas las de la tarjeta: hay que ver la cuenta completa.
            val allocations = PaymentAllocationCalculator.allocate(all, paymentsByCard[card.id].orEmpty(), now)
            val owed = shared.sortedByDescending { it.date }.mapNotNull { purchase ->
                val allocation = allocations.getValue(purchase.id)
                val person = allocation.people.firstOrNull { !it.isYou && Split.same(it.name, name) }?.takeUnless { it.settled } ?: return@mapNotNull null
                val debt = Reminders.debts(purchase, card, allocation, now).first { Split.same(it.name, name) }
                spellings += person.name
                PersonPurchase(purchase, person.owes, debt.amount, debt.upToDate, person.paid, person.percent, MoneyMath.normalize(purchase.amount - allocation.refunded))
            }
            if (owed.isEmpty()) null else PersonCardDebt(card, owed)
        }
        return PersonSummary(Split.spelling(spellings.ifEmpty { listOf(name) }), debts)
    }

    /** El resumen listo para mandarse. Las tarjetas van solo con su nombre: la terminación no hace falta. Sin montos si la app los oculta. */
    fun message(summary: PersonSummary, hideAmounts: Boolean = false, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): String = buildString {
        fun money(value: Double) = FormatUtils.formatCurrency(value)
        append("Hola, ${summary.name}. Te paso el resumen de tus compras con ${if (summary.cards.size == 1) "mi tarjeta" else "mis tarjetas"}:\n")
        summary.cards.forEach { debt ->
            append("\n${debt.card.cardNickname}")
            if (!hideAmounts && summary.cards.size > 1) append(": ${money(debt.total)}")
            debt.purchases.forEach { item ->
                val purchase = item.purchase
                append("\n• ${purchase.description}, ")
                append(if (purchase.isInstallment) "a ${purchase.installmentMonths} meses" else day(purchase.date, now, zone))
                if (hideAmounts) return@forEach
                append(": ")
                append(when {
                    item.upToDate -> "vas al corriente, la próxima es de ${money(item.now)}"
                    purchase.isInstallment -> "${money(item.now)} este mes"
                    else -> money(item.owes)
                })
                val notes = listOfNotNull(
                    "tu parte de ${money(item.price)}".takeIf { item.percent < 100 },
                    "ya pusiste ${money(item.paid)}".takeIf { !purchase.isInstallment && MoneyMath.toMinor(item.paid) > 0 },
                    "te faltan ${money(item.owes)} en total".takeIf { MoneyMath.toMinor(item.now) < MoneyMath.toMinor(item.owes) },
                )
                if (notes.isNotEmpty()) append(notes.joinToString(", ", " (", ")"))
            }
            append("\n")
        }
        if (hideAmounts) return@buildString
        append(when {
            !summary.hasLater -> "\nTotal: ${money(summary.total)}"
            MoneyMath.toMinor(summary.now) <= 0L -> "\nPor ahora no te toca nada. Con los meses que faltan son ${money(summary.total)}."
            else -> "\nPor ahora te tocan ${money(summary.now)}. Con los meses que faltan son ${money(summary.total)}."
        })
    }.trim()

    private fun day(timestamp: Long, now: Long, zone: ZoneId): String {
        val date = Instant.ofEpochMilli(timestamp).atZone(zone)
        return (if (date.year == Instant.ofEpochMilli(now).atZone(zone).year) dayMonth else dayMonthYear).format(date)
    }

    private val dayMonth = DateTimeFormatter.ofPattern("d 'de' MMMM", FormatUtils.mexicanLocale)
    private val dayMonthYear = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", FormatUtils.mexicanLocale)
}
