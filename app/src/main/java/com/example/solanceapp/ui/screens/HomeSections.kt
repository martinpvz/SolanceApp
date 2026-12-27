package com.example.solanceapp.ui.screens

import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import com.example.solanceapp.ui.components.BigAmount
import com.example.solanceapp.ui.components.CardTone
import com.example.solanceapp.ui.components.CompactText
import com.example.solanceapp.ui.components.Slab
import com.example.solanceapp.ui.components.SlabShape
import com.example.solanceapp.ui.components.Tile
import com.example.solanceapp.ui.components.cardFill
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.SolLilac
import com.example.solanceapp.ui.theme.SolMint
import com.example.solanceapp.ui.theme.SolOrange
import com.example.solanceapp.ui.theme.SolPink
import com.example.solanceapp.ui.theme.SolSky
import com.example.solanceapp.ui.theme.SolSun
import com.example.solanceapp.ui.theme.solBrand
import com.example.solanceapp.ui.components.TileRow
import com.example.solanceapp.ui.components.roundMoney
import com.example.solanceapp.ui.components.tonePanel
import com.example.solanceapp.ui.components.toneInk
import com.example.solanceapp.ui.theme.shrinkToFit
import com.example.solanceapp.viewmodel.PlanningUiState
import androidx.compose.ui.semantics.heading
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import com.example.solanceapp.ui.theme.AmountStyle
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.components.ExpenseSwipe
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.PillButton
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.SolSheet
import com.example.solanceapp.ui.components.SolanceTxRow
import com.example.solanceapp.ui.components.TextLink
import com.example.solanceapp.ui.components.changeText
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.components.tick
import com.example.solanceapp.ui.theme.SolMotion
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.appear
import com.example.solanceapp.ui.theme.rememberChartProgress
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.utils.CardAdvice
import com.example.solanceapp.utils.DashboardCard
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.InstallmentManager
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.viewmodel.DayActivity
import com.example.solanceapp.viewmodel.HomeAlert
import com.example.solanceapp.viewmodel.PendingPurchase
import com.example.solanceapp.viewmodel.RecentTx
import com.example.solanceapp.viewmodel.WeekActivity
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import kotlin.math.abs

private fun LocalDate.toMillis() = atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

internal const val WEEK_KEY = "week"

/** Color de la placa de la semana. */
internal val weekField: Color @Composable get() = if (SolanceDesign.isDark) SolanceDesign.surface else solBrand.field

/**
 * Los últimos siete días en su propia placa. Tocar un día muestra ahí mismo sus compras; "Ver todo"
 * es lo único que lleva a Movimientos. Cada compra es un elemento de [list]: se crean de una en una al bajar.
 * [selected] es la fecha y no la posición: a medianoche los días se recorren.
 */
internal fun LazyListScope.weekSection(
    week: WeekActivity,
    recent: List<RecentTx>,
    today: LocalDate,
    selected: Long?,
    list: LazyListState,
    onSelect: (Long?) -> Unit,
    onSeeAll: () -> Unit,
    onTxClick: (Long, Long) -> Unit,
) {
    val day = week.days.firstOrNull { it.date.toEpochDay() == selected }
    val items = day?.items ?: recent
    item(key = WEEK_KEY) {
        val pop = solBrand.pop
        val fill = weekField
        Column(Modifier.appear(5, list).padding(top = 28.dp), verticalArrangement = Arrangement.spacedBy((-36).dp)) {
            Slab(CardTone(fill, Color.White), SolanceDesign.bg, padding = PaddingValues(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 58.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Tu semana", Modifier.weight(1f).semantics { heading() }, color = Color.White, style = MaterialTheme.typography.headlineMedium)
                    TextLink("Ver todo", onSeeAll, Modifier.padding(end = 2.dp), color = pop)
                }
                if (week.days.isNotEmpty()) {
                    MoneyDisplay(day?.total ?: week.total, Modifier.padding(top = 2.dp, bottom = 4.dp), size = 118.sp, color = pop, cents = day != null)
                    Text(
                        when {
                            day == null -> if (week.previousTotal > 0) changeText(week.total, week.previousTotal, "la semana anterior") else "en los últimos 7 días"
                            else -> (if (day.date == today) "hoy" else FormatUtils.formatWeekdayDate(day.date.toMillis())) +
                                if (day.items.size == 1) ", en 1 compra" else ", en ${day.items.size} compras"
                        }.replaceFirstChar(Char::titlecase),
                        color = Color.White, style = MaterialTheme.typography.titleMedium,
                    )
                    WeekBars(week.days, day, today, Modifier.padding(top = 22.dp)) { tapped -> onSelect(tapped.date.toEpochDay().takeIf { it != selected }) }
                }
            }
            // La hoja vuelve a subir sobre la placa.
            Box(Modifier.fillMaxWidth().height(44.dp).clip(SlabShape).background(SolanceDesign.bg))
        }
    }
    if (items.isEmpty()) item(key = "week-empty") {
        Text("Ese día no compraste nada.", Modifier.animateItem().padding(horizontal = 24.dp, vertical = 12.dp), color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium)
    }
    items(items, key = { "week-${it.transaction.id}" }, contentType = { "tx" }) { item ->
        val tx = item.transaction
        Box(Modifier.animateItem().appear(5, list).padding(horizontal = 24.dp)) {
            ExpenseSwipe(tx, item.allocation.remainingAmount, Modifier.fillMaxWidth()) { actions ->
                SolanceTxRow(
                    description = tx.description, category = tx.category, dateMillis = tx.date, amount = tx.amount,
                    card = item.card,
                    modifier = actions,
                    remainingAmount = item.allocation.remainingAmount,
                    isMsi = tx.isInstallment,
                    msiPaid = InstallmentManager.fullyPaidMonths(tx, item.allocation.totalPaid, item.allocation.refunded),
                    msiMonths = tx.installmentMonths,
                    isPaid = item.allocation.remainingAmount <= 0.0,
                    isReserved = tx.markedAsPaid && item.allocation.remainingAmount > 0.0,
                    showDate = day == null,
                    split = tx.split, owed = item.allocation.owedByOthers,
                    onClick = { onTxClick(item.card.id, tx.id) },
                )
            }
        }
    }
}

/** Siete columnas anchas: la elegida, o todas si no hay ninguna, brillan. */
@Composable
private fun WeekBars(days: List<DayActivity>, selected: DayActivity?, today: LocalDate, modifier: Modifier, onTap: (DayActivity) -> Unit) {
    val max = days.maxOf { it.total }.coerceAtLeast(1.0)
    val progress = rememberChartProgress(Unit)
    val haptics = LocalHapticFeedback.current
    val pop = solBrand.pop
    val track = if (SolanceDesign.isDark) SolanceDesign.surfaceAlt else solBrand.deep
    Row(modifier.fillMaxWidth().height(148.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        days.forEach { day ->
            val active = day.date == selected?.date
            val lit = active || (selected == null && day.date == today)
            val color by animateColorAsState(if (lit) pop else track, tween(SolMotion.MEDIUM), label = "dayBar")
            val name = day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, FormatUtils.mexicanLocale).removeSuffix(".")
            val description = "${FormatUtils.formatWeekdayDate(day.date.toMillis())}: ${money(day.total)}"
            Box(
                Modifier.weight(1f).fillMaxHeight().selectable(active) { haptics.tick(); onTap(day) }.semantics { contentDescription = description }
                    .drawBehind {
                        val base = 38.dp.toPx()
                        val height = base + (size.height - base) * (day.total / max).toFloat() * progress.value
                        drawRoundRect(color, Offset(0f, size.height - height), Size(size.width, height), CornerRadius(17.dp.toPx()))
                    }.padding(bottom = 10.dp),
                contentAlignment = Alignment.BottomCenter,
            ) {
                CompactText {
                    Text(if (day.date == today) "hoy" else name, Modifier.shrinkToFit(), color = if (lit) SolInk else Color.White,
                        style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/** Compras detectadas que esperan una decisión: cuántas son y la más reciente lista para guardarse. */
@Composable
internal fun ReviewTile(pending: List<PendingPurchase>, modifier: Modifier, onOpenAll: () -> Unit, onReview: (PendingPurchase) -> Unit, onSave: (PendingPurchase) -> Unit) {
    val next = pending.first()
    Tile(SolSun, modifier.fillMaxWidth(), lit = true, onClick = onOpenAll, onClickLabel = "Ver las compras por revisar") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                BigAmount("${pending.size}", size = 104.sp, color = toneInk, spoken = "${pending.size}")
                Text("Por revisar", color = toneInk, style = MaterialTheme.typography.titleMedium)
            }
            Icon(SolIcons.BellRinging, null, Modifier.size(84.dp).graphicsLayer { rotationZ = 14f }, tint = toneInk)
        }
        Row(
            Modifier.padding(top = 16.dp).fillMaxWidth().springTap(onClickLabel = "Revisar compra") { onReview(next) }.clip(RoundedCornerShape(26.dp)).background(tonePanel)
                .heightIn(min = 72.dp).padding(start = 18.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(next.purchase.merchant, color = toneInk, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(detectedAmount(next), color = toneInk, style = AmountStyle, maxLines = 1)
            }
            if (next.canSave && next.duplicateOf == null) PillButton("Guardar", { onSave(next) }) else PillButton("Revisar", { onReview(next) })
        }
    }
}

@Composable
internal fun detectedAmount(item: PendingPurchase): String =
    if (item.purchase.isMxn) money(item.purchase.amount) else "${money(item.purchase.amount)} ${item.purchase.currencyCode}"

/** Pagos que siguen después del primero, cada uno en un mosaico del color de su tarjeta. */
@Composable
internal fun PaymentTiles(entries: List<DashboardCard>, today: LocalDate, modifier: Modifier = Modifier, onOpen: (Long) -> Unit, onPay: (Long) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        entries.chunked(2).forEach { row -> TileRow { row.forEach { PaymentTile(it, today, Modifier.weight(1f).fillMaxHeight(), { onOpen(it.card.id) }) { onPay(it.card.id) } } } }
    }
}

/** Lo que hay que pagar de una tarjeta. El mosaico abre la tarjeta; pagar es siempre el botón. */
@Composable
private fun PaymentTile(entry: DashboardCard, today: LocalDate, modifier: Modifier, onOpen: () -> Unit, onPay: () -> Unit) {
    val statement = entry.financials.nextStatement
    val days = FormatUtils.daysUntil(statement.period.paymentDueDate, today)
    val owes = MoneyMath.toMinor(statement.amountToAvoidInterest) > 0
    Tile(cardFill(entry.card), modifier, onClick = onOpen, onClickLabel = "Ver tarjeta") {
        Column {
            Text(entry.card.cardNickname, color = toneInk, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (owes) BigAmount(roundMoney(statement.amountToAvoidInterest), Modifier.padding(vertical = 4.dp), size = 54.sp, color = toneInk, spoken = money(statement.amountToAvoidInterest))
            else Text("Nada por pagar", Modifier.padding(vertical = 6.dp), color = toneInk, style = MaterialTheme.typography.headlineSmall)
            if (owes) Text(
                when {
                    days < 0 -> "Venció el ${FormatUtils.formatDayMonth(statement.period.paymentDueDate)}"
                    days == 0 -> "Vence hoy"
                    days == 1 -> "Vence mañana"
                    else -> "${if (statement.isClosed) "Antes del" else "Estimado, el"} ${FormatUtils.formatDayMonth(statement.period.paymentDueDate)}"
                },
                color = toneInk, style = MaterialTheme.typography.bodySmall,
            )
        }
        if (owes) PillButton("Pagar", onPay, Modifier.padding(top = 10.dp))
    }
}

/** Avisos que piden una decisión: carteles que se deslizan, cada uno con su acción y la opción de quitarlo. */
@Composable
internal fun AlertTiles(alerts: List<HomeAlert>, modifier: Modifier, gutter: Dp, onAct: (HomeAlert) -> Unit, onDismiss: (HomeAlert) -> Unit) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val width = if (alerts.size == 1) maxWidth - gutter * 2 else (maxWidth * .8f).coerceAtMost(340.dp)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = gutter).height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            alerts.take(3).forEach { alert -> AlertTile(alert, Modifier.width(width).fillMaxHeight(), { onAct(alert) }) { onDismiss(alert) } }
        }
    }
}

@Composable
private fun AlertTile(alert: HomeAlert, modifier: Modifier, onAct: () -> Unit, onDismiss: () -> Unit) {
    val (title, detail, action, color) = when (alert) {
        is HomeAlert.Price -> AlertText("${alert.rise.expense.description} ${alert.rise.change}",
            "De ${money(alert.rise.expense.amount)} a ${money(alert.rise.newAmount)}", "Actualizar", SolOrange)
        is HomeAlert.Duplicate -> AlertText("¿Cobro doble en ${alert.purchase.description}?",
            "Dos veces ${money(alert.purchase.amount)} · ${alert.card.lastFourDigits}", "Ver", SolPink)
        is HomeAlert.Fee -> AlertText("Evita la comisión de ${alert.card.cardNickname}",
            "Gasta ${money(alert.progress.missing)} más antes del ${FormatUtils.formatDayMonth(alert.progress.deadline.toMillis())}", "Ver", cardFill(alert.card))
        HomeAlert.Detection -> AlertText("Ya no se detectan tus compras", "Android quitó el permiso para leer avisos", "Activar", SolOrange)
        is HomeAlert.Backup -> AlertText(if (alert.days == null) "Sin respaldo" else "Respaldo de hace ${alert.days} días", "Protege tus datos", "Hacerlo", SolMint)
    }
    Tile(color, modifier) {
        Column {
            Row {
                Text(title, Modifier.weight(1f).semantics { heading() }, color = toneInk, style = MaterialTheme.typography.headlineMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                IconBtn(SolIcons.Close, when (alert) {
                    is HomeAlert.Duplicate -> "Está bien, no es doble"
                    HomeAlert.Detection -> "Dejar de detectar compras"
                    else -> "Omitir"
                }, onDismiss, Modifier.offset(x = 10.dp, y = (-10).dp), filled = false)
            }
            Text(detail, color = toneInk, style = MaterialTheme.typography.bodyMedium)
        }
        PillButton(action, onAct, Modifier.padding(top = 14.dp))
    }
}

private data class AlertText(val title: String, val detail: String, val action: String, val color: Color)

/** La tarjeta que más conviene hoy. Al tocarla se ven las demás y se puede registrar la compra. */
@Composable
internal fun AdviceCard(advice: List<CardAdvice>, modifier: Modifier, onBuy: (Long) -> Unit) {
    val best = advice.first()
    var comparing by rememberSaveable { mutableStateOf(false) }
    Tile(cardFill(best.card), modifier.fillMaxWidth(), onClick = { comparing = true }) {
        Text("Hoy te conviene pagar con", color = toneInk, style = MaterialTheme.typography.titleSmall)
        Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(best.card.cardNickname, color = toneInk, style = MaterialTheme.typography.headlineLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(best.reason(null), color = toneInk, style = MaterialTheme.typography.bodyMedium)
            }
            Icon(SolIcons.Sparkle, null, Modifier.size(48.dp), tint = toneInk)
        }
    }
    if (comparing) SolSheet("Con cuál pagar hoy", { comparing = false }) {
        Text("Primero la que te da más días sin intereses, más recompensas o te ayuda a evitar una comisión.", Modifier.padding(bottom = 14.dp),
            color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            advice.forEachIndexed { index, option ->
                Tile(cardFill(option.card), Modifier.fillMaxWidth(), lit = index == 0, onClick = { comparing = false; onBuy(option.card.id) },
                    onClickLabel = "Registrar una compra con esta tarjeta") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("${option.card.cardNickname} · ${option.card.lastFourDigits}", color = toneInk, style = MaterialTheme.typography.headlineSmall,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(option.reason(null) + " · se paga el ${FormatUtils.formatDayMonth(option.dueDate)}", color = toneInk, style = MaterialTheme.typography.bodyMedium)
                        }
                        Icon(SolIcons.ArrowRight, null, Modifier.size(24.dp), tint = toneInk)
                    }
                }
            }
        }
    }
}

/** Suscripciones, presupuestos y meses que vienen: cada mosaico ya dice cómo vas. */
@Composable
internal fun PlanTiles(plan: PlanningUiState, modifier: Modifier, actions: HomePlanActions) {
    val limit = MoneyMath.sumMajor(plan.budgets.map { it.limit })
    val left = MoneyMath.sumMajor(plan.budgets.map { it.remaining })
    val next = plan.projection.months.drop(1).firstOrNull()?.total ?: 0.0
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TileRow {
            PlanTile("Suscripciones", if (plan.monthlyCost > 0) roundMoney(plan.monthlyCost) else null, if (plan.monthlyCost > 0) "al mes" else "Lo que se cobra solo",
                SolIcons.Subscription, SolLilac, Modifier.weight(1f).fillMaxHeight(), actions.onOpenSubscriptions)
            PlanTile("Presupuestos", if (limit > 0) roundMoney(kotlin.math.abs(left)) else null, if (limit <= 0) "Ponte un tope" else if (left < 0) "te pasaste" else "te quedan",
                SolIcons.Budget, SolMint, Modifier.weight(1f).fillMaxHeight(), actions.onOpenBudgets)
        }
        Tile(SolSky, Modifier.fillMaxWidth(), onClick = actions.onOpenFuture) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text("Próximos meses", color = toneInk, style = MaterialTheme.typography.titleSmall)
                    if (next > 0) BigAmount(roundMoney(next), Modifier.padding(vertical = 3.dp), size = 54.sp, color = toneInk, spoken = money(next))
                    Text(if (next > 0) "ya comprometidos para el que sigue" else "Lo que ya tienes comprometido", color = toneInk, style = MaterialTheme.typography.bodySmall)
                }
                val months = plan.projection.months.take(6).map { it.total }
                val ink = toneInk
                if (next > 0) Canvas(Modifier.size(116.dp, 72.dp)) {
                    val max = months.max().coerceAtLeast(1.0)
                    val w = (size.width - 5 * 4.dp.toPx()) / 6
                    months.forEachIndexed { i, value ->
                        val h = (size.height * (value / max).toFloat()).coerceAtLeast(w)
                        drawRoundRect(ink, Offset(i * (w + 4.dp.toPx()), size.height - h), Size(w, h), CornerRadius(w / 2), alpha = if (i == 1) 1f else .3f)
                    }
                } else Icon(SolIcons.Calendar, null, Modifier.size(48.dp), tint = toneInk)
            }
        }
    }
}

@Composable
private fun PlanTile(label: String, value: String?, detail: String, icon: ImageVector, color: Color, modifier: Modifier, onClick: () -> Unit) =
    Tile(color, modifier.heightIn(min = 156.dp), onClick = onClick) {
        Icon(icon, null, Modifier.size(32.dp), tint = toneInk)
        Column(Modifier.padding(top = 16.dp)) {
            Text(label, color = toneInk, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            if (value != null) BigAmount(value, Modifier.padding(vertical = 3.dp), size = 54.sp, color = toneInk, spoken = value)
            Text(detail, color = toneInk, style = MaterialTheme.typography.bodySmall)
        }
    }
