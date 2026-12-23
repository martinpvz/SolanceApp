package com.example.solanceapp.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.solanceapp.data.export.AutoBackup
import com.example.solanceapp.data.model.DetectedPurchase
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.data.repository.PlanningRepository
import com.example.solanceapp.service.PurchaseDetector
import com.example.solanceapp.utils.BudgetCalculator
import com.example.solanceapp.viewmodel.HomeAlert
import com.example.solanceapp.widget.WidgetUpdater
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

/** Mantiene al día los cargos recurrentes y los avisos de presupuesto. */
@Singleton
class PlanningScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val planning: PlanningRepository,
    private val finance: FinanceRepository,
    private val notifier: PurchaseNotifier,
    private val detector: PurchaseDetector,
    private val preferences: UserPreferencesRepository,
    private val backup: AutoBackup,
    private val widget: WidgetUpdater,
) {
    /** Una vez al día basta: los cargos son por fecha, no por hora. */
    fun schedule() {
        val morning = LocalTime.of(9, 5)
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone).atTime(morning).atZone(zone)
        val next = if (today.toInstant().toEpochMilli() > System.currentTimeMillis()) today else today.plusDays(1)
        val intent = PendingIntent.getBroadcast(
            context, 0, Intent(context, PlanningReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        context.getSystemService(AlarmManager::class.java)
            .setInexactRepeating(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), AlarmManager.INTERVAL_DAY, intent)
    }

    suspend fun processDue() {
        val result = planning.processDue()
        result.registered.forEach(notifier::showRecurring)
        result.toReview.forEach { detector.show(it.id, silent = false) }
    }

    /** Lo que conviene saber una vez al día: comisiones que aún se pueden evitar y respaldos viejos. */
    suspend fun remind(today: LocalDate = LocalDate.now()) {
        val sent = preferences.notifiedAlertsFlow.first()
        HomeAlert.find(
            finance.getAllCards().first(), finance.getAllTransactions().first(), finance.getAllPayments().first(), emptyList(), emptyList(),
            preferences.dismissedAlertsFlow.first(), preferences.lastBackupFlow.first(), today,
        ).filter { it.key !in sent }.forEach { alert ->
            when (alert) {
                is HomeAlert.Fee -> { preferences.markNotified(alert.key); notifier.showFee(alert.card, alert.progress, preferences.hidesAmounts()) }
                is HomeAlert.Backup -> { preferences.markNotified(alert.key); notifier.showBackupReminder(alert.days) }
                else -> Unit
            }
        }
    }

    /** Todo lo de cada mañana. Un fallo en una parte no detiene a las demás. */
    suspend fun daily() {
        attempt("registrar los gastos recurrentes") { processDue() }
        attempt("guardar el respaldo automático") { backup.runIfDue() }
        attempt("recordar los pendientes") { remind() }
        attempt("actualizar el widget") { widget.refresh() }
    }

    private suspend fun attempt(task: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.e("PlanningScheduler", "No fue posible $task", error)
        }
    }

    /** Avisa una sola vez por umbral y por mes, en cuanto una compra lo cruza. */
    suspend fun watchBudgets() = combine(planning.budgets, finance.getAllTransactions(), finance.getAllPayments(), ::Triple).collect { (budgets, transactions, payments) ->
        if (budgets.isEmpty()) return@collect
        BudgetCalculator.pendingAlerts(budgets, BudgetCalculator.statuses(budgets, transactions, payments = payments)).forEach { status ->
            // Primero se anota: si el aviso fallara, es mejor perder uno que repetirlo sin fin.
            planning.markAlerted(status)
            notifier.showBudget(status)
        }
    }

    /** Una compra guardada o descartada dentro de la app ya no necesita su notificación. */
    suspend fun clearReviewed() {
        var previous = emptySet<Long>()
        planning.pending.collect { pending: List<DetectedPurchase> ->
            val current = pending.mapTo(HashSet()) { it.id }
            (previous - current).forEach(notifier::cancelPurchase)
            previous = current
        }
    }
}

@AndroidEntryPoint
class PlanningReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: Lazy<PlanningScheduler>

    override fun onReceive(context: Context, intent: Intent) = inBackground("hacer la revisión del día") {
        scheduler.get().daily()
    }
}
