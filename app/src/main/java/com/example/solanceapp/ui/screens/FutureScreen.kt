package com.example.solanceapp.ui.screens

import com.example.solanceapp.ui.components.BigAmount
import com.example.solanceapp.ui.components.ColorScreen
import com.example.solanceapp.ui.components.CompactText
import com.example.solanceapp.ui.components.FlatRow
import com.example.solanceapp.ui.components.LocalTone
import com.example.solanceapp.ui.components.SlabShape
import com.example.solanceapp.ui.components.Tile
import com.example.solanceapp.ui.components.TileRow
import com.example.solanceapp.ui.components.cardFill
import com.example.solanceapp.ui.components.fieldAndSheet
import com.example.solanceapp.ui.components.roundMoney
import com.example.solanceapp.ui.components.screenTone
import com.example.solanceapp.ui.components.tick
import com.example.solanceapp.ui.components.toneAction
import com.example.solanceapp.ui.components.toneInk
import com.example.solanceapp.ui.components.toneOnAction
import com.example.solanceapp.ui.components.tonePanel
import com.example.solanceapp.ui.components.toneSoft
import com.example.solanceapp.ui.theme.LocalHideAmounts
import com.example.solanceapp.ui.theme.SolMotion
import com.example.solanceapp.ui.theme.SolSky
import com.example.solanceapp.ui.theme.SolSun
import androidx.compose.foundation.layout.size
import com.example.solanceapp.ui.theme.shrinkToFit
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.lazy.rememberLazyListState
import com.example.solanceapp.ui.theme.AmountStyle
import androidx.compose.foundation.layout.imePadding
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.ui.components.CardChips
import com.example.solanceapp.ui.components.ChartLegend
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MerchantBadge
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.MetricLine
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.SectionTitle
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.SolField
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.rememberChartProgress
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.appear
import com.example.solanceapp.ui.theme.navigationBarInset
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.CardCommitment
import com.example.solanceapp.utils.MonthCommitment
import com.example.solanceapp.utils.MsiPlan
import com.example.solanceapp.utils.Projection
import com.example.solanceapp.viewmodel.FutureUiState
import com.example.solanceapp.viewmodel.FutureViewModel
import java.time.format.TextStyle

/** Lo que ya se debe en los próximos meses, con un simulador de compras a meses. */
@Composable
fun FutureScreen(viewModel: FutureViewModel, onNavigateBack: () -> Unit, onCardClick: (Long) -> Unit, onPurchaseClick: (Long, Long) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ColorScreen("Próximos meses", onNavigateBack, screenTone(SolSky), Modifier.imePadding(), subtitle = "Lo que ya tienes comprometido", bottom = SolanceDesign.bg) {
        when {
            state.isLoading -> LoadingIndicator()
            state.cards.isEmpty() -> MessageState("Aún no hay nada que proyectar", state.error ?: "Agrega una tarjeta y sus compras para ver cuánto pagarás cada mes.")
            else -> FutureContent(state, viewModel::updateAmount, viewModel::updateMonths, viewModel::selectCard, onCardClick, onPurchaseClick)
        }
    }
}

@Composable
internal fun FutureContent(
    state: FutureUiState, onAmount: (String) -> Unit, onMonths: (Int) -> Unit, onCard: (CreditCard) -> Unit,
    onCardClick: (Long) -> Unit, onPurchaseClick: (Long, Long) -> Unit,
) {
    var range by rememberSaveable { mutableIntStateOf(6) }
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    val months = state.projection.months.take(range)
    // Se abre en el primer mes con algo que pagar.
    val index = if (selected in months.indices) selected else months.indexOfFirst { it.total > 0 }.coerceAtLeast(0)
    val month = months.getOrNull(index)
    val simulated = state.simulation?.projection?.months?.take(range)
    val list = rememberLazyListState()
    val field = toneOnAction
    val gutter = Modifier.padding(horizontal = 16.dp)
    LazyColumn(Modifier.fillMaxSize().fieldAndSheet(list, if (month != null) 2 else 0, field, SolanceDesign.bg), list, contentPadding = PaddingValues(bottom = 40.dp + navigationBarInset())) {
        if (month != null) {
            item(key = "hero") {
                Column(Modifier.appear(0).padding(horizontal = 24.dp).padding(top = 6.dp)) {
                    Text("En ${monthTitle(month.month).lowercase()} pagarás", color = toneInk, style = MaterialTheme.typography.titleMedium)
                    MoneyDisplay(month.total, Modifier.padding(vertical = 10.dp), size = 184.sp, countUp = false, cents = false)
                    Text(breakdown(month.regular, month.msi, month.subscriptions), color = toneInk, style = MaterialTheme.typography.titleMedium)
                }
            }
            item(key = "chart") {
                Column(Modifier.appear(1).padding(top = 22.dp, bottom = 28.dp)) {
                    MonthColumns(months, simulated, index, gutter) { selected = it }
                    if (simulated != null) Row(gutter.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        ChartLegend("Ya comprometido", toneInk)
                        ChartLegend("Con la compra", toneInk, dashed = true)
                    }
                    Row(gutter.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(3, 6, 12).forEach { count -> SolChip("$count meses", range == count, { range = count }) }
                    }
                    FreeMonth(state.projection)
                }
            }
        }
        item(key = "cards") {
            Column(Modifier.background(field).clip(SlabShape).background(SolanceDesign.bg).fillMaxWidth().padding(horizontal = 16.dp).padding(top = 26.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CompositionLocalProvider(LocalTone provides null) {
                    if (month != null && month.cards.isNotEmpty()) {
                        SectionTitle("Por tarjeta", Modifier.padding(horizontal = 8.dp))
                        month.cards.chunked(2).forEach { row -> TileRow { row.forEach { CommitmentTile(it, Modifier.weight(1f).fillMaxHeight()) { onCardClick(it.card.id) } } } }
                    }
                    Simulator(state, Modifier.padding(top = 10.dp), onAmount, onMonths, onCard)
                }
            }
        }
        val plans = state.projection.plans
        if (plans.isNotEmpty()) {
            item(key = "plans") { SectionTitle("Compras a meses", Modifier.padding(horizontal = 24.dp).padding(top = 24.dp), color = SolanceDesign.text) }
            items(plans, key = { "plan${it.transaction.id}" }) { plan ->
                CompositionLocalProvider(LocalTone provides null) { PlanRow(plan, Modifier.padding(horizontal = 24.dp)) { onPurchaseClick(plan.card.id, plan.transaction.id) } }
            }
        }
    }
}

@Composable
private fun breakdown(regular: Double, msi: Double, subscriptions: Double): String = listOfNotNull(
    msi.takeIf { it > 0 }?.let { "${roundMoney(it)} a meses" },
    regular.takeIf { it > 0 }?.let { "${roundMoney(it)} de compras" },
    subscriptions.takeIf { it > 0 }?.let { "${roundMoney(it)} de suscripciones" },
).joinToString(" · ").ifEmpty { "Nada comprometido todavía" }

@Composable
private fun FreeMonth(projection: Projection) {
    val last = projection.plans.lastOrNull()?.lastMonth
    Text(
        if (last == null) "No tienes compras a meses. Lo que se ve es de compras normales y suscripciones."
        else "Si no compras nada más a meses, ${monthTitle(last).lowercase()} es tu última mensualidad.",
        Modifier.padding(horizontal = 24.dp).padding(top = 14.dp), color = toneInk, style = MaterialTheme.typography.titleSmall,
    )
}

/** Una columna ancha por mes. Con una simulación, el tramo de encima es lo que agregaría la compra. */
@Composable
private fun MonthColumns(months: List<MonthCommitment>, simulated: List<MonthCommitment>?, selected: Int, modifier: Modifier, onSelect: (Int) -> Unit) {
    val max = months.indices.maxOf { maxOf(months[it].total, simulated?.getOrNull(it)?.total ?: 0.0) }.coerceAtLeast(1.0)
    val progress = rememberChartProgress(months.size)
    val haptics = LocalHapticFeedback.current
    val hidden = LocalHideAmounts.current
    val wide = months.size <= 6
    val line = toneInk
    CompactText {
        Row(modifier.fillMaxWidth().height(224.dp), horizontalArrangement = Arrangement.spacedBy(if (wide) 6.dp else 4.dp)) {
            months.forEachIndexed { index, month ->
                val active = index == selected
                val added = ((simulated?.getOrNull(index)?.total ?: month.total) - month.total).coerceAtLeast(0.0)
                val spoken = "${monthTitle(month.month)}: ${money(month.total)}" + if (added > 0) ", y ${money(added)} más con la compra" else ""
                val fill by animateColorAsState(if (active) toneAction else tonePanel, tween(SolMotion.MEDIUM), label = "monthFill")
                val ink = if (active) toneOnAction else toneInk
                Column(
                    Modifier.weight(1f).fillMaxHeight().selectable(active) { haptics.tick(); onSelect(index) }.clearAndSetSemantics { contentDescription = spoken; this.selected = active; onClick { onSelect(index); true } }
                        .drawBehind {
                            val base = (if (wide) 66.dp else 40.dp).toPx()
                            val room = size.height - base
                            val radius = CornerRadius((if (wide) 22.dp else 12.dp).toPx())
                            val height = base + room * (month.total / max).toFloat() * progress.value
                            val extra = room * (added / max).toFloat() * progress.value
                            // Lo que agrega la compra se ve como un contorno que sube desde la columna.
                            if (added > 0) {
                                val stroke = 2.5.dp.toPx()
                                val top = (size.height - height - extra.coerceAtLeast(8.dp.toPx())).coerceAtLeast(stroke / 2)
                                drawRoundRect(line, Offset(stroke / 2, top), Size(size.width - stroke, size.height - top - stroke / 2), radius, Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))))
                            }
                            drawRoundRect(fill, Offset(0f, size.height - height), Size(size.width, height), radius)
                        }.padding(bottom = 10.dp, start = 3.dp, end = 3.dp),
                    verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val name = month.month.month.getDisplayName(TextStyle.SHORT, FormatUtils.mexicanLocale).removeSuffix(".")
                    if (wide && !hidden) Text(shortAmount(month.total), Modifier.shrinkToFit(), color = ink, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp), maxLines = 1, softWrap = false)
                    Text(if (wide) name else name.take(1).uppercase(), color = ink, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun CommitmentTile(item: CardCommitment, modifier: Modifier, onClick: () -> Unit) {
    Tile(cardFill(item.card), modifier, onClick = onClick, onClickLabel = "Ver tarjeta") {
        Text(item.card.cardNickname, color = toneInk, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        BigAmount(roundMoney(item.total), Modifier.padding(vertical = 6.dp), size = 60.sp, color = toneInk, spoken = money(item.total))
        Text("Antes del ${FormatUtils.formatDayMonth(item.dueDate)}", color = toneInk, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun PlanRow(plan: MsiPlan, modifier: Modifier, onClick: () -> Unit) {
    FlatRow(plan.transaction.description, "${if (plan.monthsLeft == 1) "Queda 1 mes" else "Quedan ${plan.monthsLeft} meses"}, hasta ${monthTitle(plan.lastMonth).lowercase()}", modifier,
        onClick, "Ver compra", leading = { MerchantBadge(plan.transaction.description, plan.transaction.category, fill = cardFill(plan.card)) }) {
        Column(horizontalAlignment = Alignment.End) {
            Text(money(plan.monthly), color = toneInk, style = AmountStyle)
            Text("al mes", color = toneSoft, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Prueba antes de comprar: nada de lo que se escribe aquí se guarda. */
@Composable
private fun Simulator(state: FutureUiState, modifier: Modifier, onAmount: (String) -> Unit, onMonths: (Int) -> Unit, onCard: (CreditCard) -> Unit) {
    val result = state.simulation
    val inset = Modifier.padding(horizontal = 20.dp)
    Tile(SolSun, modifier.fillMaxWidth(), padding = 0.dp) {
        Column(Modifier.padding(vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(inset) {
                Text("¿Y si compro algo a meses?", Modifier.semantics { heading() }, color = toneInk, style = MaterialTheme.typography.headlineLarge)
                Text("Prueba antes de comprar. No se guarda nada.", color = toneInk, style = MaterialTheme.typography.titleSmall)
            }
            SolField(state.input.amount, onAmount, "Precio", Modifier.padding(horizontal = 14.dp), placeholder = "18000", prefix = "$",
                keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done)
            LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(3, 6, 9, 12, 18, 24)) { SolChip("$it meses", state.input.months == it, { onMonths(it) }) }
            }
            if (state.cards.size > 1) CardChips(state.cards, state.input.cardId, onCard)
            AnimatedVisibility(result != null) {
                if (result != null) Column(inset, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${money(result.monthly)} al mes", Modifier.padding(top = 6.dp).shrinkToFit(), color = toneInk, style = MaterialTheme.typography.displaySmall, maxLines = 1, softWrap = false)
                    MetricLine("Primer pago", monthTitle(result.firstMonth))
                    MetricLine("Queda libre después de", monthTitle(result.lastMonth))
                    MetricLine("${monthTitle(result.firstMonth)} hoy", money(result.before))
                    MetricLine("${monthTitle(result.firstMonth)} con la compra", money(result.after))
                    val peak = result.projection.months.maxByOrNull { it.total }
                    if (peak != null && peak.month != result.firstMonth) MetricLine("Tu mes más pesado, ${monthTitle(peak.month).lowercase()}", money(peak.total))
                    if (result.exceedsCredit) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(SolIcons.Warning, null, Modifier.size(26.dp), tint = toneInk)
                        Text("No cabe en el crédito disponible de ${result.card.cardNickname}.", color = toneInk, style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }
}
