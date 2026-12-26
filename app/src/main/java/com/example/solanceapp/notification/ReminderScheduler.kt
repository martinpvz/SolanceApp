package com.example.solanceapp.notification

import android.app.AlarmManager
import android.app.KeyguardManager
import com.example.solanceapp.utils.MoneyMath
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
            val allocations = PaymentAllocationCalculator.allocate(finance.getTransactionsByCard(cardId).first(), finance.getPaymentsByCard(cardId).first(), now)
            items.forEach { (purchase, reminder) ->
                val allocation = allocations[purchase.id] ?: return@forEach
                val debts = Reminders.debts(purchase, card, allocation, now)
                val done = Reminders.isDone(reminder, debts, allocation.remainingAmount)
                // Primero se anota: si el aviso fallara, es mejor perder uno que repetirlo sin fin.
                val left = if (done) null else reminder.after(until)
                finance.setReminder(purchase.id, left)
                // A meses y al corriente, el de cada semana espera a que se cobre la siguiente.
                val nothingYet = reminder.weekly && reminder.until == Reminder.Until.PEOPLE && debts.all { it.upToDate }
                if (!done && !nothingYet) notifier.showReminder(ReminderNotice(purchase, card, debts, allocation.remainingAmount, PurchaseNotifier.owed(allocation.remainingAmount, allocation.people)), reminder, hidden, left)
            }
        }
        schedule(finance.getTransactionsWithReminder().first().mapNotNull { Reminder.parse(it.reminder)?.nextMillis() }.minOrNull())
    }

    /**
     * El aviso a la vista sigue a su compra: se retira si ya no hace falta o si el recordatorio se cambió en la
     * app, y si solo cambió cuánto falta, se corrige sin volver a sonar.
     */
    suspend fun clearOutdated() = combine(finance.getAllTransactions(), finance.getAllPayments(), ::Pair).collect {
        if (notifier.activeReminders().isNotEmpty()) delivering.withLock { refreshShown() }
    }

    /** Se lee todo de nuevo ya con el turno: mientras se esperaba pudo salir un aviso más reciente. */
    private suspend fun refreshShown() = notifier.activeReminders().forEach { (id, shown) ->
        val purchase = finance.getTransactionById(id).first()
        val card = purchase?.let { finance.getCardById(it.cardId).first() }
        val fired = shown.fired
        if (purchase == null || card == null || fired == null || Reminder.parse(purchase.reminder) != shown.left) return@forEach notifier.cancelReminder(id)
        val allocation = PaymentAllocationCalculator.allocate(finance.getTransactionsByCard(card.id).first(), finance.getPaymentsByCard(card.id).first())[id]
            ?: return@forEach notifier.cancelReminder(id) // Se eliminó entre una lectura y otra.
        val owed = PurchaseNotifier.owed(allocation.remainingAmount, allocation.people)
        if (owed == shown.owed) return@forEach
        val debts = Reminders.debts(purchase, card, allocation, System.currentTimeMillis())
        val settled = if (shown.owed < 0L) debts.all { it.upToDate } else MoneyMath.toMinor(allocation.remainingAmount) <= 0L
        if (settled) notifier.cancelReminder(id)
        else notifier.showReminder(ReminderNotice(purchase, card, debts, allocation.remainingAmount, owed), fired, preferences.hidesAmounts(), shown.left, silent = true)
    }

    /** «Mañana». Si el recordatorio ya no es el que dejó ese aviso, se cambió después en la app y no se toca. */
    suspend fun snooze(purchaseId: Long, fired: Reminder, left: Reminder?, now: Long = System.currentTimeMillis()) {
        val purchase = finance.getTransactionById(purchaseId).first() ?: return
        val current = Reminder.parse(purchase.reminder)
        if (current == left) finance.setReminder(purchaseId, Reminder.snooze(current, fired, localNow(now)))
    }

    /** «Listo»: uno que se repetía ya no hace falta. El de una sola vez ya se había quitado. */
    suspend fun finish(purchaseId: Long, left: Reminder?) {
        val purchase = finance.getTransactionById(purchaseId).first() ?: return
        if (left != null && Reminder.parse(purchase.reminder) == left) finance.setReminder(purchaseId, null)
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
        val left = Reminder.parse(intent.getStringExtra(EXTRA_LEFT).orEmpty())
        val command = intent.action
        // Desde Android 12 el sistema pide desbloquear antes de llegar aquí; en los anteriores no se cambia nada bloqueado.
        if (command != null && context.getSystemService(KeyguardManager::class.java).isDeviceLocked) return
        inBackground("mostrar un recordatorio") {
            when {
                command == null -> scheduler.get().deliver()
                id <= 0 || fired == null -> Unit
                command == SNOOZE -> { scheduler.get().snooze(id, fired, left); notifier.cancelReminder(id) }
                command == DONE -> { scheduler.get().finish(id, left); notifier.cancelReminder(id) }
            }
        }
    }

    companion object {
        const val SNOOZE = "com.example.solanceapp.reminder.SNOOZE"
        const val DONE = "com.example.solanceapp.reminder.DONE"
        const val EXTRA_ID = "purchase_id"
        const val EXTRA_REMINDER = "reminder"
        const val EXTRA_LEFT = "left"
    }
}
