package com.example.solanceapp.notification

import android.content.BroadcastReceiver
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Trabajo de un receptor fuera del hilo principal. Abrir la base cifrada tarda: quien la necesite
 * debe pedirla (con Lazy) aquí dentro y no antes.
 */
internal fun BroadcastReceiver.inBackground(task: String, block: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try {
            block()
        } catch (error: Exception) {
            Log.e("Solance", "No fue posible $task", error)
        } finally {
            pending.finish()
        }
    }
}
