package com.example.solanceapp.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.solanceapp.data.repository.FinanceRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class NotificationReceiver : BroadcastReceiver() {

    @Inject lateinit var notificationHelper: NotificationHelper
    @Inject lateinit var repository: FinanceRepository
    
    override fun onReceive(context: Context, intent: Intent) {
        val cardId = intent.getLongExtra(NotificationHelper.EXTRA_CARD_ID, -1)
        val notificationType = intent.getStringExtra(NotificationHelper.EXTRA_NOTIFICATION_TYPE) ?: return
        
        if (cardId == -1L) return
        
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                repository.getCardById(cardId).firstOrNull()?.let { card ->
                    if (card.notificationsEnabled) {
                        // Primero se programa el siguiente aviso: un fallo al mostrar este
                        // no debe dejar a la tarjeta sin recordatorios.
                        notificationHelper.scheduleNotification(card)
                        notificationHelper.showReminder(
                            card,
                            notificationType,
                            repository.calculateCardFinancialSnapshot(card.id),
                        )
                    }
                }
            } catch (e: Exception) {
                Log.e("NotificationReceiver", "No fue posible mostrar el recordatorio", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
