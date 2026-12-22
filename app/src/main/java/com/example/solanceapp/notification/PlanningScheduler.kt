package com.example.solanceapp.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.solanceapp.data.model.DetectedPurchase
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.data.repository.PlanningRepository
import com.example.solanceapp.service.PurchaseDetector
import com.example.solanceapp.utils.BudgetCalculator
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Mantiene al día los cargos recurrentes y los avisos de presupuesto. */
@Singleton
class PlanningScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val planning: PlanningRepository,
    private val finance: FinanceRepository,
    private val notifier: PurchaseNotifier,
    private val detector: PurchaseDetector,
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
        result.toReview.forEach { detector.show(it.id) }
    }

    /** Avisa una sola vez por umbral y por mes, en cuanto una compra lo cruza. */
    suspend fun watchBudgets() = combine(planning.budgets, finance.getAllTransactions(), ::Pair).collect { (budgets, transactions) ->
        if (budgets.isEmpty()) return@collect
        BudgetCalculator.pendingAlerts(budgets, BudgetCalculator.statuses(budgets, transactions)).forEach { status ->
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
    @Inject lateinit var scheduler: PlanningScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                scheduler.processDue()
            } catch (error: Exception) {
                Log.e("PlanningReceiver", "No se procesaron los gastos recurrentes", error)
            } finally {
                pending.finish()
            }
        }
    }
}
