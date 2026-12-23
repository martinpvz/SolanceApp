package com.example.solanceapp.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceRepository
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.firstOrNull
import javax.inject.Inject

@AndroidEntryPoint
class NotificationReceiver : BroadcastReceiver() {

    @Inject lateinit var notificationHelper: NotificationHelper
    @Inject lateinit var repository: Lazy<FinanceRepository>
    @Inject lateinit var preferences: UserPreferencesRepository

    override fun onReceive(context: Context, intent: Intent) {
        val cardId = intent.getLongExtra(NotificationHelper.EXTRA_CARD_ID, -1)
        val type = intent.getStringExtra(NotificationHelper.EXTRA_NOTIFICATION_TYPE) ?: return
        if (cardId == -1L) return

        inBackground("mostrar el recordatorio") {
            val finance = repository.get()
            val card = finance.getCardById(cardId).firstOrNull()?.takeIf { it.notificationsEnabled } ?: return@inBackground
            // Primero se programa el siguiente aviso: un fallo al mostrar este
            // no debe dejar a la tarjeta sin recordatorios.
            notificationHelper.scheduleNotification(card)
            val wanted = if (type == NotificationHelper.NOTIFICATION_TYPE_CUTOFF) card.notifyBeforeCutoff else card.notifyBeforePayment
            if (wanted) notificationHelper.showReminder(card, type, finance.calculateCardFinancialSnapshot(card.id), preferences.hidesAmounts())
        }
    }
}
