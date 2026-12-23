package com.example.solanceapp.notification

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.Color
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.solanceapp.R
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.DetectedPurchase
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.repository.SavedPurchase
import com.example.solanceapp.navigation.AppLink
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.categoryVivid
import com.example.solanceapp.ui.components.categoryIcon
import com.example.solanceapp.utils.BudgetStatus
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.utils.PriceRise
import com.example.solanceapp.utils.WaiverProgress
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Avisos sobre compras, suscripciones y presupuestos. Los de corte y pago viven en NotificationHelper. */
@Singleton
class PurchaseNotifier @Inject constructor(
    @ApplicationContext private val context: Context,
    // Crea los canales al construirse.
    @Suppress("unused") private val channels: NotificationHelper,
) {
    /**
     * Compra detectada. Cerrada dice cuánto, dónde y con qué tarjeta; abierta muestra además la
     * categoría y el crédito que quedaría. [creditAfter] es null si no se sabe la tarjeta.
     */
    fun buildDetected(
        purchase: DetectedPurchase,
        card: CreditCard?,
        creditAfter: Double?,
        duplicateOf: Transaction?,
        silent: Boolean = false,
    ): Notification {
        val amount = amount(purchase.amount, purchase.currencyCode)
        val cardLine = when {
            card != null -> "${card.cardNickname} ··${card.lastFourDigits}"
            purchase.cardLastDigits != null -> "${purchase.bankName} ··${purchase.cardLastDigits}"
            else -> purchase.bankName
        }
        val installments = purchase.installmentMonths.takeIf { it > 0 }?.let { "$it MSI" }
        val hint = when {
            duplicateOf != null -> "Ya tienes una compra igual de ese día. Revísala antes de guardar."
            !purchase.isMxn -> "Está en ${purchase.currencyCode}. Revísala para escribir el monto en pesos."
            card == null -> "Elige con qué tarjeta pagaste."
            creditAfter != null && creditAfter >= 0 -> "Te quedarían ${FormatUtils.formatCurrency(creditAfter)} de crédito"
            creditAfter != null -> "Rebasa tu límite por ${FormatUtils.formatCurrency(-creditAfter)}"
            else -> null
        }
        val badge = NotificationArt.merchant(purchase.merchant, purchase.category)
        val expanded = RemoteViews(context.packageName, R.layout.notification_purchase).apply {
            setImageViewBitmap(R.id.badge, badge)
            setTextViewText(R.id.merchant, purchase.merchant)
            setTextViewText(R.id.category, listOfNotNull(purchase.category, installments).joinToString(" · "))
            setTextViewText(R.id.amount, amount)
            if (card != null) setImageViewBitmap(R.id.card, NotificationArt.card(card.customGradientId))
            setViewVisibility(R.id.card, if (card != null) View.VISIBLE else View.GONE)
            setTextViewText(R.id.card_name, cardLine)
            setTextViewText(R.id.hint, hint.orEmpty())
            setViewVisibility(R.id.hint, if (hint != null) View.VISIBLE else View.GONE)
        }
        // La compra de ejemplo no existe: lleva a la lista y no a un formulario vacío.
        val open = if (purchase.id == SAMPLE_ID) AppLink.pendingIntent(context, AppLink.INBOX)
        else AppLink.pendingIntent(context, AppLink.REVIEW_PURCHASE, purchase.id)
        return base(NotificationHelper.CHANNEL_DETECTED_TRANSACTIONS)
            .setContentTitle("$amount en ${purchase.merchant}")
            .setContentText(listOfNotNull(cardLine, installments, purchase.category).joinToString(" · "))
            .setLargeIcon(badge)
            .setColor(NotificationArt.cardColor(card?.customGradientId))
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomBigContentView(expanded)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setWhen(purchase.postedAt).setShowWhen(true)
            // Al completarse con otro aviso no vuelve a sonar.
            .setOnlyAlertOnce(true)
            .setSilent(silent)
            .setContentIntent(open)
            .hiddenOnLockScreen("Compra por revisar", "Desbloquea para ver el detalle")
            .apply {
                // Guardar de un toque solo si no queda nada que decidir.
                if (purchase.isReadyToSave && card != null && duplicateOf == null) {
                    addAction(action("Guardar", PurchaseActionReceiver.SAVE, purchase.id, secure = true))
                }
                addAction(NotificationCompat.Action.Builder(0, "Revisar", open).build())
                addAction(action("Descartar", PurchaseActionReceiver.DISMISS, purchase.id, secure = true))
            }
            .build()
    }

    fun showDetected(purchase: DetectedPurchase, card: CreditCard?, creditAfter: Double?, duplicateOf: Transaction?, silent: Boolean = false) =
        notify(TAG_PURCHASE, purchase.id.toInt(), buildDetected(purchase, card, creditAfter, duplicateOf, silent))

    /** El cargo de una suscripción que llegó más caro. Ocupa el lugar del aviso de esa compra. */
    fun buildPriceRise(purchase: DetectedPurchase, card: CreditCard?, rise: PriceRise, silent: Boolean = false, hideAmounts: Boolean = false): Notification =
        base(NotificationHelper.CHANNEL_DETECTED_TRANSACTIONS)
            .setContentTitle("${rise.expense.description} ${rise.change}")
            .setContentText(if (hideAmounts) "Abre la app para ver el precio nuevo." else "Tu cobro pasó de ${FormatUtils.formatCurrency(rise.expense.amount)} a ${FormatUtils.formatCurrency(rise.newAmount)}")
            .setLargeIcon(NotificationArt.merchant(purchase.merchant, purchase.category))
            .setColor(NotificationArt.cardColor(card?.customGradientId))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setWhen(purchase.postedAt).setShowWhen(true).setOnlyAlertOnce(true).setSilent(silent)
            .setContentIntent(AppLink.pendingIntent(context, AppLink.SUBSCRIPTIONS))
            .hiddenOnLockScreen("Subió una suscripción", "Desbloquea para ver el detalle")
            .apply {
                if (purchase.isReadyToSave && card != null) addAction(action("Guardar y actualizar", PurchaseActionReceiver.ACCEPT_PRICE, purchase.id, secure = true))
                addAction(NotificationCompat.Action.Builder(0, "Revisar", AppLink.pendingIntent(context, AppLink.REVIEW_PURCHASE, purchase.id)).build())
                addAction(action("Descartar", PurchaseActionReceiver.DISMISS, purchase.id, secure = true))
            }
            .build()

    fun showPriceRise(purchase: DetectedPurchase, card: CreditCard?, rise: PriceRise, silent: Boolean, hideAmounts: Boolean) =
        notify(TAG_PURCHASE, purchase.id.toInt(), buildPriceRise(purchase, card, rise, silent, hideAmounts))

    /** Falta gasto para no pagar la comisión de la tarjeta. */
    fun buildFee(card: CreditCard, progress: WaiverProgress, hideAmounts: Boolean): Notification {
        val until = FormatUtils.formatDayMonth(progress.deadline.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        return base(NotificationHelper.CHANNEL_PLANNING)
            .setContentTitle("Evita la comisión de ${card.cardNickname}")
            .setContentText(if (hideAmounts) "Aún te falta gasto con ella antes del $until." else "Gasta ${FormatUtils.formatCurrency(progress.missing)} más antes del $until.")
            .setLargeIcon(NotificationArt.card(card.customGradientId))
            .setColor(NotificationArt.cardColor(card.customGradientId))
            .setContentIntent(AppLink.pendingIntent(context, AppLink.CARD, card.id))
            .hiddenOnLockScreen("Aviso de una tarjeta", null)
            .build()
    }

    fun showFee(card: CreditCard, progress: WaiverProgress, hideAmounts: Boolean) = notify(TAG_FEE, card.id.toInt(), buildFee(card, progress, hideAmounts))

    fun showBackupReminder(days: Int?) = notify(
        TAG_BACKUP, 0,
        base(NotificationHelper.CHANNEL_PLANNING)
            .setContentTitle(if (days == null) "Aún no tienes un respaldo" else "Tu respaldo tiene $days días")
            .setContentText("Si pierdes o cambias de teléfono, es lo que te devuelve tus datos.")
            .setContentIntent(AppLink.pendingIntent(context, AppLink.SETTINGS))
            .build(),
    )

    fun showDetectionLost() = notify(
        TAG_DETECTION, 0,
        base(NotificationHelper.CHANNEL_PLANNING)
            .setContentTitle("Ya no se detectan tus compras")
            .setContentText("Android quitó el permiso para leer avisos. Toca para volver a darlo.")
            .setContentIntent(AppLink.pendingIntent(context, AppLink.SETTINGS))
            .build(),
    )

    /** Confirmación breve tras Guardar, con salida para arrepentirse. */
    fun buildSaved(detectedId: Long, saved: SavedPurchase, creditLeft: Double?, hideAmounts: Boolean = false): Notification =
        base(NotificationHelper.CHANNEL_CONFIRMATIONS)
            .setContentTitle("Compra guardada")
            .setContentText(
                if (hideAmounts) "${saved.transaction.description}, con ${saved.card.cardNickname}."
                else "${FormatUtils.formatCurrency(saved.transaction.amount)} en ${saved.transaction.description}." + when {
                    creditLeft == null -> ""
                    creditLeft >= 0 -> " Te quedan ${FormatUtils.formatCurrency(creditLeft)}."
                    else -> " Rebasaste tu límite."
                }
            )
            .setLargeIcon(NotificationArt.badge(Color(0xFF0B7A3E), SolIcons.Check))
            .setColor(NotificationArt.cardColor(saved.card.customGradientId))
            .setSilent(true)
            .setTimeoutAfter(CONFIRMATION_MILLIS)
            .setContentIntent(AppLink.pendingIntent(context, AppLink.TRANSACTION, saved.transaction.id, saved.card.id))
            .hiddenOnLockScreen("Compra guardada", null)
            .addAction(action("Deshacer", PurchaseActionReceiver.UNDO, detectedId, secure = true))
            .build()

    fun showSaved(detectedId: Long, saved: SavedPurchase, creditLeft: Double?, hideAmounts: Boolean) =
        notify(TAG_SAVED, detectedId.toInt(), buildSaved(detectedId, saved, creditLeft, hideAmounts))

    fun isShowing(detectedId: Long): Boolean = NotificationManagerCompat.from(context).activeNotifications
        .any { it.tag == TAG_PURCHASE && it.id == detectedId.toInt() }

    fun cancelPurchase(detectedId: Long) = NotificationManagerCompat.from(context).cancel(TAG_PURCHASE, detectedId.toInt())

    fun cancelSaved(detectedId: Long) = NotificationManagerCompat.from(context).cancel(TAG_SAVED, detectedId.toInt())

    /** Cargo recurrente que se registró solo. */
    fun buildRecurring(saved: SavedPurchase, hideAmounts: Boolean): Notification {
        val card = "${saved.card.cardNickname} ··${saved.card.lastFourDigits}"
        return base(NotificationHelper.CHANNEL_PLANNING)
            .setContentTitle("Se registró ${saved.transaction.description}")
            .setContentText(if (hideAmounts) "En $card" else "${FormatUtils.formatCurrency(saved.transaction.amount)} en $card")
            .setLargeIcon(NotificationArt.merchant(saved.transaction.description, saved.transaction.category))
            .setColor(NotificationArt.cardColor(saved.card.customGradientId))
            .setContentIntent(AppLink.pendingIntent(context, AppLink.TRANSACTION, saved.transaction.id, saved.card.id))
            .hiddenOnLockScreen("Se registró una suscripción", null)
            .build()
    }

    fun showRecurring(saved: SavedPurchase, hideAmounts: Boolean) = notify(TAG_RECURRING, saved.transaction.id.toInt(), buildRecurring(saved, hideAmounts))

    fun buildBudget(status: BudgetStatus, hideAmounts: Boolean = false): Notification {
        val percent = (status.progress * 100).toInt()
        return base(NotificationHelper.CHANNEL_PLANNING)
            .setContentTitle(if (status.level >= 100) "Llegaste al tope de ${status.category}" else "Vas en $percent% de ${status.category}")
            .setContentText(
                if (hideAmounts) {
                    "Abre la app para ver cuánto llevas este mes."
                } else if (MoneyMath.toMinor(status.remaining) > 0) {
                    "Te quedan ${FormatUtils.formatCurrency(status.remaining)} de ${FormatUtils.formatCurrency(status.limit)} este mes."
                } else {
                    "Llevas ${FormatUtils.formatCurrency(status.spent)} de ${FormatUtils.formatCurrency(status.limit)} este mes."
                }
            )
            .setLargeIcon(NotificationArt.badge(categoryVivid(status.category), categoryIcon(status.category)))
            .setProgress(100, percent.coerceAtMost(100), false)
            .setColor(if (status.level >= 100) 0xFFC4233F.toInt() else 0xFF935900.toInt())
            .setContentIntent(AppLink.pendingIntent(context, AppLink.BUDGETS))
            .hiddenOnLockScreen("Aviso de presupuesto", null)
            .build()
    }

    fun showBudget(status: BudgetStatus, hideAmounts: Boolean) = notify(TAG_BUDGET, status.category.hashCode(), buildBudget(status, hideAmounts))

    /** Compra inventada para ver cómo lucen los avisos. No guarda nada. */
    fun showSample(card: CreditCard?) {
        val sample = DetectedPurchase(id = SAMPLE_ID, amount = 89.0, merchant = "Starbucks", category = "Comida y Bebidas",
            cardLastDigits = card?.lastFourDigits ?: "1234", cardId = card?.id, bankName = card?.bankType?.getDisplayName() ?: "Tu banco",
            postedAt = System.currentTimeMillis())
        showDetected(sample, card, card?.let { it.creditLimit - sample.amount }, null)
    }

    fun canNotify(): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled() && hasPermission()

    private fun hasPermission() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun base(channel: String) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_stat_solance).setAutoCancel(true)

    /** Con la pantalla bloqueada se avisa que hay algo, pero no cuánto ni dónde. */
    private fun NotificationCompat.Builder.hiddenOnLockScreen(title: String, text: String?) =
        setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(
            NotificationCompat.Builder(context, NotificationHelper.CHANNEL_DETECTED_TRANSACTIONS)
                .setSmallIcon(R.drawable.ic_stat_solance).setContentTitle(title).setContentText(text).build()
        )

    /** [secure] pide desbloquear el teléfono antes de cambiar datos (Android 12 en adelante). */
    private fun action(label: String, command: String, id: Long, secure: Boolean = false): NotificationCompat.Action {
        val intent = Intent(context, PurchaseActionReceiver::class.java).setAction(command)
            .setData(android.net.Uri.parse("solance://purchase/$id")).putExtra(PurchaseActionReceiver.EXTRA_ID, id)
        val pending = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Action.Builder(0, label, pending).setAuthenticationRequired(secure).setShowsUserInterface(false).build()
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun notify(tag: String, id: Int, notification: Notification) {
        if (hasPermission()) NotificationManagerCompat.from(context).notify(tag, id, notification)
    }

    private fun amount(value: Double, currency: String) =
        FormatUtils.formatCurrency(value) + if (currency.equals("MXN", ignoreCase = true)) "" else " ${currency.uppercase()}"

    companion object {
        const val SAMPLE_ID = Int.MAX_VALUE.toLong()
        private const val TAG_PURCHASE = "purchase"
        private const val TAG_SAVED = "purchase_saved"
        private const val TAG_RECURRING = "recurring"
        private const val TAG_FEE = "fee"
        private const val TAG_BACKUP = "backup"
        private const val TAG_DETECTION = "detection"
        private const val TAG_BUDGET = "budget"
        private const val CONFIRMATION_MILLIS = 60_000L
    }
}
