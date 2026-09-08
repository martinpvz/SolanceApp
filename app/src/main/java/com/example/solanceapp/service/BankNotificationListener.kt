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
import com.example.solanceapp.R
import com.example.solanceapp.data.model.DetectedTransaction
import com.example.solanceapp.data.model.BankApps
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.notification.NotificationHelper
import com.example.solanceapp.utils.BankAmountParser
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
    private val TAG = "BankNotificationListener"

    // Deduplicación: guardar hash de transacciones recientes (monto+dígitos+descripción)
    private val recentTransactionHashes = LinkedHashMap<String, Long>(20, 0.75f, true)
    private val DEDUP_WINDOW_MS = 30 * 1000L

    // === REGEX PATTERNS ===
    
    private val cardRegexes = listOf(
        Regex("""\*+(\d{4})"""),
        Regex("""x{2,}(\d{4})""", RegexOption.IGNORE_CASE),
        Regex("""(?:terminaci[oó]n|ending|últimos\s+dígitos?|last\s+digits?)\s*(?:n[uú]mero\s*)?(\d{4})""", RegexOption.IGNORE_CASE),
        Regex("""(?:card|tarjeta)\s*[*x]+(\d{4})""", RegexOption.IGNORE_CASE)
    )

    // Keywords universales de compra (español e inglés)
    private val PURCHASE_KEYWORDS = listOf(
        // Español
        "compra", "cargo", "consumo", "transacción", "transaccion", "autorización", "autorizacion",
        "aprobada", "aprobado", "gasto", "adquisición", "adquisicion",
        // Inglés
        "purchase", "transaction", "charge", "authorization", "approved", "spending", "acquisition"
    )
    
    // Keywords de exclusión (NO son compras)
    private val EXCLUDED_KEYWORDS = listOf(
        // Retiros
        "retiro", "disposición", "disposicion", "cajero", "atm", "cash", "efectivo",
        // Pagos/Abonos (pero no "pago en comercio")
        "abono", "depósito", "deposito", "deposit", "transferencia", "transfer",
        "enviaste", "recibiste", "sent", "received",
        // Rechazos/Cancelaciones
        "rechazada", "rechazado", "declinada", "declinado", "cancelada", "cancelado",
        "reversada", "devolución", "devolucion", "reembolso",
        "refund", "denied", "rejected", "failed", "unsuccessful",
        // No se excluye por mencionar saldo/disponible: muchos bancos lo agregan
        // al final de una notificación de compra válida.
    )

    // Patrones universales para extraer comercios
    private val MERCHANT_PATTERNS = listOf(
        // "en COMERCIO" o "at MERCHANT"
        Regex(
            """(?:en|at|with|con)\s+([A-Za-zÀ-ÿ0-9&().*#''\-/]{2}[A-Za-zÀ-ÿ0-9&().*#''\-/ ]*?)(?=\s+(?:tarjeta|card|terminaci[oó]n|ending|mxn|usd|pesos?|\$|\d{3,4}|el|on|fecha|date|$))""",
            RegexOption.IGNORE_CASE
        ),
        // "compra por $XXX en COMERCIO"
        Regex(
            """(?:compra|purchase|cargo|charge|consumo).*?(?:\$|mxn|usd)?[0-9.,\s]+.*?(?:en|at|with|con)\s+([A-Za-zÀ-ÿ0-9&().*#''\-/ ]{2,})""",
            RegexOption.IGNORE_CASE
        ),
        // "merchant: COMERCIO"
        Regex(
            """(?:merchant|comercio|tienda|store|establecimiento)[:\s]+([A-Za-zÀ-ÿ0-9&().*#''\-/ ]{2,})""",
            RegexOption.IGNORE_CASE
        ),
        // "$XXX en COMERCIO"
        Regex(
            """\$\s*[0-9.,]+\s+(?:en|at|with|con)?\s*([A-Za-zÀ-ÿ0-9&().*#''\-/ ]{3,})""",
            RegexOption.IGNORE_CASE
        )
    )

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

                // Extraer información de la notificación
                val notification = sbn.notification
                val extras = notification.extras
                val title = extras.getString(Notification.EXTRA_TITLE) ?: ""
                val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
                val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString() ?: text

                // Parsear con lógica universal
                val detectedTransaction = parseNotificationUniversal(
                    bankName,
                    title,
                    text,
                    bigText,
                    sbn.postTime,
                )

                if (detectedTransaction != null) {
                    if (isDuplicate(detectedTransaction)) {
                        Log.d(TAG, "Duplicate transaction notification skipped")
                        return@launch
                    }
                    Log.d(TAG, "Purchase notification detected")
                    showAddTransactionNotification(detectedTransaction)
                } else {
                    Log.d(TAG, "❌ No purchase detected in notification")
                }

            } catch (e: Exception) {
                Log.e(TAG, "Error processing notification", e)
            }
        }
    }

    /**
     * Parser universal que funciona con cualquier banco.
     * Usa heurísticas genéricas basadas en keywords y patrones comunes.
     */
    private fun parseNotificationUniversal(
        bankName: String,
        title: String,
        text: String,
        bigText: String,
        postedAt: Long,
    ): DetectedTransaction? {
        val combinedText = buildCombinedText(title, text, bigText)

        // 1. Validar que parezca una compra
        if (!isLikelyPurchase(combinedText)) {
            Log.d(TAG, "Not a purchase (keywords check failed)")
            return null
        }

        // 2. Extraer monto (OBLIGATORIO)
        val parsedAmount = BankAmountParser.parse(combinedText)
        if (parsedAmount == null) {
            Log.d(TAG, "No amount found")
            return null
        }

        // 3. Extraer descripción/comercio (OPCIONAL, con fallback)
        val description = extractMerchant(combinedText, title, text, bigText)

        // 4. Extraer últimos 4 dígitos (OPCIONAL)
        val cardDigits = extractCardDigits(combinedText)
        return DetectedTransaction(
            amount = parsedAmount.amount,
            description = description,
            cardLastDigits = cardDigits,
            timestamp = postedAt,
            bankName = bankName,
            currencyCode = parsedAmount.currencyCode,
        )
    }

    private fun buildCombinedText(vararg parts: String): String {
        return parts.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * Determina si el texto parece ser de una compra usando keywords.
     * Sistema de scoring: debe tener keyword positiva Y NO tener keywords negativas.
     */
    private fun isLikelyPurchase(text: String): Boolean {
        if (text.isBlank()) return false
        
        val normalized = text.lowercase()
        
        // Verificar keywords de exclusión PRIMERO (más importante)
        val hasExcludedKeyword = EXCLUDED_KEYWORDS.any { keyword ->
            if (keyword.contains("(?!")) {
                // Es regex, usar matching
                Regex(keyword, RegexOption.IGNORE_CASE).containsMatchIn(text)
            } else {
                normalized.contains(keyword)
            }
        }
        
        if (hasExcludedKeyword) {
            Log.d(TAG, "Has excluded keyword")
            return false
        }
        
        // Verificar keywords positivas
        val hasPurchaseKeyword = PURCHASE_KEYWORDS.any { normalized.contains(it) }
        
        if (!hasPurchaseKeyword) {
            Log.d(TAG, "No purchase keyword found")
            return false
        }
        
        Log.d(TAG, "Looks like a purchase!")
        return true
    }

    private fun extractMerchant(
        fullText: String,
        title: String,
        text: String,
        bigText: String
    ): String {
        val scopes = listOf(fullText, bigText, text, title).filter { it.isNotBlank() }

        scopes.forEach { scope ->
            MERCHANT_PATTERNS.forEach { pattern ->
                pattern.find(scope)?.let { match ->
                    val candidate = match.groupValues.getOrNull(1)
                    val cleaned = cleanMerchantName(candidate)
                    if (!cleaned.isNullOrBlank() && cleaned.length >= 3) {
                        return cleaned
                    }
                }
            }
        }

        // Fallback: usar el título o texto principal
        val fallback = when {
            title.length in 3..50 -> title
            text.length in 3..50 -> text
            else -> "Compra"
        }
        
        return cleanMerchantName(fallback) ?: "Compra"
    }

    private fun cleanMerchantName(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        
        var result = raw
            // Remover símbolos raros
            .replace(Regex("[*·]+"), " ")
            // Remover monedas
            .replace(Regex("""\b(?:MXN|USD|US\$|pesos?|m\.n\.|m.n\.)\b""", RegexOption.IGNORE_CASE), " ")
            // Remover referencias a tarjetas
            .replace(Regex("""(?:terminaci[oó]n|terminacion|ending|card|tarjeta|últimos\s+dígitos?|last\s+digits?).*""", RegexOption.IGNORE_CASE), " ")
            // Remover dígitos al final (probablemente de tarjeta)
            .replace(Regex("""\d{4}$"""), " ")
            // Remover fechas
            .replace(Regex("""\d{1,2}[/-]\d{1,2}[/-]\d{2,4}"""), " ")

        result = result
            .replace(Regex("""\s{2,}"""), " ")
            .trim { it <= ' ' || it == '-' || it == ':' || it == '.' || it == ',' }

        if (result.length < 3) {
            return null
        }

        return result
    }

    private fun extractCardDigits(text: String): String? {
        cardRegexes.forEach { regex ->
            regex.find(text)?.let { match ->
                val digits = match.groupValues.getOrNull(1)
                if (!digits.isNullOrBlank() && digits.length == 4 && digits.any { it != '0' }) {
                    return digits
                }
            }
        }
        return null
    }

    private fun isDuplicate(transaction: DetectedTransaction): Boolean {
        return synchronized(recentTransactionHashes) {
            val now = System.currentTimeMillis()
            recentTransactionHashes.entries.removeAll { now - it.value > DEDUP_WINDOW_MS }
            val key = "${transaction.amount}|${transaction.currencyCode}|" +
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
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("💡 Nueva compra detectada")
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
