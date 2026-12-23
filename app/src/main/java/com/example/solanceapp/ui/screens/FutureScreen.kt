package com.example.solanceapp.ui.screens

import androidx.compose.foundation.layout.imePadding
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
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
import com.example.solanceapp.ui.components.CardThumb
import com.example.solanceapp.ui.components.ChartLegend
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MerchantBadge
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.MetricLine
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.RowGroup
import com.example.solanceapp.ui.components.SectionTitle
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.SolDivider
import com.example.solanceapp.ui.components.SolField
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.SolSurface
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.rememberChartProgress
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentInk
import com.example.solanceapp.ui.theme.appear
import com.example.solanceapp.ui.theme.navigationBarInset
import com.example.solanceapp.ui.theme.screenInsets
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.CardCommitment
import com.example.solanceapp.utils.MonthCommitment
import com.example.solanceapp.utils.MsiPlan
import com.example.solanceapp.utils.Projection
import com.example.solanceapp.viewmodel.FutureUiState
import com.example.solanceapp.viewmodel.FutureViewModel
import java.time.YearMonth
import java.time.format.TextStyle

/** Lo que ya se debe en los próximos meses, con un simulador de compras a meses. */
@Composable
fun FutureScreen(viewModel: FutureViewModel, onNavigateBack: () -> Unit, onCardClick: (Long) -> Unit, onPurchaseClick: (Long, Long) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(SolanceDesign.bg).screenInsets().imePadding()) {
        SolTopBar("Próximos meses", onNavigateBack, subtitle = "Lo que ya tienes comprometido")
        when {
            state.isLoading -> LoadingIndicator()
            state.cards.isEmpty() -> MessageState("Aún no hay nada que proyectar", state.error ?: "Agrega una tarjeta y sus compras para ver cuánto pagarás cada mes.",
                icon = SolIcons.Calendar)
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp + navigationBarInset())) {
        if (month != null) {
            item(key = "hero") {
                Column(Modifier.appear(0).padding(horizontal = 24.dp)) {
                    Text("En ${monthTitle(month.month).lowercase()} pagarás", color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall)
                    MoneyDisplay(month.total, integerSize = 44.sp, decimalSize = 22.sp, countUp = false)
                    Text(breakdown(month.regular, month.msi, month.subscriptions), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
                }
            }
            item(key = "chart") {
                SolSurface(Modifier.appear(1).padding(horizontal = 20.dp).padding(top = 16.dp).fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(3, 6, 12).forEach { count -> SolChip("$count meses", range == count, { range = count }) }
                        }
                        MonthBars(months, simulated, index) { selected = it }
                        if (simulated != null) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            ChartLegend("Ya comprometido", accentInk)
                            ChartLegend("Con la compra", SolanceDesign.chartNeutral)
                        }
                        FreeMonth(state.projection)
                    }
                }
            }
            if (month.cards.isNotEmpty()) item(key = "cards") {
                Column(Modifier.animateItem().padding(horizontal = 20.dp).padding(top = 24.dp)) {
                    SectionTitle("Por tarjeta")
                    RowGroup(month.cards, dividerStart = 60) { CommitmentRow(it) { onCardClick(it.card.id) } }
                }
            }
        }
        item(key = "simulator") { Simulator(state, onAmount, onMonths, onCard) }
        val plans = state.projection.plans
        if (plans.isNotEmpty()) item(key = "plans") {
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 24.dp)) {
                SectionTitle("Compras a meses")
                RowGroup(plans) { PlanRow(it) { onPurchaseClick(it.card.id, it.transaction.id) } }
            }
        }
    }
}

@Composable
private fun breakdown(regular: Double, msi: Double, subscriptions: Double): String = listOfNotNull(
    msi.takeIf { it > 0 }?.let { "${money(it)} a meses" },
    regular.takeIf { it > 0 }?.let { "${money(it)} de compras" },
    subscriptions.takeIf { it > 0 }?.let { "${money(it)} de suscripciones" },
).joinToString(" · ").ifEmpty { "Nada comprometido todavía" }

@Composable
private fun FreeMonth(projection: Projection) {
    val last = projection.plans.lastOrNull()?.lastMonth
    Text(
        if (last == null) "No tienes compras a meses. Lo que se ve es de compras normales y suscripciones."
        else "Si no compras nada más a meses, ${monthTitle(last).lowercase()} es tu última mensualidad.",
        color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall,
    )
}

/** Una barra por mes. Con una simulación, el tramo de encima es lo que agregaría la compra. */
@Composable
private fun MonthBars(months: List<MonthCommitment>, simulated: List<MonthCommitment>?, selected: Int, onSelect: (Int) -> Unit) {
    val max = months.indices.maxOf { maxOf(months[it].total, simulated?.getOrNull(it)?.total ?: 0.0) }.coerceAtLeast(1.0)
    val progress = rememberChartProgress(months.size)
    val base = accentInk
    val extra = SolanceDesign.chartNeutral
    val track = SolanceDesign.surfaceAlt
    Row(Modifier.fillMaxWidth().height(170.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        months.forEachIndexed { index, month ->
            val active = index == selected
            val added = ((simulated?.getOrNull(index)?.total ?: month.total) - month.total).coerceAtLeast(0.0)
            val spoken = "${monthTitle(month.month)}: ${money(month.total)}" + if (added > 0) ", y ${money(added)} más con la compra" else ""
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(if (active) SolanceDesign.surfaceAlt else Color.Transparent)
                    .selectable(active) { onSelect(index) }.semantics { contentDescription = spoken }.padding(horizontal = 3.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Canvas(Modifier.weight(1f).widthIn(max = 24.dp).fillMaxWidth()) {
                    val gap = 2.dp.toPx()
                    val radius = CornerRadius(4.dp.toPx())
                    val thin = 3.dp.toPx()
                    var height = if (month.total > 0) (size.height * (month.total / max).toFloat() * progress.value).coerceAtLeast(thin) else 0f
                    // Lo que agrega la compra siempre se nota, aunque sea poco, y la suma nunca se sale de la gráfica.
                    var top = if (added > 0) (size.height * (added / max).toFloat() * progress.value).coerceAtLeast(gap + thin) else 0f
                    if (height + top > size.height) { if (top > height) top = size.height - height else height = size.height - top }
                    if (height > 0) drawRoundRect(base.copy(alpha = if (active) 1f else .72f), Offset(0f, size.height - height), Size(size.width, height), radius)
                    if (top > gap) drawRoundRect(extra, Offset(0f, size.height - height - top), Size(size.width, top - if (height > 0) gap else 0f), radius)
                    if (height <= 0f && added <= 0) drawRoundRect(track, Offset(0f, size.height - 4.dp.toPx()), Size(size.width, 4.dp.toPx()), radius)
                }
                val name = month.month.month.getDisplayName(TextStyle.SHORT, FormatUtils.mexicanLocale).removeSuffix(".")
                Text(if (months.size > 8) name.take(1).uppercase() else name, Modifier.padding(top = 6.dp),
                    color = if (active) SolanceDesign.text else SolanceDesign.textDim, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}

@Composable
private fun CommitmentRow(item: CardCommitment, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().springTap(onClickLabel = "Ver tarjeta", onClick = onClick).heightIn(min = 76.dp).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        CardThumb(item.card.customGradientId)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(item.card.cardNickname, color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Antes del ${FormatUtils.formatDayMonth(item.dueDate)}", color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
        }
        Text(money(item.total), color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun PlanRow(plan: MsiPlan, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().springTap(onClickLabel = "Ver compra", onClick = onClick).heightIn(min = 76.dp).padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        MerchantBadge(plan.transaction.description, plan.transaction.category)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(plan.transaction.description, color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${if (plan.monthsLeft == 1) "Queda 1 mes" else "Quedan ${plan.monthsLeft} meses"} · termina en ${monthTitle(plan.lastMonth).lowercase()}",
                color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(money(plan.monthly), color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium)
            Text("al mes", color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Simulator(state: FutureUiState, onAmount: (String) -> Unit, onMonths: (Int) -> Unit, onCard: (CreditCard) -> Unit) {
    val result = state.simulation
    Column(Modifier.padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            SectionTitle("¿Y si compro algo a meses?")
            Text("Prueba antes de comprar. No se guarda nada.", color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
        }
        SolField(state.input.amount, onAmount, "Precio", Modifier.padding(horizontal = 20.dp), placeholder = "18000", prefix = "$",
            keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done)
        LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf(3, 6, 9, 12, 18, 24)) { SolChip("$it meses", state.input.months == it, { onMonths(it) }) }
        }
        if (state.cards.size > 1) CardChips(state.cards, state.input.cardId, onCard)
        AnimatedVisibility(result != null) {
            if (result != null) SolSurface(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("${money(result.monthly)} al mes", color = SolanceDesign.text, style = MaterialTheme.typography.headlineSmall)
                    MetricLine("Primer pago", monthTitle(result.firstMonth))
                    MetricLine("Queda libre después de", monthTitle(result.lastMonth))
                    SolDivider()
                    MetricLine("${monthTitle(result.firstMonth)} hoy", money(result.before))
                    MetricLine("${monthTitle(result.firstMonth)} con la compra", money(result.after))
                    val peak = result.projection.months.maxByOrNull { it.total }
                    if (peak != null && peak.month != result.firstMonth) MetricLine("Tu mes más pesado, ${monthTitle(peak.month).lowercase()}", money(peak.total))
                    if (result.exceedsCredit) Text("No cabe en el crédito disponible de ${result.card.cardNickname}.", color = SolanceDesign.warning,
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
