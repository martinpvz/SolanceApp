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
import com.example.solanceapp.MainActivity
import com.example.solanceapp.R
import com.example.solanceapp.data.model.CreditCard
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
        const val CHANNEL_NAME = "Recordatorios de Tarjetas"
        const val CHANNEL_DESCRIPTION = "Notificaciones de fechas de corte y pago"
        
        const val CHANNEL_DETECTED_TRANSACTIONS = "detected_transactions"
        const val CHANNEL_DETECTED_NAME = "Transacciones Detectadas"
        const val CHANNEL_DETECTED_DESCRIPTION = "Notificaciones de compras detectadas automáticamente"
        
        const val NOTIFICATION_TYPE_CUTOFF = "cutoff"
        const val NOTIFICATION_TYPE_PAYMENT = "payment"
        
        const val EXTRA_CARD_ID = "card_id"
        const val EXTRA_NOTIFICATION_TYPE = "notification_type"

        internal fun cutoffText(
            cardName: String,
            cutoffDate: Long,
            cycleCharges: Double,
            days: Int = BillingPeriodUtils.daysUntil(cutoffDate),
        ): Pair<String, String> =
            "$cardName corta ${FormatUtils.relativeDays(days)}" to
                "Corte: ${FormatUtils.formatWeekdayDate(cutoffDate)}. " +
                "Llevas ${FormatUtils.formatCurrency(cycleCharges)} en este ciclo."

        internal fun paymentText(
            cardName: String,
            dueDate: Long,
            amount: Double,
            days: Int = BillingPeriodUtils.daysUntil(dueDate),
        ): Pair<String, String> =
            "Pago de $cardName: ${FormatUtils.relativeDays(days)}" to
                if (MoneyMath.toMinor(amount) > 0L) {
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
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            
            // Canal para recordatorios de tarjetas
            val channel1 = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH).apply {
                description = CHANNEL_DESCRIPTION
                enableLights(true)
                enableVibration(true)
            }
            
            // Canal para transacciones detectadas
            val channel2 = NotificationChannel(CHANNEL_DETECTED_TRANSACTIONS, CHANNEL_DETECTED_NAME, NotificationManager.IMPORTANCE_HIGH).apply {
                description = CHANNEL_DETECTED_DESCRIPTION
                enableLights(true)
                enableVibration(true)
            }
            
            notificationManager.createNotificationChannel(channel1)
        notificationManager.createNotificationChannel(channel2)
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

    private fun scheduleCutoffNotification(card: CreditCard) {
        val notificationTime = calculateNotificationTime(card.cutoffDay, card.daysBeforeCutoff)
        val requestCode = getCutoffRequestCode(card.id)
        
        scheduleAlarm(
            requestCode = requestCode,
            timeInMillis = notificationTime,
            cardId = card.id,
            notificationType = NOTIFICATION_TYPE_CUTOFF,
        )
    }

    private fun schedulePaymentNotification(card: CreditCard) {
        val notificationTime = calculateNotificationTime(card.paymentDueDay, card.daysBeforePayment)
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

    private fun calculateNotificationTime(targetDay: Int, daysBefore: Int): Long =
        calculateNotificationTimeAt(targetDay, daysBefore, System.currentTimeMillis())

    /** Aviso con la fecha exacta y, para pagos, el importe que evita intereses. */
    fun showReminder(card: CreditCard, notificationType: String, financials: CardFinancialSnapshot) {
        val cardId = card.id
        val (title, content) = when (notificationType) {
            NOTIFICATION_TYPE_CUTOFF -> cutoffText(
                card.cardNickname,
                BillingPeriodUtils.getNextCutoffDate(card.cutoffDay).time,
                financials.openCycleCharges,
            )
            NOTIFICATION_TYPE_PAYMENT -> paymentText(
                card.cardNickname,
                financials.nextStatement.period.paymentDueDate,
                financials.nextStatement.amountToAvoidInterest,
            )
            else -> return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        
        val notificationId = getDisplayNotificationId(cardId, notificationType)
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_solance)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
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
