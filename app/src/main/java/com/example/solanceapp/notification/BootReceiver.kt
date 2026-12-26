package com.example.solanceapp.notification

import kotlinx.coroutines.CancellationException
import android.util.Log
import kotlinx.coroutines.flow.first
import com.example.solanceapp.utils.NotificationAccess
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.solanceapp.data.dao.CreditCardDao
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

class BootReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface BootReceiverEntryPoint {
        fun creditCardDao(): CreditCardDao
        fun planningAlarm(): PlanningScheduler
        fun reminders(): ReminderScheduler
        fun preferences(): UserPreferencesRepository
        fun notifier(): PurchaseNotifier
        fun access(): NotificationAccess
    }

    private companion object {
        /** Todo lo que borra las alarmas o cambia la hora local a la que deben sonar. */
        val RESCHEDULE_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in RESCHEDULE_ACTIONS) return

        // La base cifrada se abre al pedir estos objetos: todo va fuera del hilo principal.
        inBackground("reprogramar los recordatorios") {
            val entry = EntryPointAccessors.fromApplication(context.applicationContext, BootReceiverEntryPoint::class.java)
            if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) entry.checkDetection()
            entry.planningAlarm().schedule()
            entry.deliverReminders()
            val notificationHelper = NotificationHelper(context.applicationContext)
            entry.creditCardDao().getAllCardsOnce().filter { it.notificationsEnabled }
                .forEach { notificationHelper.scheduleNotification(it) }
        }
    }

    /** Los que tocaban con el teléfono apagado suenan ahora. Si falla, las fechas de corte y de pago siguen. */
    private suspend fun BootReceiverEntryPoint.deliverReminders() {
        try {
            reminders().deliver()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.e("BootReceiver", "No fue posible mostrar los recordatorios de compras", error)
        }
    }

    /** Actualizar puede quitar el permiso o dejar el servicio sin conectar. Si falla, los recordatorios siguen. */
    private suspend fun BootReceiverEntryPoint.checkDetection() {
        try {
            if (!preferences().bankNotificationsEnabled.first()) return
            if (access().granted()) access().reconnect() else notifier().showDetectionLost()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.e("BootReceiver", "No fue posible revisar la detección", error)
        }
    }
}
