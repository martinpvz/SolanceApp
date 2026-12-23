package com.example.solanceapp.navigation

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.solanceapp.MainActivity

/**
 * Destinos a los que puede llevar una notificación. Se transportan como nombre e id, nunca como
 * ruta de texto: MainActivity es pública y otra app no debe poder inventar un destino.
 */
enum class AppLink {
    CARD, PAY_CARD, TRANSACTION, REVIEW_PURCHASE, INBOX, BUDGETS, SUBSCRIPTIONS, NEW_PURCHASE, SETTINGS;

    fun route(id: Long, cardId: Long): String? = when (this) {
        CARD -> Screen.CardDetail.createRoute(id).takeIf { id > 0 }
        PAY_CARD -> Screen.AddPayment.createRoute(id).takeIf { id > 0 }
        TRANSACTION -> Screen.TransactionDetail.createRoute(cardId, id).takeIf { id > 0 && cardId > 0 }
        REVIEW_PURCHASE -> Screen.AddTransactionFromHome.createRoute(id).takeIf { id > 0 }
        INBOX -> Screen.Inbox.route
        BUDGETS -> Screen.Budgets.route
        SUBSCRIPTIONS -> Screen.Subscriptions.route
        NEW_PURCHASE -> Screen.AddTransactionFromHome.createRoute()
        SETTINGS -> Screen.Settings.route
    }

    companion object {
        private const val EXTRA_LINK = "solance.link"
        private const val EXTRA_ID = "solance.link.id"
        private const val EXTRA_CARD = "solance.link.card"

        fun routeOf(intent: Intent?): String? {
            val name = intent?.getStringExtra(EXTRA_LINK) ?: return null
            return entries.firstOrNull { it.name == name }
                ?.route(intent.getLongExtra(EXTRA_ID, 0), intent.getLongExtra(EXTRA_CARD, 0))
        }

        fun intent(context: Context, link: AppLink?, id: Long = 0, cardId: Long = 0): Intent =
            Intent(context, MainActivity::class.java).apply {
                // La acción distingue un PendingIntent de otro: los extras no cuentan.
                action = "com.example.solanceapp.OPEN.${link?.name ?: "HOME"}.$id"
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                if (link != null) {
                    putExtra(EXTRA_LINK, link.name)
                    putExtra(EXTRA_ID, id)
                    putExtra(EXTRA_CARD, cardId)
                }
            }

        fun pendingIntent(context: Context, link: AppLink?, id: Long = 0, cardId: Long = 0): PendingIntent =
            PendingIntent.getActivity(context, 0, intent(context, link, id, cardId), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
