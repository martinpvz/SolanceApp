package com.example.solanceapp.notification

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.data.repository.PlanningRepository
import com.example.solanceapp.service.PurchaseDetector
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** Botones de la notificación de una compra: guardar, descartar y deshacer. */
@AndroidEntryPoint
class PurchaseActionReceiver : BroadcastReceiver() {
    @Inject lateinit var planning: Lazy<PlanningRepository>
    @Inject lateinit var finance: Lazy<FinanceRepository>
    @Inject lateinit var detector: Lazy<PurchaseDetector>
    @Inject lateinit var notifier: PurchaseNotifier
    @Inject lateinit var preferences: UserPreferencesRepository

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, -1)
        val command = intent.action
        if (id <= 0) return
        if (id == PurchaseNotifier.SAMPLE_ID) return notifier.cancelPurchase(id)
        // Desde Android 12 el sistema pide desbloquear antes de llegar aquí. En los anteriores
        // no se cambia nada con el teléfono bloqueado: el aviso se queda para después.
        if (context.getSystemService(KeyguardManager::class.java).isDeviceLocked) return

        // Si algo falla, la compra sigue en Por revisar y el aviso se queda para intentarlo de nuevo.
        inBackground("completar $command") {
            when (command) {
                SAVE, ACCEPT_PRICE -> {
                    if (command == ACCEPT_PRICE) planning.get().run { detected(id)?.let { priceRise(it) }?.let { acceptPrice(it) } }
                    val saved = planning.get().savePending(id)
                    notifier.cancelPurchase(id)
                    if (saved != null) {
                        val hidden = preferences.hidesAmounts()
                        val left = if (hidden) null else finance.get().calculateCardFinancialSnapshot(saved.card.id).creditLeft
                        notifier.showSaved(id, saved, left, hidden)
                    }
                }
                DISMISS -> { planning.get().dismiss(id); notifier.cancelPurchase(id) }
                // Vuelve a preguntar: deshacer no es lo mismo que descartar.
                UNDO -> { planning.get().undo(id); notifier.cancelSaved(id); detector.get().show(id, silent = true) }
            }
        }
    }

    companion object {
        const val SAVE = "com.example.solanceapp.purchase.SAVE"
        /** Guarda la compra y sube el precio de la suscripción. */
        const val ACCEPT_PRICE = "com.example.solanceapp.purchase.ACCEPT_PRICE"
        const val DISMISS = "com.example.solanceapp.purchase.DISMISS"
        const val UNDO = "com.example.solanceapp.purchase.UNDO"
        const val EXTRA_ID = "detected_id"
    }
}
