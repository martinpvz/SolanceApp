package com.example.solanceapp.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.solanceapp.data.model.Reminder
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.utils.PaymentAllocationCalculator
import com.example.solanceapp.utils.ReminderNotice
import com.example.solanceapp.utils.Reminders
import com.example.solanceapp.utils.localNow
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** Recordatorios de compras. Hay una sola alarma: la del que sigue. */
@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val finance: FinanceRepository,
    private val notifier: PurchaseNotifier,
    private val preferences: UserPreferencesRepository,
) {
    private val delivering = Mutex()

    /** Al agregar, cambiar o borrar compras, la alarma sigue al recordatorio más próximo. */
    suspend fun watch() = finance.getTransactionsWithReminder()
        .map { purchases -> purchases.mapNotNull { Reminder.parse(it.reminder)?.nextMillis() }.minOrNull() }
        .distinctUntilChanged().collect(::schedule)

    private fun schedule(time: Long?) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(context, 0, Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        when {
            time == null -> alarms.cancel(intent)
            // Desde Android 12 la hora exacta pide un permiso aparte: ahí puede llegar un rato después.
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, intent)
            else -> alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, intent)
        }
    }

    /** Muestra lo que ya toca, también si el teléfono estaba apagado a esa hora, y programa lo que sigue. */
    suspend fun deliver(now: Long = System.currentTimeMillis()) = delivering.withLock {
        // El reloj puede despertar unos segundos antes.
        val until = localNow(now + EARLY_MILLIS)
        val due = finance.getTransactionsWithReminder().first().mapNotNull { purchase -> Reminder.parse(purchase.reminder)?.takeIf { !it.next.isAfter(until) }?.let { purchase to it } }
        val hidden = if (due.isEmpty()) false else preferences.hidesAmounts()
        due.groupBy { it.first.cardId }.forEach { (cardId, items) ->
            val card = finance.getCardById(cardId).first() ?: return@forEach
            val allocations = PaymentAllocationCalculator.allocate(finance.getTransactionsByCard(cardId).first(), finance.getPaymentsByCard(cardId).first())
            items.forEach { (purchase, reminder) ->
                val allocation = allocations[purchase.id] ?: return@forEach
                val debts = Reminders.debts(purchase, card, allocation, now)
                val done = Reminders.isDone(reminder, debts, allocation.remainingAmount)
                // Primero se anota: si el aviso fallara, es mejor perder uno que repetirlo sin fin.
                finance.setReminder(purchase.id, if (done) null else reminder.after(until))
                // A meses y al corriente, el de cada semana espera a que se cobre la siguiente.
                val nothingYet = reminder.weekly && reminder.until == Reminder.Until.PEOPLE && debts.all { it.upToDate }
                if (!done && !nothingYet) notifier.showReminder(ReminderNotice(purchase, card, debts, allocation.remainingAmount, PurchaseNotifier.owed(allocation.remainingAmount, allocation.people)), reminder, hidden)
            }
        }
        schedule(finance.getTransactionsWithReminder().first().mapNotNull { Reminder.parse(it.reminder)?.nextMillis() }.minOrNull())
    }

    /** Si la compra ya cambió de cuentas o se borró, su aviso sobra. */
    suspend fun clearOutdated() = combine(finance.getAllTransactions(), finance.getAllPayments(), ::Pair).collect { (transactions, payments) ->
        val showing = notifier.activeReminders()
        if (showing.isEmpty()) return@collect
        val purchases = transactions.associateBy { it.id }
        showing.forEach { (id, owed) ->
            val card = purchases[id]?.cardId
            val allocation = card?.let { PaymentAllocationCalculator.allocate(transactions.filter { it.cardId == card }, payments.filter { it.cardId == card })[id] }
            if (allocation == null || PurchaseNotifier.owed(allocation.remainingAmount, allocation.people) != owed) notifier.cancelReminder(id)
        }
    }

    suspend fun snooze(purchaseId: Long, fired: Reminder, now: Long = System.currentTimeMillis()) {
        val current = finance.getTransactionById(purchaseId).first() ?: return
        finance.setReminder(purchaseId, Reminder.snooze(Reminder.parse(current.reminder), fired, localNow(now)))
    }

    /** «Listo»: uno que se repetía ya no hace falta. El de una sola vez ya se había quitado. */
    suspend fun finish(purchaseId: Long, fired: Reminder) {
        if (fired.weekly) finance.setReminder(purchaseId, null)
    }

    private companion object { const val EARLY_MILLIS = 30_000L }
}

/** Suena a la hora del recordatorio y recibe los botones «Mañana» y «Listo» de su aviso. */
@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: Lazy<ReminderScheduler>
    @Inject lateinit var notifier: PurchaseNotifier

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, -1)
        val fired = Reminder.parse(intent.getStringExtra(EXTRA_REMINDER).orEmpty())
        val command = intent.action
        inBackground("mostrar un recordatorio") {
            when {
                command == null -> scheduler.get().deliver()
                id <= 0 || fired == null -> Unit
                command == SNOOZE -> { scheduler.get().snooze(id, fired); notifier.cancelReminder(id) }
                command == DONE -> { scheduler.get().finish(id, fired); notifier.cancelReminder(id) }
            }
        }
    }

    companion object {
        const val SNOOZE = "com.example.solanceapp.reminder.SNOOZE"
        const val DONE = "com.example.solanceapp.reminder.DONE"
        const val EXTRA_ID = "purchase_id"
        const val EXTRA_REMINDER = "reminder"
    }
}
