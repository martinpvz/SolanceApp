package com.example.solanceapp.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.data.repository.PlanningRepository
import com.example.solanceapp.service.PurchaseDetector
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Botones de la notificación de una compra: guardar, descartar y deshacer. */
@AndroidEntryPoint
class PurchaseActionReceiver : BroadcastReceiver() {
    @Inject lateinit var planning: PlanningRepository
    @Inject lateinit var finance: FinanceRepository
    @Inject lateinit var notifier: PurchaseNotifier
    @Inject lateinit var detector: PurchaseDetector

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, -1)
        val command = intent.action
        if (id <= 0) return
        if (id == PurchaseNotifier.SAMPLE_ID) return notifier.cancelPurchase(id)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (command) {
                    SAVE -> {
                        val saved = planning.savePending(id)
                        notifier.cancelPurchase(id)
                        if (saved != null) notifier.showSaved(id, saved, finance.calculateCardFinancialSnapshot(saved.card.id).creditLeft)
                    }
                    DISMISS -> { planning.dismiss(id); notifier.cancelPurchase(id) }
                    // Vuelve a preguntar: deshacer no es lo mismo que descartar.
                    UNDO -> { planning.undo(id); notifier.cancelSaved(id); detector.show(id) }
                }
            } catch (error: Exception) {
                // La compra sigue en Por revisar; el aviso se queda para intentarlo de nuevo.
                Log.e("PurchaseActionReceiver", "No se completó $command", error)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val SAVE = "com.example.solanceapp.purchase.SAVE"
        const val DISMISS = "com.example.solanceapp.purchase.DISMISS"
        const val UNDO = "com.example.solanceapp.purchase.UNDO"
        const val EXTRA_ID = "detected_id"
    }
}
