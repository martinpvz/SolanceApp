package com.example.solanceapp.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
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
import com.example.solanceapp.ui.components.CardThumb
import com.example.solanceapp.ui.components.ExpenseSwipe
import com.example.solanceapp.ui.components.IconBadge
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.MerchantBadge
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.PillButton
import com.example.solanceapp.ui.components.RowGroup
import com.example.solanceapp.ui.components.SectionTitle
import com.example.solanceapp.ui.components.SolDivider
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.SolSheet
import com.example.solanceapp.ui.components.SolSurface
import com.example.solanceapp.ui.components.SolanceTxRow
import com.example.solanceapp.ui.components.TextLink
import com.example.solanceapp.ui.components.cardAccent
import com.example.solanceapp.ui.components.changeText
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.components.tick
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.SolMotion
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentInk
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

/**
 * Los últimos siete días. Tocar un día muestra ahí mismo sus compras; "Ver todo" es lo único
 * que lleva a Movimientos. Cada compra es un elemento de [list]: se crean de una en una al bajar.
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
    item(key = "week") {
        Column(Modifier.appear(5, list).padding(horizontal = 20.dp).padding(top = 24.dp)) {
            SectionTitle("Tu semana", trailing = { TextLink("Ver todo", onSeeAll) })
            if (week.days.isNotEmpty()) Column(
                Modifier.fillMaxWidth().clip(groupShape(first = true, last = false)).background(SolanceDesign.surface)
                    .padding(horizontal = 20.dp).padding(top = 20.dp, bottom = 12.dp),
            ) {
                Text(
                    when {
                        day == null -> "Gastaste en 7 días"
                        day.date == today -> "Gastaste hoy"
                        else -> FormatUtils.formatWeekdayDate(day.date.toMillis()).replaceFirstChar(Char::titlecase)
                    },
                    color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall,
                )
                MoneyDisplay(day?.total ?: week.total, integerSize = 34.sp, decimalSize = 17.sp, countUp = false)
                WeekComparison(week, day)
                WeekBars(week.days, day, today, Modifier.padding(top = 16.dp)) { tapped ->
                    onSelect(tapped.date.toEpochDay().takeIf { it != selected })
                }
            }
        }
    }
    if (items.isEmpty()) item(key = "week-empty") {
        Box(Modifier.animateItem().padding(horizontal = 20.dp).fillMaxWidth().clip(groupShape(first = false, last = true)).background(SolanceDesign.surface)) {
            SolDivider(Modifier.padding(horizontal = 16.dp))
            Text("No compraste nada este día.", Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
        }
    }
    itemsIndexed(items, key = { _, it -> "week-${it.transaction.id}" }, contentType = { _, _ -> "tx" }) { index, item ->
        Box(
            Modifier.animateItem().appear(5, list).padding(horizontal = 20.dp)
                .clip(groupShape(first = index == 0 && week.days.isEmpty(), last = index == items.lastIndex)).background(SolanceDesign.surface),
        ) {
            RecentRow(item, showDate = day == null, dividerStart = if (index == 0) 16.dp else 74.dp) { onTxClick(item.card.id, item.transaction.id) }
        }
    }
}

@Composable
private fun RecentRow(item: RecentTx, showDate: Boolean, dividerStart: Dp, onClick: () -> Unit) {
    val tx = item.transaction
    ExpenseSwipe(tx, item.allocation.remainingAmount) { actions ->
        Box(Modifier.padding(horizontal = 16.dp)) {
            SolanceTxRow(
                description = tx.description, category = tx.category, dateMillis = tx.date, amount = tx.amount,
                cardAccent = cardAccent(item.card.customGradientId), cardLast4 = item.card.lastFourDigits,
                modifier = actions,
                remainingAmount = item.allocation.remainingAmount,
                isMsi = tx.isInstallment,
                msiPaid = InstallmentManager.fullyPaidMonths(tx, item.allocation.totalPaid, item.allocation.refunded),
                msiMonths = tx.installmentMonths,
                isPaid = item.allocation.remainingAmount <= 0.0,
                isReserved = tx.markedAsPaid && item.allocation.remainingAmount > 0.0,
                showDate = showDate,
                onClick = onClick,
            )
        }
        SolDivider(Modifier.padding(start = dividerStart, end = 16.dp))
    }
}

@Composable
private fun WeekComparison(week: WeekActivity, day: DayActivity?) {
    val change = if (week.previousTotal > 0) (week.total / week.previousTotal - 1) * 100 else null
    val up = change != null && change > 0
    Row(Modifier.heightIn(min = 22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (day == null && change != null && abs(change) >= 1) Icon(
            if (up) SolIcons.TrendUp else SolIcons.TrendDown, null, Modifier.size(16.dp),
            tint = if (up) SolanceDesign.warning else SolanceDesign.positive,
        )
        Text(
            when {
                day != null -> if (day.items.size == 1) "1 compra" else "${day.items.size} compras"
                change == null -> "Toca un día para ver sus compras"
                else -> changeText(week.total, week.previousTotal, "la semana anterior")
            },
            color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun WeekBars(days: List<DayActivity>, selected: DayActivity?, today: LocalDate, modifier: Modifier, onTap: (DayActivity) -> Unit) {
    val max = days.maxOf { it.total }.coerceAtLeast(1.0)
    val progress = rememberChartProgress(Unit)
    val haptics = LocalHapticFeedback.current
    val color = accentInk
    val track = SolanceDesign.surfaceAlt
    Row(modifier.fillMaxWidth().height(116.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        days.forEach { day ->
            val active = day.date == selected?.date
            val strength by animateFloatAsState(if (selected == null || active) 1f else .32f, tween(SolMotion.MEDIUM), label = "dayBar")
            val name = day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, FormatUtils.mexicanLocale).removeSuffix(".")
            val description = "${FormatUtils.formatWeekdayDate(day.date.toMillis())}: ${money(day.total)}"
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp))
                    .background(if (active) SolanceDesign.surfaceAlt else Color.Transparent)
                    .selectable(active) { haptics.tick(); onTap(day) }
                    .semantics { contentDescription = description }.padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Canvas(Modifier.weight(1f).widthIn(max = 22.dp).fillMaxWidth(.62f)) {
                    val height = if (day.total <= 0) 4.dp.toPx() else (size.height * (day.total / max).toFloat() * progress.value).coerceAtLeast(6.dp.toPx())
                    drawRoundRect(
                        if (day.total > 0) color.copy(alpha = strength) else if (active) color.copy(alpha = .3f) else track,
                        Offset(0f, size.height - height), Size(size.width, height), CornerRadius(minOf(6.dp.toPx(), height / 2)),
                    )
                }
                Text(
                    if (day.date == today) "hoy" else name,
                    color = if (active || day.date == today) SolanceDesign.text else SolanceDesign.textDim,
                    style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false,
                )
            }
        }
    }
}

/** Compras detectadas que esperan una decisión. Muestra pocas: el resto vive en Por revisar. */
@Composable
internal fun ReviewSection(
    pending: List<PendingPurchase>,
    modifier: Modifier = Modifier,
    onOpenAll: () -> Unit,
    onReview: (PendingPurchase) -> Unit,
    onSave: (PendingPurchase) -> Unit,
) {
    Column(modifier.padding(horizontal = 20.dp).padding(top = 24.dp)) {
        SectionTitle("Por revisar", trailing = { TextLink(if (pending.size == 1) "Abrir" else "Ver las ${pending.size}", onOpenAll) })
        RowGroup(pending.take(2)) { item ->
            val purchase = item.purchase
            Row(
                Modifier.fillMaxWidth().springTap(onClickLabel = "Revisar compra") { onReview(item) }.heightIn(min = 76.dp).padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MerchantBadge(purchase.merchant, purchase.category)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(purchase.merchant, color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(detectedAmount(item), color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                }
                if (item.canSave && item.duplicateOf == null) PillButton("Guardar", { onSave(item) }, icon = SolIcons.Check)
                else PillButton("Revisar", { onReview(item) }, tonal = true)
            }
        }
    }
}

@Composable
internal fun detectedAmount(item: PendingPurchase): String =
    if (item.purchase.isMxn) money(item.purchase.amount) else "${money(item.purchase.amount)} ${item.purchase.currencyCode}"

/** Lo que hay que pagar de una tarjeta. La fila abre la tarjeta; pagar es siempre el botón. */
@Composable
internal fun PaymentDueRow(entry: DashboardCard, today: LocalDate, onOpen: () -> Unit, onPay: () -> Unit) {
    val statement = entry.financials.nextStatement
    val days = FormatUtils.daysUntil(statement.period.paymentDueDate, today)
    val owes = MoneyMath.toMinor(statement.amountToAvoidInterest) > 0
    val urgent = owes && days <= 3
    Row(
        Modifier.fillMaxWidth().springTap(onClickLabel = "Ver tarjeta", onClick = onOpen).heightIn(min = 88.dp).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        CardThumb(entry.card.customGradientId)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(entry.card.cardNickname, color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (owes) money(statement.amountToAvoidInterest) else "Nada por pagar", color = SolanceDesign.text,
                style = MaterialTheme.typography.titleLarge, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (urgent) Icon(SolIcons.Warning, null, Modifier.size(14.dp), tint = SolanceDesign.warning)
                Text(
                    listOfNotNull(
                        FormatUtils.relativeDays(days).replaceFirstChar(Char::titlecase),
                        FormatUtils.formatDayMonth(statement.period.paymentDueDate),
                        "estimado".takeIf { owes && !statement.isClosed },
                    ).joinToString(" · "),
                    color = if (urgent) SolanceDesign.warning else SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall, maxLines = 1,
                )
            }
        }
        if (owes) PillButton("Pagar", onPay)
    }
}

/** Última página del carrusel: invita a agregar otra tarjeta. */
@Composable
internal fun AddCardPage(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val line = SolanceDesign.lineStrong
    Box(
        modifier.springTap(onClick = onClick).clip(RoundedCornerShape(24.dp)).background(SolanceDesign.surface.copy(alpha = .6f)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val inset = 1.dp.toPx()
            drawRoundRect(
                line, Offset(inset, inset), Size(size.width - inset * 2, size.height - inset * 2), CornerRadius(24.dp.toPx()),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 7.dp.toPx())),
                ),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(LocalAccent.current), contentAlignment = Alignment.Center) {
                Icon(SolIcons.Add, null, Modifier.size(24.dp), tint = SolanceDesign.onAccent)
            }
            Text("Agregar otra tarjeta", color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** Avisos que piden una decisión: cada uno con su acción y la opción de quitarlo. */
@Composable
internal fun AlertSection(alerts: List<HomeAlert>, modifier: Modifier, title: String, gutter: Dp, onAct: (HomeAlert) -> Unit, onDismiss: (HomeAlert) -> Unit) {
    Column(modifier.padding(horizontal = gutter).padding(top = 24.dp)) {
        SectionTitle(title)
        RowGroup(alerts.take(3)) { alert ->
            val (icon, title, detail, action) = when (alert) {
                is HomeAlert.Price -> AlertText(SolIcons.TrendUp, "${alert.rise.expense.description} ${alert.rise.change}",
                    "De ${money(alert.rise.expense.amount)} a ${money(alert.rise.newAmount)}", "Actualizar")
                is HomeAlert.Duplicate -> AlertText(SolIcons.Warning, "¿Cobro doble en ${alert.purchase.description}?",
                    "Dos veces ${money(alert.purchase.amount)} · ${alert.card.lastFourDigits}", "Ver")
                is HomeAlert.Fee -> AlertText(SolIcons.Calendar, "Evita la comisión de ${alert.card.cardNickname}",
                    "Gasta ${money(alert.progress.missing)} más antes del ${FormatUtils.formatDayMonth(alert.progress.deadline.toMillis())}", "Ver")
                HomeAlert.Detection -> AlertText(SolIcons.BellRinging, "Ya no se detectan tus compras",
                    "Android quitó el permiso para leer avisos", "Activar")
                is HomeAlert.Backup -> AlertText(SolIcons.Shield, if (alert.days == null) "Sin respaldo" else "Respaldo de hace ${alert.days} días",
                    "Protege tus datos", "Hacerlo")
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 76.dp).padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconBadge(icon, if (alert is HomeAlert.Backup) accentInk else SolanceDesign.warning)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(detail, color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PillButton(action, { onAct(alert) })
                    IconBtn(SolIcons.Close, when (alert) {
                        is HomeAlert.Duplicate -> "Está bien, no es doble"
                        HomeAlert.Detection -> "Dejar de detectar compras"
                        else -> "Omitir"
                    }, { onDismiss(alert) }, Modifier.width(36.dp), filled = false, tint = SolanceDesign.textDim)
                }
            }
        }
    }
}

private data class AlertText(val icon: ImageVector, val title: String, val detail: String, val action: String)

/** La tarjeta que más conviene hoy. Al tocarla se ven las demás y se puede registrar la compra. */
@Composable
internal fun AdviceCard(advice: List<CardAdvice>, modifier: Modifier, onBuy: (Long) -> Unit) {
    val best = advice.first()
    var comparing by rememberSaveable { mutableStateOf(false) }
    SolSurface(modifier.fillMaxWidth(), onClick = { comparing = true }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            CardThumb(best.card.customGradientId)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Hoy te conviene pagar con", color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall)
                Text("${best.card.cardNickname} · ${best.card.lastFourDigits}", color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(best.reason(null), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
            }
            Icon(SolIcons.Next, null, Modifier.size(16.dp), tint = SolanceDesign.textDim)
        }
    }
    if (comparing) SolSheet("Con cuál pagar hoy", { comparing = false }) {
        Text("Primero la que te da más días sin intereses, más cashback o te ayuda a evitar una comisión.", Modifier.padding(bottom = 8.dp),
            color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
        advice.forEachIndexed { index, option ->
            if (index > 0) SolDivider(Modifier.padding(start = 60.dp))
            Row(
                Modifier.fillMaxWidth().springTap(onClickLabel = "Registrar una compra con esta tarjeta") { comparing = false; onBuy(option.card.id) }
                    .heightIn(min = 72.dp).padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                CardThumb(option.card.customGradientId)
                Column(Modifier.weight(1f)) {
                    Text("${option.card.cardNickname} · ${option.card.lastFourDigits}", color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(option.reason(null) + " · se paga el ${FormatUtils.formatDayMonth(option.dueDate)}", color = SolanceDesign.textDim,
                        style = MaterialTheme.typography.bodySmall)
                }
                Icon(SolIcons.Purchase, null, Modifier.size(20.dp), tint = accentInk)
            }
        }
    }
}
