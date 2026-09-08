package com.example.solanceapp.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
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
                        val currentDay = when (notificationType) {
                            NotificationHelper.NOTIFICATION_TYPE_CUTOFF -> card.cutoffDay
                            NotificationHelper.NOTIFICATION_TYPE_PAYMENT -> card.paymentDueDay
                            else -> return@let
                        }
                        notificationHelper.showNotification(
                            card.id,
                            card.cardNickname,
                            notificationType,
                            currentDay,
                        )
                        notificationHelper.scheduleNotification(card)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
