package com.example.solanceapp.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.example.solanceapp.R
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.data.repository.PlanningRepository
import com.example.solanceapp.navigation.AppLink
import com.example.solanceapp.notification.NotificationArt
import com.example.solanceapp.notification.inBackground
import com.example.solanceapp.utils.FinanceCalculator
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.MoneyMath
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

data class WidgetPayment(val cardId: Long, val name: String, val amount: Double, val dueDate: Long, val gradient: String?)

/** Lo que se ve en la pantalla de inicio del teléfono. */
data class WidgetState(
    val total: Double, val used: Int, val payments: List<WidgetPayment>, val toReview: Int, val hidden: Boolean,
    /** Con el bloqueo de la app encendido los montos no se pueden mostrar desde aquí. */
    val locked: Boolean, val hasCards: Boolean,
) {
    companion object {
        fun of(cards: List<CreditCard>, transactions: List<Transaction>, payments: List<Payment>, toReview: Int, hideAmounts: Boolean, locked: Boolean): WidgetState {
            val purchases = transactions.groupBy { it.cardId }
            val paid = payments.groupBy { it.cardId }
            val finances = cards.map { it to FinanceCalculator.calculate(it, purchases[it.id].orEmpty(), paid[it.id].orEmpty()) }
            val total = MoneyMath.sumMajor(finances.map { it.second.currentBalance })
            val limit = cards.sumOf { it.creditLimit }
            return WidgetState(
                total, if (limit > 0) Math.round(total / limit * 100).toInt() else 0,
                finances.filter { it.second.nextStatement.amountToAvoidInterest > 0 }.sortedBy { it.second.nextStatement.period.paymentDueDate }.map { (card, value) ->
                    WidgetPayment(card.id, card.cardNickname, value.nextStatement.amountToAvoidInterest, value.nextStatement.period.paymentDueDate, card.customGradientId)
                },
                toReview, hideAmounts || locked, locked, cards.isNotEmpty(),
            )
        }
    }
}

@Singleton
class WidgetUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
    private val finance: FinanceRepository,
    private val planning: PlanningRepository,
    private val preferences: UserPreferencesRepository,
) {
    private val manager get() = AppWidgetManager.getInstance(context)
    private fun ids(): IntArray = manager.getAppWidgetIds(ComponentName(context, SolanceWidget::class.java))

    private class Data(val cards: List<CreditCard>, val purchases: List<Transaction>, val payments: List<Payment>, val toReview: Int, val hide: Pair<Boolean, Boolean>) {
        fun state() = WidgetState.of(cards, purchases, payments, toReview, hide.first, hide.second)
    }

    private val data: Flow<Data> get() = combine(
        finance.getAllCards(), finance.getAllTransactions(), finance.getAllPayments(), planning.pending,
        combine(preferences.hideAmountsFlow, preferences.biometricEnabledFlow, ::Pair),
    ) { cards, purchases, payments, pending, hide -> Data(cards, purchases, payments, pending.size, hide) }

    /** Mientras la app vive, el widget sigue a los datos. Sin widgets puestos no calcula nada. */
    @OptIn(FlowPreview::class)
    suspend fun watch() = data.debounce(400).collect { if (ids().isNotEmpty()) show(it.state()) }

    suspend fun refresh() { if (ids().isNotEmpty()) show(data.first().state()) }

    private fun show(state: WidgetState) {
        ids().forEach { id -> manager.updateAppWidget(id, views(state, rowsFor(manager.getAppWidgetOptions(id)))) }
        refreshAtMidnight()
    }

    /** «Mañana» deja de ser cierto a medianoche. No despierta al teléfono: se pone al día al encender la pantalla. */
    private fun refreshAtMidnight() {
        val midnight = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).plusSeconds(5).toInstant().toEpochMilli()
        val intent = PendingIntent.getBroadcast(context, 0, Intent(context, SolanceWidget::class.java).setAction(SolanceWidget.NEW_DAY),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        context.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC, midnight, intent)
    }

    /** Renglones que caben según el alto que tiene el widget. El de «por revisar» ocupa uno. */
    internal fun rowsFor(options: Bundle?): Int {
        val height = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT) ?: 0
        return if (height <= 0) 3 else ((height - HEADER_DP) / ROW_DP).coerceIn(0, ROWS.size + 1)
    }

    internal fun views(state: WidgetState, rows: Int, today: LocalDate = LocalDate.now()): RemoteViews = RemoteViews(context.packageName, R.layout.widget_solance).apply {
        fun amount(value: Double) = if (state.hidden) HIDDEN else FormatUtils.formatCurrency(value)
        setTextViewText(R.id.widget_total, amount(state.total))
        setTextViewText(R.id.widget_used, when {
            !state.hasCards -> "Agrega tu primera tarjeta"
            state.hidden -> "Montos ocultos"
            else -> "${state.used}% de tu límite"
        })
        setProgressBar(R.id.widget_bar, 100, if (state.hidden) 0 else state.used.coerceIn(0, 100), false)
        setViewVisibility(R.id.widget_eye, if (state.locked) View.GONE else View.VISIBLE)
        setImageViewResource(R.id.widget_eye, if (state.hidden) R.drawable.ic_eye_off else R.drawable.ic_eye)
        setContentDescription(R.id.widget_eye, if (state.hidden) "Mostrar montos" else "Ocultar montos")
        val review = state.toReview > 0 && rows > 0
        setViewVisibility(R.id.widget_review, if (review) View.VISIBLE else View.GONE)
        setTextViewText(R.id.widget_review, "${state.toReview} por revisar")
        val shown = state.payments.take(if (review) rows - 1 else rows)
        ROWS.forEachIndexed { index, (row, thumb, name, value) ->
            val payment = shown.getOrNull(index)
            setViewVisibility(row, if (payment != null) View.VISIBLE else View.GONE)
            if (payment == null) return@forEachIndexed
            val days = ChronoUnit.DAYS.between(today, Instant.ofEpochMilli(payment.dueDate).atZone(ZoneId.systemDefault()).toLocalDate()).toInt()
            setImageViewBitmap(thumb, NotificationArt.card(payment.gradient))
            setTextViewText(name, "${payment.name} · ${FormatUtils.relativeDays(days)}")
            setTextViewText(value, amount(payment.amount))
            setOnClickPendingIntent(row, AppLink.pendingIntent(context, AppLink.CARD, payment.cardId))
        }
        setOnClickPendingIntent(android.R.id.background, AppLink.pendingIntent(context, null))
        setOnClickPendingIntent(R.id.widget_add, AppLink.pendingIntent(context, AppLink.NEW_PURCHASE))
        setOnClickPendingIntent(R.id.widget_review, AppLink.pendingIntent(context, AppLink.INBOX))
        setOnClickPendingIntent(R.id.widget_eye, PendingIntent.getBroadcast(context, 0,
            Intent(context, SolanceWidget::class.java).setAction(SolanceWidget.TOGGLE_AMOUNTS), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
    }

    private companion object {
        const val HIDDEN = "$ ••••"
        const val HEADER_DP = 104
        const val ROW_DP = 34
        class Row(val id: Int, val thumb: Int, val name: Int, val value: Int) {
            operator fun component1() = id
            operator fun component2() = thumb
            operator fun component3() = name
            operator fun component4() = value
        }
        val ROWS = listOf(
            Row(R.id.widget_row1, R.id.widget_card1, R.id.widget_name1, R.id.widget_value1),
            Row(R.id.widget_row2, R.id.widget_card2, R.id.widget_name2, R.id.widget_value2),
            Row(R.id.widget_row3, R.id.widget_card3, R.id.widget_name3, R.id.widget_value3),
        )
    }
}

@AndroidEntryPoint
class SolanceWidget : AppWidgetProvider() {
    // La base cifrada se abre al pedirlo, ya fuera del hilo principal.
    @Inject lateinit var updater: Lazy<WidgetUpdater>
    @Inject lateinit var preferences: UserPreferencesRepository

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            TOGGLE_AMOUNTS -> inBackground("ocultar los montos") {
                // Con el bloqueo encendido no se revela nada desde fuera de la app.
                if (!preferences.biometricEnabledFlow.first()) preferences.setHideAmounts(!preferences.hideAmountsFlow.first())
                updater.get().refresh()
            }
            NEW_DAY, AppWidgetManager.ACTION_APPWIDGET_UPDATE, AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED ->
                inBackground("actualizar el widget") { updater.get().refresh() }
        }
    }

    companion object {
        const val NEW_DAY = "com.example.solanceapp.widget.NEW_DAY"
        const val TOGGLE_AMOUNTS = "com.example.solanceapp.widget.TOGGLE_AMOUNTS"
    }
}
