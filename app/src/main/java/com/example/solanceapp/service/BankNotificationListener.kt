package com.example.solanceapp.service

import android.app.Notification
import android.Manifest
import android.app.PendingIntent
import android.content.pm.PackageManager
import android.content.Intent
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.solanceapp.data.model.DetectedTransaction
import com.example.solanceapp.data.model.BankApps
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.R
import com.example.solanceapp.notification.NotificationHelper
import com.example.solanceapp.utils.BankPurchaseParser
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import java.util.Locale

/**
 * Parser universal de notificaciones bancarias.
 * Detecta compras de CUALQUIER banco usando heurísticas genéricas.
 */
@AndroidEntryPoint
class BankNotificationListener : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Inject lateinit var preferencesRepository: UserPreferencesRepository
    private val notificationIds = java.util.concurrent.atomic.AtomicInteger((System.currentTimeMillis() % Int.MAX_VALUE).toInt())
    private val TAG = "BankNotificationListener"

    // Deduplicación: guardar hash de transacciones recientes (monto+dígitos+descripción)
    private val recentTransactionHashes = LinkedHashMap<String, Long>(20, 0.75f, true)
    private val DEDUP_WINDOW_MS = 30 * 1000L

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "Service created")
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d(TAG, "Notification listener connected - Universal mode")
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.d(TAG, "Notification listener disconnected")
        serviceScope.launch {
            if (preferencesRepository.bankNotificationsEnabled.first()) {
                requestRebind(android.content.ComponentName(this@BankNotificationListener, BankNotificationListener::class.java))
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        serviceScope.launch {
            try {
                // Verificar si la característica está habilitada
                val isEnabled = preferencesRepository.bankNotificationsEnabled.first()
                if (!isEnabled) {
                    return@launch
                }

                // Obtener nombre de la app
                val pm = packageManager
                val appName = try {
                    pm.getApplicationLabel(pm.getApplicationInfo(sbn.packageName, 0)).toString()
                } catch (e: Exception) {
                    ""
                }

                // Verificar si parece ser una app bancaria
                if (!BankApps.isBankApp(sbn.packageName, appName)) {
                    return@launch
                }

                val bankName = BankApps.extractBankName(sbn.packageName, appName)
                Log.d(TAG, "Notification received from a financial app")

                val notification = sbn.notification
                val extras = notification.extras
                val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
                val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
                val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
                val lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.map { it.toString() }.orEmpty()
                // Inbox lines are separate purchases; never merge their amounts and card endings.
                for (parsed in BankPurchaseParser.parseNotification(title, text, bigText, lines)) {
                    val transaction = DetectedTransaction(parsed.amount, parsed.merchant, parsed.cardLastDigits,
                        sbn.postTime, bankName, parsed.currencyCode, notificationId = notificationIds.incrementAndGet())
                    if (!isDuplicate(transaction, sbn.key)) showAddTransactionNotification(transaction)
                }

            } catch (e: Exception) {
                Log.e(TAG, "Error processing notification", e)
            }
        }
    }

    private fun isDuplicate(transaction: DetectedTransaction, notificationKey: String): Boolean {
        return synchronized(recentTransactionHashes) {
            val now = System.currentTimeMillis()
            recentTransactionHashes.entries.removeAll { now - it.value > DEDUP_WINDOW_MS }
            val key = "${transaction.bankName}|$notificationKey|${transaction.amount}|${transaction.currencyCode}|" +
                "${transaction.cardLastDigits}|${transaction.description}"
            if (recentTransactionHashes.containsKey(key)) {
                true
            } else {
                recentTransactionHashes[key] = now
                false
            }
        }
    }

    private fun showAddTransactionNotification(transaction: DetectedTransaction) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        // Crear intent para agregar la transacción
        val addIntent = Intent(this, TransactionReceiverActivity::class.java).apply {
            action = "ADD_TRANSACTION"
            putExtra("DETECTED_TRANSACTION", transaction)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        val addPendingIntent = PendingIntent.getActivity(
            this,
            transaction.notificationId,
            addIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Crear intent para ignorar
        val dismissIntent = Intent(this, NotificationDismissReceiver::class.java).apply {
            putExtra("NOTIFICATION_ID", transaction.notificationId)
        }

        val dismissPendingIntent = PendingIntent.getBroadcast(
            this,
            transaction.notificationId + 1000,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Construir notificación
        val cardInfo = if (transaction.cardLastDigits != null) {
            " • *${transaction.cardLastDigits}"
        } else {
            ""
        }

        val notification = NotificationCompat.Builder(this, NotificationHelper.CHANNEL_DETECTED_TRANSACTIONS)
            .setSmallIcon(R.drawable.ic_stat_solance)
            .setContentTitle("Nueva compra detectada")
            .setContentIntent(addPendingIntent)
            .setContentText("${formatCurrency(transaction.amount, transaction.currencyCode)} en ${transaction.description}")
            .setStyle(NotificationCompat.BigTextStyle()
                .bigText("${formatCurrency(transaction.amount, transaction.currencyCode)} en ${transaction.description}$cardInfo\n\n${transaction.bankName}"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setAutoCancel(true)
            .addAction(
                android.R.drawable.ic_input_add,
                "Agregar",
                addPendingIntent
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Ignorar",
                dismissPendingIntent
            )
            .build()

        NotificationManagerCompat.from(this)
            .notify(transaction.notificationId, notification)
    }

    private fun formatCurrency(amount: Double, currencyCode: String): String {
        return String.format(Locale.forLanguageTag("es-MX"), "$%,.2f %s", amount, currencyCode)
    }
}
