package com.example.solanceapp

import android.app.Application
import android.util.Log
import com.example.solanceapp.data.database.AppDatabase
import com.example.solanceapp.data.export.BackupSchedule
import com.example.solanceapp.data.rates.DollarUpdater
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.notification.PlanningScheduler
import com.example.solanceapp.notification.ReminderScheduler
import com.example.solanceapp.widget.WidgetUpdater
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Clase Application personalizada para Hilt.
 * 
 * Esta clase es el punto de entrada para Hilt, que gestiona
 * automáticamente la inyección de dependencias en toda la aplicación.
 */
@HiltAndroidApp
class SolanceApplication : Application() {

    @Inject lateinit var database: Lazy<AppDatabase>
    @Inject lateinit var planning: Lazy<PlanningScheduler>
    @Inject lateinit var reminders: Lazy<ReminderScheduler>
    @Inject lateinit var widget: Lazy<WidgetUpdater>
    @Inject lateinit var dollar: Lazy<DollarUpdater>
    @Inject lateinit var preferences: UserPreferencesRepository
    @Inject lateinit var backup: BackupSchedule

    override fun onCreate() {
        super.onCreate()
        // Abrir SQLCipher y el almacén de claves tarda; se adelanta fuera del hilo principal
        // para que la primera pantalla no espere. Si falla, quien use la base verá el error.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { database.get() }
                .onFailure { Log.e("SolanceApplication", "No fue posible preparar la base de datos", it); return@launch }
            val scheduler = planning.get()
            launchSafely("programar los gastos recurrentes") { scheduler.schedule(); scheduler.processDue() }
            keepWatching("vigilar los presupuestos") { scheduler.watchBudgets() }
            keepWatching("programar los recordatorios de compras") { reminders.get().watch() }
            keepWatching("retirar recordatorios atendidos") { reminders.get().clearOutdated() }
            keepWatching("actualizar el widget") { widget.get().watch() }
            launchSafely("programar el respaldo automático") { if (preferences.autoBackupFlow.first().folder != null) backup.start() }
            keepWatching("consultar el dólar") { dollar.get().watch() }
            keepWatching("retirar avisos revisados") { scheduler.clearReviewed() }
        }
    }

    private fun CoroutineScope.launchSafely(task: String, block: suspend () -> Unit) = launch { attempt(task, block) }

    /** Vigila mientras la app viva: un tropiezo se reintenta, cada vez con más espera, en lugar de apagarlo. */
    private fun CoroutineScope.keepWatching(task: String, block: suspend () -> Unit) = launch {
        var wait = 2_000L
        while (!attempt(task, block)) {
            delay(wait)
            wait = (wait * 2).coerceAtMost(15 * 60_000L)
        }
    }

    private suspend fun attempt(task: String, block: suspend () -> Unit): Boolean = try {
        block()
        true
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        Log.e("SolanceApplication", "No fue posible $task", error)
        false
    }
}
