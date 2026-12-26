package com.example.solanceapp.notification

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.ui.components.CardTone
import com.example.solanceapp.ui.components.RemoteArt
import com.example.solanceapp.ui.components.cardColor
import com.example.solanceapp.ui.components.purchaseIcon
import com.example.solanceapp.utils.MerchantCatalog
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
import com.example.solanceapp.utils.shareText
import com.example.solanceapp.utils.PersonBalance
import com.example.solanceapp.utils.Reminders
import com.example.solanceapp.utils.ReminderNotice
import com.example.solanceapp.data.model.Reminder
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.DetectedPurchase
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.repository.SavedPurchase
import com.example.solanceapp.navigation.AppLink
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.categoryVivid
import com.example.solanceapp.ui.components.categoryIcon
import com.example.solanceapp.utils.BudgetStatus
import com.example.solanceapp.utils.DetectedCardMatcher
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
        // Con una adicional: su terminación y quién la trae.
        val holder = DetectedCardMatcher.holder(card, purchase.cardLastDigits)
        val cardLine = when {
            card != null && holder != null -> "${card.cardNickname} ··${purchase.cardLastDigits} · $holder"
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
        val fill = noticeFill(card, purchase.merchant, purchase.category)
        val detail = listOfNotNull(card?.cardNickname ?: cardLine, installments).joinToString(" · ")
        val expanded = slab(purchase.merchant, card?.cardType, listOfNotNull(cardLine, installments).joinToString(" · "), amount,
            purchaseIcon(purchase.merchant, purchase.category), fill).apply {
            // Lo que falta decidir va solo; si todo está listo, la categoría con la que se guardará.
            val ready = duplicateOf == null && purchase.isMxn && card != null
            setTextViewText(R.id.hint, if (ready) listOfNotNull(purchase.category, hint).joinToString(" · ") else hint)
        }
        // La compra de ejemplo no existe: lleva a la lista y no a un formulario vacío.
        val open = if (purchase.id == SAMPLE_ID) AppLink.pendingIntent(context, AppLink.INBOX)
        else AppLink.pendingIntent(context, AppLink.REVIEW_PURCHASE, purchase.id)
        return base(NotificationHelper.CHANNEL_DETECTED_TRANSACTIONS)
            .setContentTitle("$amount en ${purchase.merchant}")
            .setContentText(listOfNotNull(cardLine, installments, purchase.category).joinToString(" · "))
            .setColor(NotificationArt.cardColor(card?.customGradientId))
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(row(purchase.merchant, card?.cardType, detail, amount, purchaseIcon(purchase.merchant, purchase.category), fill))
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
            .rowStyle(row("${rise.expense.description} ${rise.change}", card?.cardType,
                if (hideAmounts) "Precio nuevo" else "antes ${FormatUtils.formatCurrency(rise.expense.amount)}",
                FormatUtils.formatCurrency(rise.newAmount).takeUnless { hideAmounts },
                purchaseIcon(purchase.merchant, purchase.category), noticeFill(card, purchase.merchant, purchase.category)))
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
            .rowStyle(row("Compra guardada", saved.card.cardType,
                listOfNotNull("Rebasaste tu límite".takeIf { creditLeft != null && creditLeft < 0 }, saved.transaction.description).joinToString(" · "),
                FormatUtils.formatCurrency(saved.transaction.amount).takeUnless { hideAmounts },
                SolIcons.Check, cardColor(saved.card.customGradientId)))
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
            .rowStyle(row(saved.transaction.description, saved.card.cardType, "Se registró sola",
                FormatUtils.formatCurrency(saved.transaction.amount).takeUnless { hideAmounts },
                purchaseIcon(saved.transaction.description, saved.transaction.category), cardColor(saved.card.customGradientId)))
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

    /**
     * El recordatorio que se puso en una compra. Si alguien debe su parte, es para recordárselo a esa persona:
     * [fired] es el recordatorio que sonó, para poder posponerlo, y [left] lo que quedó puesto en la compra.
     */
    fun buildReminder(notice: ReminderNotice, fired: Reminder, hideAmounts: Boolean, left: Reminder? = null, silent: Boolean = false): Notification {
        val purchase = notice.purchase
        val card = notice.card
        val several = notice.people.size > 1
        val forPeople = notice.people.isNotEmpty()
        val title = if (forPeople) "Recuérdale${if (several) "s" else ""} a ${Reminders.names(notice.people)}" else purchase.description
        val detail = "${if (forPeople) purchase.description else card.cardNickname} · ${Reminders.longDay(purchase.date)}"
        val amount = FormatUtils.formatCurrency(notice.amount).takeUnless { hideAmounts }
        val icon = purchaseIcon(purchase.description, purchase.category)
        val fill = cardColor(card.customGradientId)
        val person = notice.people.singleOrNull()
        val open = AppLink.pendingIntent(context, AppLink.TRANSACTION, purchase.id, card.id)
        return base(NotificationHelper.CHANNEL_REMINDERS)
            .setContentTitle(title)
            .setContentText(listOfNotNull(amount, detail).joinToString(" · "))
            .setColor(NotificationArt.cardColor(card.customGradientId))
            .rowStyle(row(title, null, detail, amount, icon, fill))
            .apply {
                if (amount != null) setCustomBigContentView(slab(title, null, detail, amount, icon, fill, person).apply { setViewVisibility(R.id.hint, View.GONE) })
            }
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .hiddenOnLockScreen("Recordatorio de una compra", null)
            .setSilent(silent)
            .addExtras(android.os.Bundle().apply {
                putLong(EXTRA_OWED, notice.owed)
                putString(EXTRA_FIRED, fired.format())
                putString(EXTRA_LEFT, left?.format().orEmpty())
            })
            .apply {
                if (forPeople) {
                    // Con los montos ocultos se pasa antes por la app, que puede pedir la huella.
                    val send = if (hideAmounts) AppLink.pendingIntent(context, AppLink.SEND_REMINDER, purchase.id, card.id)
                    else PendingIntent.getActivity(context, purchase.id.toInt(), shareText(Reminders.message(notice)), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                    addAction(NotificationCompat.Action.Builder(0, if (several) "Enviarles mensaje" else "Enviarle mensaje", send).build())
                    val paid = if (person == null) open else AppLink.pendingIntent(context, AppLink.PAY_PURCHASE, purchase.id, card.id, person)
                    addAction(NotificationCompat.Action.Builder(0, if (several) "Ya pagaron" else "Ya pagó", paid).build())
                } else if (MoneyMath.toMinor(notice.remaining) > 0L) {
                    addAction(NotificationCompat.Action.Builder(0, "Pagar", AppLink.pendingIntent(context, AppLink.PAY_PURCHASE, purchase.id, card.id)).build())
                }
                addAction(reminderAction("Mañana", ReminderReceiver.SNOOZE, purchase.id, fired, left))
                if (!forPeople) addAction(reminderAction("Listo", ReminderReceiver.DONE, purchase.id, fired, left))
            }
            .build()
    }

    fun showReminder(notice: ReminderNotice, fired: Reminder, hideAmounts: Boolean, left: Reminder?, silent: Boolean = false) =
        notify(TAG_REMINDER, notice.purchase.id.toInt(), buildReminder(notice, fired, hideAmounts, left, silent))

    fun cancelReminder(purchaseId: Long) = NotificationManagerCompat.from(context).cancel(TAG_REMINDER, purchaseId.toInt())

    /** Un recordatorio a la vista: lo que se debía al avisar, el que sonó y lo que quedó puesto en la compra. */
    class ShownReminder(val owed: Long, val fired: Reminder?, val left: Reminder?)

    /** Por compra. */
    fun activeReminders(): Map<Long, ShownReminder> = NotificationManagerCompat.from(context).activeNotifications
        .filter { it.tag == TAG_REMINDER }.associate {
            val extras = it.notification.extras
            it.id.toLong() to ShownReminder(extras.getLong(EXTRA_OWED), Reminder.parse(extras.getString(EXTRA_FIRED).orEmpty()), Reminder.parse(extras.getString(EXTRA_LEFT).orEmpty()))
        }

    private fun reminderAction(label: String, command: String, id: Long, fired: Reminder, left: Reminder?): NotificationCompat.Action {
        val intent = Intent(context, ReminderReceiver::class.java).setAction(command).setData(android.net.Uri.parse("solance://reminder/$id"))
            .putExtra(ReminderReceiver.EXTRA_ID, id).putExtra(ReminderReceiver.EXTRA_REMINDER, fired.format())
            .putExtra(ReminderReceiver.EXTRA_LEFT, left?.format().orEmpty())
        val pending = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Action.Builder(0, label, pending).setAuthenticationRequired(true).setShowsUserInterface(false).build()
    }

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

    /** Color de la tarjeta; si no se sabe cuál fue, el del comercio o su categoría. */
    private fun noticeFill(card: CreditCard?, merchant: String, category: String): Color =
        card?.let { cardColor(it.customGradientId) } ?: MerchantCatalog.find(merchant)?.let { Color(it.color) } ?: categoryVivid(category)

    /** Ancho que Android deja a un aviso. Se queda corto a propósito: así nada se encoge ni se corta. */
    private val widthDp get() = (context.resources.configuration.screenWidthDp - 110).coerceIn(200, 420)

    private fun row(title: String, network: CardType?, detail: String, amount: String?, icon: ImageVector, fill: Color) =
        RemoteViews(context.packageName, R.layout.notification_row).apply {
            val art = RemoteArt(context)
            val value = amount?.let { art.amount(it, 23f, art.dp(widthDp * .4f)) }
            val room = art.dp(widthDp - 60f) - (value?.width ?: 0)
            setImageViewBitmap(R.id.notice_icon, art.tile(icon, fill))
            setImageViewBitmap(R.id.notice_title, art.text(title, 15f, 700, room))
            setImageViewBitmap(R.id.notice_detail, art.detail(network, detail, room))
            if (value != null) setImageViewBitmap(R.id.notice_amount, value) else setViewVisibility(R.id.notice_amount, View.GONE)
            setContentDescription(R.id.notice_row, listOfNotNull(title, amount, network?.getDisplayName(), detail).joinToString(", "))
        }

    private fun slab(title: String, network: CardType?, detail: String, amount: String, icon: ImageVector, fill: Color, person: String? = null) =
        RemoteViews(context.packageName, R.layout.notification_purchase).apply {
            val art = RemoteArt(context)
            val ink = CardTone.of(fill).ink.toArgb()
            listOf(R.id.slab_title, R.id.slab_detail, R.id.slab_icon, R.id.slab_amount).forEach { setInt(it, "setColorFilter", ink) }
            setInt(R.id.slab_color, "setColorFilter", fill.toArgb())
            setImageViewBitmap(R.id.slab_title, art.text(title, 17f, 700, art.dp(widthDp - 78f)))
            setImageViewBitmap(R.id.slab_detail, art.dp(widthDp - 78f).let { if (person != null) art.person(person, detail, it) else art.detail(network, detail, it) })
            setImageViewBitmap(R.id.slab_icon, art.icon(icon, 28f))
            setImageViewBitmap(R.id.slab_amount, art.amount(amount, 54f, art.dp(widthDp - 36f)))
            setContentDescription(R.id.slab, listOfNotNull(title, amount, network?.getDisplayName(), detail).joinToString(", "))
        }

    private fun NotificationCompat.Builder.rowStyle(row: RemoteViews) =
        setStyle(NotificationCompat.DecoratedCustomViewStyle()).setCustomContentView(row)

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
        private const val TAG_REMINDER = "reminder"
        private const val EXTRA_OWED = "solance.owed"
        private const val EXTRA_FIRED = "solance.fired"
        private const val EXTRA_LEFT = "solance.left"

        /**
         * De qué se avisa, para saber si ya quedó viejo: lo que deben los demás, en negativo, o si nadie debe, lo que falta.
         * Que tú pagues la tarjeta no cambia lo que otra persona te debe.
         */
        fun owed(remaining: Double, people: List<PersonBalance>): Long =
            people.filterNot { it.isYou }.sumOf { MoneyMath.toMinor(it.owes) }.let { others -> if (others > 0L) -others else MoneyMath.toMinor(remaining) }
        private const val TAG_FEE = "fee"
        private const val TAG_BACKUP = "backup"
        private const val TAG_DETECTION = "detection"
        private const val TAG_BUDGET = "budget"
        private const val CONFIRMATION_MILLIS = 60_000L
    }
}
