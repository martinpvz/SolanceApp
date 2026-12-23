package com.example.solanceapp.notification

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
            entry.planningAlarm().schedule()
            val notificationHelper = NotificationHelper(context.applicationContext)
            entry.creditCardDao().getAllCardsOnce().filter { it.notificationsEnabled }
                .forEach { notificationHelper.scheduleNotification(it) }
        }
    }
}
