package com.example.solanceapp.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.solanceapp.data.dao.CreditCardDao
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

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

        val entry = EntryPointAccessors.fromApplication(
            context.applicationContext,
            BootReceiverEntryPoint::class.java
        )
        val creditCardDao = entry.creditCardDao()
        entry.planningAlarm().schedule()
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val cards = creditCardDao.getAllCardsOnce()
                val notificationHelper = NotificationHelper(context)
                cards.filter { it.notificationsEnabled }
                    .forEach { notificationHelper.scheduleNotification(it) }
            } catch (e: Exception) {
                Log.e("BootReceiver", "No fue posible reprogramar recordatorios", e)
            } finally {
                pending.finish()
            }
        }
    }
}
