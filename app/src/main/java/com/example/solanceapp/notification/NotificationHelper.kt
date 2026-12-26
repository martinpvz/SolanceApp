package com.example.solanceapp.notification

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.solanceapp.R
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.navigation.AppLink
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.utils.BillingPeriodUtils
import com.example.solanceapp.utils.CardFinancialSnapshot
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.MoneyMath
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {

    companion object {
        const val CHANNEL_ID = "credit_card_notifications"
        const val CHANNEL_NAME = "Corte y pago"
        const val CHANNEL_DESCRIPTION = "Fechas de corte y de pago de tus tarjetas"
        
        const val CHANNEL_DETECTED_TRANSACTIONS = "detected_transactions"
        const val CHANNEL_DETECTED_NAME = "Compras detectadas"
        const val CHANNEL_DETECTED_DESCRIPTION = "Compras leídas de los avisos de tu banco"
        const val CHANNEL_PLANNING = "planning"
        const val CHANNEL_REMINDERS = "purchase_reminders"
        const val CHANNEL_CONFIRMATIONS = "confirmations"
        
        const val NOTIFICATION_TYPE_CUTOFF = "cutoff"
        const val NOTIFICATION_TYPE_PAYMENT = "payment"
        
        /** Desde cuándo buscar el aviso siguiente al que está sonando. */
        internal fun afterThis(now: Long): Long = now + 60 * 60_000L

        const val EXTRA_CARD_ID = "card_id"
        const val EXTRA_NOTIFICATION_TYPE = "notification_type"

        internal fun cutoffText(
            cardName: String,
            cutoffDate: Long,
            /** Nulo con los montos ocultos. */
            cycleCharges: Double?,
            days: Int = BillingPeriodUtils.daysUntil(cutoffDate),
        ): Pair<String, String> =
            "$cardName corta ${FormatUtils.relativeDays(days)}" to
                "Corte: ${FormatUtils.formatWeekdayDate(cutoffDate)}. " +
                (cycleCharges?.let { "Llevas ${FormatUtils.formatCurrency(it)} en este ciclo." } ?: "Abre la app para ver cuánto llevas.")

        internal fun paymentText(
            cardName: String,
            dueDate: Long,
            amount: Double?,
            days: Int = BillingPeriodUtils.daysUntil(dueDate),
        ): Pair<String, String> =
            "Pago de $cardName: ${FormatUtils.relativeDays(days)}" to
                if (amount == null) {
                    "Fecha límite: ${FormatUtils.formatWeekdayDate(dueDate)}. Abre la app para ver cuánto pagar."
                } else if (MoneyMath.toMinor(amount) > 0L) {
                    "Paga ${FormatUtils.formatCurrency(amount)} a más tardar el " +
                        "${FormatUtils.formatWeekdayDate(dueDate)} para no generar intereses."
                } else {
                    "Fecha límite: ${FormatUtils.formatWeekdayDate(dueDate)}. " +
                        "Según tus registros no tienes saldo por pagar de este corte."
                }

        internal fun calculateNotificationTimeAt(
            targetDay: Int,
            daysBefore: Int,
            nowMillis: Long,
            zoneId: ZoneId = ZoneId.systemDefault(),
        ): Long {
            require(targetDay in 1..31) { "El día debe estar entre 1 y 31" }
            require(daysBefore >= 0) { "Los días de anticipación no pueden ser negativos" }
            val now = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
            val currentMonth = YearMonth.from(now)
            for (offset in 0..24) {
                val month = currentMonth.plusMonths(offset.toLong())
                val targetDate = month.atDay(targetDay.coerceAtMost(month.lengthOfMonth()))
                val alert = targetDate.minusDays(daysBefore.toLong())
                    .atTime(9, 0)
                    .atZone(zoneId)
                if (alert.isAfter(now)) return alert.toInstant().toEpochMilli()
            }
            error("No fue posible calcular el siguiente recordatorio")
        }
    }

    init {
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        fun channel(id: String, name: String, description: String, importance: Int) =
            NotificationChannel(id, name, importance).apply { this.description = description }
        val high = NotificationManager.IMPORTANCE_HIGH
        context.getSystemService(NotificationManager::class.java).createNotificationChannels(listOf(
            channel(CHANNEL_ID, CHANNEL_NAME, CHANNEL_DESCRIPTION, high),
            channel(CHANNEL_DETECTED_TRANSACTIONS, CHANNEL_DETECTED_NAME, CHANNEL_DETECTED_DESCRIPTION, high),
            channel(CHANNEL_REMINDERS, "Recordatorios de compras", "Los que tú pones en una compra", high),
            channel(CHANNEL_PLANNING, "Suscripciones y presupuestos", "Cargos recurrentes y topes por categoría", NotificationManager.IMPORTANCE_DEFAULT),
            channel(CHANNEL_CONFIRMATIONS, "Confirmaciones", "Aviso breve al guardar una compra desde una notificación", NotificationManager.IMPORTANCE_LOW),
        ))
    }

    fun scheduleNotification(card: CreditCard) {
        if (!card.notificationsEnabled) {
            cancelNotifications(card.id)
            return
        }

        if (card.notifyBeforeCutoff) {
            scheduleCutoffNotification(card)
        } else {
            cancelCutoffNotification(card.id)
        }

        if (card.notifyBeforePayment) {
            schedulePaymentNotification(card)
        } else {
            cancelPaymentNotification(card.id)
        }
    }

    /**
     * Programa el siguiente aviso del mismo tipo que acaba de sonar. Si el reloj despertó unos segundos antes
     * de las 9:00, esa misma hora ya no cuenta como la siguiente. El otro aviso de la tarjeta no se toca:
     * puede tocar a la misma hora y aún no haber sonado.
     */
    fun scheduleNext(card: CreditCard, notificationType: String, now: Long = System.currentTimeMillis()) {
        val from = afterThis(now)
        when (notificationType) {
            NOTIFICATION_TYPE_CUTOFF -> if (card.notifyBeforeCutoff) scheduleCutoffNotification(card, from) else cancelCutoffNotification(card.id)
            NOTIFICATION_TYPE_PAYMENT -> if (card.notifyBeforePayment) schedulePaymentNotification(card, from) else cancelPaymentNotification(card.id)
        }
    }

    private fun scheduleCutoffNotification(card: CreditCard, from: Long = System.currentTimeMillis()) {
        val notificationTime = calculateNotificationTimeAt(card.cutoffDay, card.daysBeforeCutoff, from)
        val requestCode = getCutoffRequestCode(card.id)
        
        scheduleAlarm(
            requestCode = requestCode,
            timeInMillis = notificationTime,
            cardId = card.id,
            notificationType = NOTIFICATION_TYPE_CUTOFF,
        )
    }

    private fun schedulePaymentNotification(card: CreditCard, from: Long = System.currentTimeMillis()) {
        val notificationTime = calculateNotificationTimeAt(card.paymentDueDay, card.daysBeforePayment, from)
        val requestCode = getPaymentRequestCode(card.id)
        
        scheduleAlarm(
            requestCode = requestCode,
            timeInMillis = notificationTime,
            cardId = card.id,
            notificationType = NOTIFICATION_TYPE_PAYMENT,
        )
    }

    private fun scheduleAlarm(
        requestCode: Int,
        timeInMillis: Long,
        cardId: Long,
        notificationType: String,
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            putExtra(EXTRA_CARD_ID, cardId)
            putExtra(EXTRA_NOTIFICATION_TYPE, notificationType)
        }
        
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                timeInMillis,
                pendingIntent
            )
        } catch (e: SecurityException) {
            Log.e("NotificationHelper", "No fue posible programar el recordatorio", e)
        }
    }

    /** Aviso con la fecha exacta y, para pagos, el importe que evita intereses. */
    fun showReminder(card: CreditCard, notificationType: String, financials: CardFinancialSnapshot, hideAmounts: Boolean) {
        val cardId = card.id
        val (title, content) = when (notificationType) {
            NOTIFICATION_TYPE_CUTOFF -> cutoffText(
                card.cardNickname,
                BillingPeriodUtils.getNextCutoffDate(card.cutoffDay).time,
                financials.openCycleCharges.takeUnless { hideAmounts },
            )
            NOTIFICATION_TYPE_PAYMENT -> paymentText(
                card.cardNickname,
                financials.nextStatement.period.paymentDueDate,
                financials.nextStatement.amountToAvoidInterest.takeUnless { hideAmounts },
            )
            else -> return
        }

        val notificationId = getDisplayNotificationId(cardId, notificationType)
        val isPayment = notificationType == NOTIFICATION_TYPE_PAYMENT
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_solance)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setLargeIcon(NotificationArt.badge(
                androidx.compose.ui.graphics.Color(NotificationArt.cardColor(card.customGradientId)),
                if (isPayment) SolIcons.Payment else SolIcons.Calendar,
            ))
            .setColor(NotificationArt.cardColor(card.customGradientId))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(NotificationCompat.Builder(context, CHANNEL_ID).setSmallIcon(R.drawable.ic_stat_solance)
                .setContentTitle(if (isPayment) "Se acerca una fecha de pago" else "Se acerca una fecha de corte").build())
            .setAutoCancel(true)
            .setContentIntent(AppLink.pendingIntent(context, AppLink.CARD, cardId))
            .apply {
                if (isPayment && MoneyMath.toMinor(financials.nextStatement.amountToAvoidInterest) > 0L) {
                    addAction(0, "Registrar pago", AppLink.pendingIntent(context, AppLink.PAY_CARD, cardId))
                }
            }
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        with(NotificationManagerCompat.from(context)) {
            notify(notificationId, notification)
        }
    }

    fun cancelNotifications(cardId: Long) {
        cancelCutoffNotification(cardId)
        cancelPaymentNotification(cardId)
    }

    private fun cancelCutoffNotification(cardId: Long) {
        cancelAlarm(getCutoffRequestCode(cardId))
    }

    private fun cancelPaymentNotification(cardId: Long) {
        cancelAlarm(getPaymentRequestCode(cardId))
    }

    private fun cancelAlarm(requestCode: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NotificationReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun getCutoffRequestCode(cardId: Long): Int {
        return stableCardCode(cardId) * 2
    }

    private fun getPaymentRequestCode(cardId: Long): Int {
        return stableCardCode(cardId) * 2 + 1
    }

    private fun stableCardCode(cardId: Long): Int =
        ((cardId xor (cardId ushr 32)).toInt() and 0x3FFFFFFF)

    private fun getDisplayNotificationId(cardId: Long, type: String): Int = when (type) {
        NOTIFICATION_TYPE_CUTOFF -> getCutoffRequestCode(cardId)
        NOTIFICATION_TYPE_PAYMENT -> getPaymentRequestCode(cardId)
        else -> cardId.toInt()
    }

}
