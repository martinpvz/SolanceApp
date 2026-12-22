package com.example.solanceapp.service

import android.os.Bundle
import androidx.activity.ComponentActivity
import com.example.solanceapp.MainActivity
import com.example.solanceapp.data.model.DetectedTransaction

/**
 * Activity transparente que recibe la acción de agregar transacción
 * y redirige a MainActivity con los datos
 */
class TransactionReceiverActivity : ComponentActivity() {
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val detectedTransaction = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra("DETECTED_TRANSACTION", DetectedTransaction::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra<DetectedTransaction>("DETECTED_TRANSACTION")
        }
        
        if (detectedTransaction != null) {
            // Los botones de acción no cierran la notificación por sí solos.
            androidx.core.app.NotificationManagerCompat.from(this).cancel(detectedTransaction.notificationId)
            // Redirigir a MainActivity con los datos
            val mainIntent = android.content.Intent(this, MainActivity::class.java).apply {
                action = "ADD_DETECTED_TRANSACTION"
                putExtra("DETECTED_TRANSACTION", detectedTransaction)
                flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
            startActivity(mainIntent)
        }
        
        finish()
    }
}
