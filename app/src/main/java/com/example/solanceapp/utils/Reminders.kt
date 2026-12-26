package com.example.solanceapp.utils

import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Reminder
import com.example.solanceapp.data.model.Transaction
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

/** Lo que toca recordarle a una persona. */
data class ReminderDebt(
    val name: String,
    /** Lo que le falta. A meses, lo que ya se le cobró o, si va al corriente, su próxima mensualidad. */
    val amount: Double,
    /** Lo que le tocaba en total. */
    val share: Double,
    /** A meses y al corriente: no debe nada todavía. */
    val upToDate: Boolean = false,
)

/** Lo que dice el aviso de una compra. */
data class ReminderNotice(
    val purchase: Transaction,
    val card: CreditCard,
    val debts: List<ReminderDebt>,
    /** Lo que falta por pagar a la tarjeta. */
    val remaining: Double,
    /** Todo lo que se debía al avisar, en centavos: si cambia, el aviso ya quedó viejo. */
    val owed: Long = 0L,
) {
    val people: List<String> get() = debts.map { it.name }
    val amount: Double get() = if (debts.isNotEmpty()) MoneyMath.sumMajor(debts.map { it.amount }) else remaining.takeIf { MoneyMath.toMinor(it) > 0 } ?: purchase.amount
}

/** Días que se ofrecen de un toque. */
data class ReminderDay(val label: String, val date: LocalDate)

object Reminders {
    fun debts(purchase: Transaction, card: CreditCard, allocation: TransactionPaymentAllocation, now: Long): List<ReminderDebt> {
        val people = allocation.people.filter { !it.isYou && !it.settled }
        if (!purchase.isInstallment) return people.map { ReminderDebt(it.name, it.owes, it.share) }
        val billed = SharedPurchases.billedMonths(purchase, card, now)
        return people.map { person ->
            val plan = SharedPurchases.plan(purchase, person, allocation.refunded, billed)
            val upToDate = MoneyMath.toMinor(plan.dueNow) <= 0L
            ReminderDebt(person.name, if (upToDate) plan.pending.firstOrNull() ?: person.owes else plan.dueNow, person.share, upToDate)
        }
    }

    /** Se decide al guardarlo: quien aún debe es la razón para recordar. */
    fun until(weekly: Boolean, debts: List<ReminderDebt>, remaining: Double): Reminder.Until = when {
        debts.isNotEmpty() -> Reminder.Until.PEOPLE
        weekly && MoneyMath.toMinor(remaining) > 0L -> Reminder.Until.PAID
        else -> Reminder.Until.REMOVED
    }

    /** Ya pagaron: no queda nada que recordar. */
    fun isDone(reminder: Reminder, debts: List<ReminderDebt>, remaining: Double): Boolean = when (reminder.until) {
        Reminder.Until.PEOPLE -> debts.isEmpty()
        Reminder.Until.PAID -> MoneyMath.toMinor(remaining) <= 0L
        Reminder.Until.REMOVED -> false
    }

    /** Mañana, el lunes y el día de pago de la tarjeta, sin repetir un mismo día. */
    fun days(card: CreditCard, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<ReminderDay> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val tomorrow = today.plusDays(1)
        val monday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
        val payment = BillingPeriodUtils.getNextPaymentDateAt(card.cutoffDay, card.paymentDueDay, now).toInstant().atZone(zone).toLocalDate()
        return listOf(
            ReminderDay("Mañana", tomorrow),
            if (monday == tomorrow) ReminderDay("En una semana", today.plusDays(7)) else ReminderDay("El lunes", monday),
            ReminderDay("Día de pago · ${dayMonth.format(payment)}", payment),
        ).filter { it.date.isAfter(today) }.distinctBy { it.date }
    }

    /** «Lunes 28 a las 10:00, y cada semana». */
    fun describe(reminder: Reminder, today: LocalDate): String {
        val date = reminder.next.toLocalDate()
        val day = when (date) {
            today -> "Hoy"
            today.plusDays(1) -> "Mañana"
            else -> dayName(date, short = date.month == today.month && date.year == today.year)
        }
        return "$day a las ${time.format(reminder.next)}" + if (reminder.weekly) ", y cada semana" else ""
    }

    /** «Lunes 28 de diciembre». */
    fun dayName(date: LocalDate, short: Boolean = false): String =
        (if (short) weekday else weekdayMonth).format(date).replaceFirstChar { it.titlecase(FormatUtils.mexicanLocale) }

    /** «Ana», «Ana y Luis», «Ana, Luis y Diego». */
    fun names(people: List<String>): String = if (people.size < 2) people.firstOrNull().orEmpty() else people.dropLast(1).joinToString(", ") + " y " + people.last()

    /** El mensaje listo para mandarse. Sin montos si la app los oculta. */
    fun message(notice: ReminderNotice, hideAmounts: Boolean = false, zone: ZoneId = ZoneId.systemDefault()): String {
        val purchase = notice.purchase
        val several = notice.debts.size > 1
        val hello = "Hola, ${if (several) "les" else "te"} recuerdo "
        val date = longDay.format(Instant.ofEpochMilli(purchase.date).atZone(zone))
        val what = if (purchase.isInstallment) "la mensualidad de ${purchase.description}." else "lo de ${purchase.description} del $date."
        if (hideAmounts || notice.debts.isEmpty()) return hello + what
        fun money(value: Double) = FormatUtils.formatCurrency(value)
        val debt = notice.debts.first()
        return hello + what + when {
            several -> notice.debts.joinToString(", ", " ", ".") { "${it.name}: ${money(it.amount)}" }
            purchase.isInstallment && debt.upToDate -> " La próxima es de ${money(debt.amount)}."
            purchase.isInstallment -> " Te tocan ${money(debt.amount)} este mes."
            MoneyMath.toMinor(debt.amount) < MoneyMath.toMinor(debt.share) -> " Te faltan ${money(debt.amount)} de los ${money(debt.share)} que te tocan."
            else -> " Te tocan ${money(debt.amount)}."
        }
    }

    fun longDay(timestamp: Long, zone: ZoneId = ZoneId.systemDefault()): String = longDay.format(Instant.ofEpochMilli(timestamp).atZone(zone))

    private fun pattern(value: String) = DateTimeFormatter.ofPattern(value, FormatUtils.mexicanLocale)
    private val dayMonth = pattern("d MMM")
    private val longDay = pattern("d 'de' MMMM")
    private val weekday = pattern("EEEE d")
    private val weekdayMonth = pattern("EEEE d 'de' MMMM")
    private val time = pattern("HH:mm")
}

internal fun localNow(now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): LocalDateTime =
    Instant.ofEpochMilli(now).atZone(zone).toLocalDateTime()
