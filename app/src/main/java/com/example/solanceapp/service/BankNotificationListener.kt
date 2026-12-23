package com.example.solanceapp.service

import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.utils.Notice
import com.example.solanceapp.utils.NoticeReader
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Escucha los avisos de bancos, carteras y SMS bancarios. Lo que lee se queda en el teléfono;
 * de los avisos de cualquier otra app no se abre el contenido.
 */
@AndroidEntryPoint
class BankNotificationListener : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Inject lateinit var preferencesRepository: UserPreferencesRepository
    /** Con Lazy: abrir la base cifrada en el hilo principal podría congelar el teléfono un instante. */
    @Inject lateinit var detector: Lazy<PurchaseDetector>

    override fun onListenerConnected() {
        super.onListenerConnected()
        // El sistema puede apagar el servicio un rato: se recuperan los avisos que siguen en
        // pantalla. Los que ya se leyeron están en la base y no se repiten.
        val recent = System.currentTimeMillis() - CATCH_UP_MILLIS
        val missed = runCatching { activeNotifications?.toList() }.getOrNull().orEmpty()
            .filter { it.postTime >= recent }.sortedBy { it.postTime }
        serviceScope.launch { missed.forEach { read(it) } }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        // Fuera de serviceScope: el sistema suele destruir el servicio justo después y se perdería.
        val component = ComponentName(this, BankNotificationListener::class.java)
        CoroutineScope(Dispatchers.Default).launch {
            try {
                if (preferencesRepository.bankNotificationsEnabled.first()) requestRebind(component)
            } catch (error: Exception) {
                Log.e("BankNotificationListener", "No se pudo reconectar", error)
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        serviceScope.launch { read(sbn) }
    }

    private suspend fun read(sbn: StatusBarNotification) {
        try {
            if (sbn.packageName == packageName || !preferencesRepository.bankNotificationsEnabled.first()) return
            val appName = runCatching {
                packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
            }.getOrDefault("")
            if (!NoticeReader.accepts(sbn.packageName, appName) || isRedundantSummary(sbn)) return

            val extras = sbn.notification.extras
            fun text(name: String) = extras.getCharSequence(name)?.toString().orEmpty()
            detector.get().process(Notice(
                packageName = sbn.packageName, appName = appName, key = sbn.key, postedAt = sbn.postTime,
                title = text(Notification.EXTRA_TITLE), text = text(Notification.EXTRA_TEXT), bigText = text(Notification.EXTRA_BIG_TEXT),
                lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.map { it.toString() }.orEmpty(),
            ))
        } catch (error: Exception) {
            Log.e("BankNotificationListener", "No se pudo leer un aviso", error)
        }
    }

    /** El resumen de un grupo repite lo que ya dicen los avisos que contiene. */
    private fun isRedundantSummary(sbn: StatusBarNotification): Boolean =
        sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0 &&
            runCatching { activeNotifications?.any { it.key != sbn.key && it.groupKey == sbn.groupKey } }.getOrNull() == true

    private companion object {
        const val CATCH_UP_MILLIS = 6 * 60 * 60 * 1000L
    }
}
