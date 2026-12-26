package com.example.solanceapp.widget

import com.example.solanceapp.ui.components.RemoteArt
import android.content.res.Configuration
import android.os.Build
import android.util.SizeF
import androidx.compose.ui.graphics.Color
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.ui.components.cardFills
import com.example.solanceapp.ui.components.dayText
import com.example.solanceapp.ui.components.purchaseIcon
import com.example.solanceapp.ui.theme.SolDarkPalette
import com.example.solanceapp.utils.PaymentAllocationCalculator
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
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

data class WidgetPurchase(
    val id: Long, val cardId: Long, val name: String, val category: String, val date: Long,
    /** Lo que falta por pagar o, si ya se pagó, lo que costó. */
    val amount: Double,
    val status: String?, val paid: Boolean, val network: CardType, val color: Color,
)

/** Lo que se ve en la pantalla de inicio del teléfono. */
data class WidgetState(
    val total: Double,
    /** Primero las que faltan por pagar, de la más nueva a la más vieja; después, las últimas ya pagadas. */
    val purchases: List<WidgetPurchase>,
    val toReview: Int, val hidden: Boolean,
    /** Con el bloqueo de la app encendido no se muestran montos ni comercios desde aquí. */
    val locked: Boolean, val hasCards: Boolean,
) {
    companion object {
        fun of(
            cards: List<CreditCard>, transactions: List<Transaction>, payments: List<Payment>, toReview: Int, hideAmounts: Boolean, locked: Boolean,
            now: Long = System.currentTimeMillis(),
        ): WidgetState {
            val purchases = transactions.groupBy { it.cardId }
            val paid = payments.groupBy { it.cardId }
            val byId = cards.associateBy { it.id }
            val colors = cardFills(cards, SolDarkPalette.bg)
            val allocations = PaymentAllocationCalculator.allocate(transactions, payments, now)
            return WidgetState(
                total = MoneyMath.sumMajor(cards.map { FinanceCalculator.calculate(it, purchases[it.id].orEmpty(), paid[it.id].orEmpty(), now).currentBalance }),
                purchases = transactions.filter { it.date <= now && it.cardId in byId }.map { tx ->
                    val remaining = allocations[tx.id]?.remainingAmount ?: tx.amount
                    val done = remaining <= .005
                    WidgetPurchase(
                        tx.id, tx.cardId, if (locked) tx.category else tx.description, tx.category, tx.date, if (done) tx.amount else remaining,
                        if (done) "Pagada" else if (tx.markedAsPaid) "Apartada" else null, done, byId.getValue(tx.cardId).cardType, colors.getValue(tx.cardId),
                    )
                }.sortedWith(compareBy<WidgetPurchase> { it.paid }.thenByDescending { it.date }.thenByDescending { it.id }).take(MAX_ROWS),
                toReview = toReview, hidden = hideAmounts || locked, locked = locked, hasCards = cards.isNotEmpty(),
            )
        }
    }
}

private const val MAX_ROWS = 8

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
        ids().forEach { id -> manager.updateAppWidget(id, views(state, manager.getAppWidgetOptions(id))) }
        refreshAtMidnight()
    }

    /** Una versión por cada tamaño que el teléfono puede darle (de pie, acostado, plegado): él elige cuál mostrar. */
    internal fun views(state: WidgetState, options: Bundle): RemoteViews {
        // El mismo para todos los tamaños: lo que se repite entre ellos se manda una sola vez.
        val art = RemoteArt(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            @Suppress("DEPRECATION") // La versión con tipo pide Android 13.
            val sizes = options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES).orEmpty().distinct().take(4)
            if (sizes.isNotEmpty()) return RemoteViews(sizes.associateWith { views(state, it.width.toInt(), it.height.toInt(), art) })
        }
        // De pie, el ancho es el mínimo y el alto el máximo; acostado es al revés.
        val upright = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        fun size(key: String, fallback: Int) = options.getInt(key).takeIf { it > 0 } ?: fallback
        return if (upright) views(state, size(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 320), size(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 220), art)
        else views(state, size(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 320), size(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180), art)
    }

    /** «Hoy» deja de ser cierto a medianoche. No despierta al teléfono: se pone al día al encender la pantalla. */
    private fun refreshAtMidnight() {
        val midnight = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).plusSeconds(5).toInstant().toEpochMilli()
        val intent = PendingIntent.getBroadcast(context, 0, Intent(context, SolanceWidget::class.java).setAction(SolanceWidget.NEW_DAY),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        context.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC, midnight, intent)
    }

    /** Compras que caben en ese alto; entre todas lo llenan. */
    internal fun rowsFor(heightDp: Int): Int = ((heightDp - HEADER_DP) / ROW_DP).coerceIn(0, MAX_ROWS)

    internal fun views(state: WidgetState, widthDp: Int, heightDp: Int, art: RemoteArt = RemoteArt(context)): RemoteViews = RemoteViews(context.packageName, R.layout.widget_solance).apply {
        fun amount(value: Double) = if (state.hidden) HIDDEN else FormatUtils.formatCurrency(value)
        val inside = (widthDp - SIDES_DP).coerceAtLeast(120)

        // Angosto no cabe todo: se va el botón de ocultar, que sigue en los ajustes rápidos y en la app.
        val narrow = widthDp < NARROW_DP
        val eye = !state.locked && !narrow
        val head = art.dp((inside - (if (eye) 104 else 56) - 6).toFloat())
        val review = "${state.toReview} por revisar".takeIf { state.toReview > 0 }
        val label = if (state.hasCards) "Debes en total" else "Agrega tu primera tarjeta"
        setImageViewBitmap(R.id.widget_label, art.firstThatFits(if (review != null) listOf("$label · $review", review) else listOf(label), 13f, 600, head))
        setImageViewBitmap(R.id.widget_total, art.amount(amount(state.total), 36f, head))
        setContentDescription(R.id.widget_header, listOfNotNull(label, amount(state.total), review).joinToString(", "))
        setImageViewBitmap(R.id.widget_add, art.sun())
        setViewVisibility(R.id.widget_eye, if (eye) View.VISIBLE else View.GONE)
        setImageViewResource(R.id.widget_eye, if (state.hidden) R.drawable.ic_eye_off else R.drawable.ic_eye)
        setContentDescription(R.id.widget_eye, if (state.hidden) "Mostrar montos" else "Ocultar montos")

        val fit = rowsFor(heightDp)
        removeAllViews(R.id.widget_rows)
        state.purchases.take(fit).forEach { addView(R.id.widget_rows, row(it, amount(it.amount), art, inside, narrow)) }
        // Con pocas compras, las filas conservan su alto en lugar de estirarse.
        repeat(fit - state.purchases.size) {
            addView(R.id.widget_rows, RemoteViews(context.packageName, R.layout.widget_row).apply { setViewVisibility(R.id.widget_row, View.INVISIBLE) })
        }

        setOnClickPendingIntent(android.R.id.background, AppLink.pendingIntent(context, null))
        setOnClickPendingIntent(R.id.widget_header, AppLink.pendingIntent(context, AppLink.INBOX.takeIf { review != null }))
        setOnClickPendingIntent(R.id.widget_add, AppLink.pendingIntent(context, AppLink.NEW_PURCHASE))
        setOnClickPendingIntent(R.id.widget_eye, PendingIntent.getBroadcast(context, 0,
            Intent(context, SolanceWidget::class.java).setAction(SolanceWidget.TOGGLE_AMOUNTS), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
    }

    private fun row(purchase: WidgetPurchase, amount: String, art: RemoteArt, insideDp: Int, narrow: Boolean) = RemoteViews(context.packageName, R.layout.widget_row).apply {
        val value = art.amount(amount, if (narrow) 17f else 23f, art.dp(insideDp * .42f))
        val room = (art.dp(insideDp - 38f - 12f - 10f) - if (narrow) 0 else value.width).coerceAtLeast(1f)
        val detail = listOfNotNull(dayText(purchase.date), purchase.status).joinToString(" · ")
        setImageViewBitmap(R.id.widget_icon, art.tile(purchaseIcon(purchase.name, purchase.category), purchase.color))
        setImageViewBitmap(R.id.widget_name, art.text(purchase.name, 15f, 700, room))
        // Angosto, el monto va debajo del nombre en lugar de la red y la fecha.
        setImageViewBitmap(R.id.widget_detail, if (narrow) value else art.detail(purchase.network, detail, room))
        if (narrow) setViewVisibility(R.id.widget_value, View.GONE) else setImageViewBitmap(R.id.widget_value, value)
        setInt(R.id.widget_value, "setImageAlpha", if (purchase.paid) 150 else 255)
        setContentDescription(R.id.widget_row, "${purchase.name}, $amount, ${purchase.network.getDisplayName()}, $detail")
        setOnClickPendingIntent(R.id.widget_row, AppLink.pendingIntent(context, AppLink.TRANSACTION, purchase.id, purchase.cardId))
    }

    private companion object {
        const val HIDDEN = "$ ••••"
        const val HEADER_DP = 90
        const val ROW_DP = 48
        const val SIDES_DP = 36
        const val NARROW_DP = 260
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
