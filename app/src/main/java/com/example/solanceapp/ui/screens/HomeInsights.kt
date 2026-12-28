package com.example.solanceapp.ui.screens

import com.example.solanceapp.ui.components.rewardNumber
import com.example.solanceapp.utils.RewardsCalculator
import com.example.solanceapp.ui.theme.SolLime
import androidx.compose.ui.unit.coerceAtLeast
import com.example.solanceapp.ui.components.FillPill
import com.example.solanceapp.ui.components.FillTile
import com.example.solanceapp.ui.components.SelectSheet
import com.example.solanceapp.ui.components.StatTile
import com.example.solanceapp.ui.components.Tile
import com.example.solanceapp.ui.components.TileRow
import com.example.solanceapp.ui.components.cardFill
import com.example.solanceapp.ui.components.categoryIcon
import com.example.solanceapp.ui.components.roundMoney
import com.example.solanceapp.ui.components.toneAction
import com.example.solanceapp.ui.components.toneInk
import com.example.solanceapp.ui.components.toneOnAction
import com.example.solanceapp.ui.components.tonePanel
import com.example.solanceapp.ui.theme.SolLilac
import com.example.solanceapp.ui.theme.SolMint
import com.example.solanceapp.ui.theme.SolOrange
import com.example.solanceapp.ui.theme.SolPink
import com.example.solanceapp.ui.theme.SolSky
import com.example.solanceapp.ui.theme.SolSun
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import com.example.solanceapp.ui.theme.solBrand
import com.example.solanceapp.ui.theme.shrinkToFit
import com.example.solanceapp.ui.theme.rememberChartProgress
import com.example.solanceapp.ui.theme.navigationBarInset
import com.example.solanceapp.ui.theme.fieldTrack
import com.example.solanceapp.ui.theme.fieldColor
import com.example.solanceapp.ui.theme.StatusBarOver
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.components.tick
import com.example.solanceapp.ui.components.emptyField
import com.example.solanceapp.ui.components.SlabShape
import com.example.solanceapp.ui.components.MoneyDisplay
import com.example.solanceapp.ui.components.EmptyScreen
import com.example.solanceapp.ui.components.CompactText
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.ui.components.DialogSystemBars
import com.example.solanceapp.ui.components.changeText
import com.example.solanceapp.utils.Projection
import java.time.temporal.ChronoUnit
import java.time.format.DateTimeFormatter
import java.time.YearMonth
import java.time.LocalDate
import com.example.solanceapp.utils.BudgetStatus
import com.example.solanceapp.ui.theme.SolMotion
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import com.example.solanceapp.ui.components.TextLink
import com.example.solanceapp.ui.components.SectionTitle
import com.example.solanceapp.ui.components.SolIcons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.CategoryBreakdown
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MetricLine
import com.example.solanceapp.ui.components.MonthlyChart
import com.example.solanceapp.ui.components.PaceChart
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.components.formatPercent
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.LocalHideAmounts
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.utils.DashboardSummary
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.utils.MonthlyActivity
import com.example.solanceapp.viewmodel.CardsViewModel

/** Pestaña de análisis. */
@Composable
fun AnalysisScreen(
    viewModel: CardsViewModel,
    onMovements: () -> Unit,
    onCardClick: (Long) -> Unit,
    onPay: (Long) -> Unit = {},
    budgets: List<BudgetStatus> = emptyList(),
    onOpenBudgets: (() -> Unit)? = null,
    projection: Projection = Projection(),
    actions: AnalysisActions? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    val empty = state.cards.isEmpty() && !state.isLoading
    val field = if (empty) emptyField else fieldColor
    StatusBarOver(field, field.takeIf { empty })
    Column(
        Modifier.fillMaxSize().background(field)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
    ) {
        var picking by rememberSaveable { mutableStateOf(false) }
        SolTopBar(if (empty) "Análisis" else monthTitle(state.month), onBack = null, ink = if (empty && !SolanceDesign.isDark) SolInk else Color.White) {
            if (!empty && (state.oldestMonth < YearMonth.now() || !state.dashboard.isCurrentMonth)) IconBtn(SolIcons.Filter, "Elegir mes", { picking = true }, filled = false, tint = Color.White)
        }
        if (picking) SelectSheet(
            "¿Qué mes quieres ver?", generateSequence(YearMonth.now()) { it.minusMonths(1) }.takeWhile { it >= state.oldestMonth }.toList(), state.month,
            viewModel::selectMonth, { picking = false }, { if (it == YearMonth.now()) "Este mes" else monthTitle(it) },
        )
        var months by rememberSaveable { mutableIntStateOf(6) }
        when {
            state.isLoading && state.cards.isEmpty() -> LoadingIndicator()
            state.cards.isEmpty() -> EmptyScreen("Aún no hay", "qué contar",
                "Cuando agregues una tarjeta y registres compras, aquí verás en qué gastas y cuánto debes.", null, {})
            // El desplazamiento y el rango elegido son de la pantalla: cambiar de mes no regresa al principio.
            else -> DashboardColumn { height -> AnimatedContent(
                state.dashboard, contentKey = { it.monthLabel },
                transitionSpec = { fadeIn(tween(SolMotion.MEDIUM, 40)) togetherWith fadeOut(tween(SolMotion.SHORT)) }, label = "analysisMonth",
            ) { summary ->
                AnalysisContent(summary, onMovements, onCardClick, state.today, onPay, budgets, onOpenBudgets, state.month, months, { months = it }, projection, actions,
                    onMonth = viewModel::selectMonth.takeIf { state.oldestMonth < YearMonth.now() || !state.dashboard.isCurrentMonth }, bottom = SolanceDesign.tabBarSpace + navigationBarInset(), height = height)
            } }
        }
    }
}

/** El mismo análisis como ventana, cuando no hay navegación disponible. */
@Composable
internal fun ConsumptionSheet(
    summary: DashboardSummary,
    onDismiss: () -> Unit,
    onMovements: () -> Unit,
    onCardClick: (Long) -> Unit = {},
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        DialogSystemBars(fieldColor)
        Column(Modifier.fillMaxSize().background(fieldColor).windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag("financial-dashboard-header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconBtn(SolIcons.Back, "Cerrar panorama", onDismiss, filled = false, tint = Color.White)
                Column {
                    Text("Panorama financiero", color = Color.White, style = MaterialTheme.typography.headlineSmall)
                    Text(summary.monthLabel.replaceFirstChar(Char::titlecase), color = Color.White.copy(alpha = .84f),
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            var months by rememberSaveable { mutableIntStateOf(6) }
            DashboardColumn { AnalysisContent(summary, onMovements, onCardClick, months = months, onMonths = { months = it }, height = it) }
        }
    }
}

@Composable
private fun DashboardColumn(content: @Composable (Dp) -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val height = maxHeight
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("financial-dashboard")) { content(height) }
}

/** El mes en grande y cada mes como una columna. Tocar una columna lleva a ese mes. */
@Composable
private fun MonthHero(summary: DashboardSummary, selected: YearMonth, onMonth: ((YearMonth) -> Unit)?) {
    val previous = summary.previousComparableTotal
    val before = selected.minusMonths(1).format(DateTimeFormatter.ofPattern("MMMM", FormatUtils.mexicanLocale))
    val difference = MoneyMath.toMinor(summary.monthTotal) - MoneyMath.toMinor(previous)
    Column(Modifier.fillMaxWidth()) {
        MoneyDisplay(summary.monthTotal, Modifier.padding(horizontal = 24.dp).padding(top = 6.dp), size = 184.sp, color = solBrand.pop, cents = false)
        Text(
            when {
                previous <= 0 -> "Gastaste en ${summary.monthLabel.substringBefore(' ').lowercase()}"
                difference == 0L -> "Igual que en $before"
                else -> "${roundMoney(MoneyMath.fromMinor(kotlin.math.abs(difference)))} ${if (difference > 0) "más" else "menos"} que en $before" + if (summary.isCurrentMonth) " a esta fecha" else ""
            },
            Modifier.padding(horizontal = 26.dp).padding(top = 8.dp), color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
        )
        val monthsAgo = ChronoUnit.MONTHS.between(selected, YearMonth.now()).toInt()
        val skip = if (monthsAgo >= 6) monthsAgo else 0
        val series = summary.activity.dropLast(skip).takeLast(6)
        if (series.size > 1) MonthBars(series, series.lastIndex - (monthsAgo - skip)) { index ->
            onMonth?.invoke(YearMonth.now().minusMonths((skip + series.lastIndex - index).toLong()))
        } else Box(Modifier.height(66.dp))
    }
}

@Composable
private fun MonthBars(series: List<MonthlyActivity>, selected: Int, onSelect: (Int) -> Unit) {
    val max = series.maxOf { it.purchases }.coerceAtLeast(1.0)
    val progress = rememberChartProgress(series.size)
    val hidden = LocalHideAmounts.current
    val haptics = LocalHapticFeedback.current
    CompactText {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(top = 20.dp).height(232.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            series.forEachIndexed { index, month ->
                val active = index == selected
                val fill by animateColorAsState(if (active) solBrand.pop else fieldTrack, tween(SolMotion.MEDIUM), label = "monthFill")
                val ink = if (active) SolInk else Color.White
                val spoken = "${month.label}: compras ${money(month.purchases)}, pagos ${money(month.payments)}"
                Column(
                    Modifier.weight(1f)
                        // Aun sin gasto, la columna tiene lugar para su nombre.
                        .layout { measurable, constraints ->
                            val least = 100.dp.toPx()
                            val height = (least + (constraints.maxHeight - least) * (month.purchases / max).toFloat() * progress.value).toInt()
                            val placed = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                            layout(placed.width, height) { placed.place(0, 0) }
                        }
                        .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)).background(fill)
                        .selectable(active) { haptics.tick(); onSelect(index) }.clearAndSetSemantics { contentDescription = spoken; this.selected = active; onClick { onSelect(index); true } }
                        .padding(top = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (!hidden) Text(shortAmount(month.purchases), Modifier.padding(horizontal = 4.dp).shrinkToFit(), color = ink, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp, lineHeight = 24.sp), maxLines = 1)
                    Text(month.label.take(3).lowercase(), color = ink, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                }
            }
        }
    }
}

/** "850", "10.6k" o "1.2M": cabe en una columna. */
internal fun shortAmount(value: Double): String = when {
    value >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM", value / 1_000_000)
    value >= 1_000 -> String.format(java.util.Locale.US, "%.1fk", value / 1_000)
    else -> String.format(java.util.Locale.US, "%.0f", value)
}

@Composable
private fun AnalysisContent(
    summary: DashboardSummary,
    onMovements: () -> Unit,
    onCardClick: (Long) -> Unit,
    today: LocalDate = LocalDate.now(),
    onPay: ((Long) -> Unit)? = null,
    budgets: List<BudgetStatus> = emptyList(),
    onOpenBudgets: (() -> Unit)? = null,
    selectedMonth: YearMonth = YearMonth.now(),
    months: Int,
    onMonths: (Int) -> Unit,
    projection: Projection = Projection(),
    actions: AnalysisActions? = null,
    onMonth: ((YearMonth) -> Unit)? = null,
    bottom: Dp = 32.dp,
    /** Alto visible: con poco contenido la hoja llega de todos modos hasta abajo. */
    height: Dp = 0.dp,
) {
    val current = summary.isCurrentMonth
    val monthName = summary.monthLabel.substringBefore(' ')
    var definitions by rememberSaveable { mutableStateOf(false) }
    // Las columnas de los meses salen de atrás de la hoja.
    Column(verticalArrangement = Arrangement.spacedBy((-40).dp)) {
    MonthHero(summary, selectedMonth, onMonth)
    Column(
        Modifier.fillMaxWidth().heightIn(min = (height - 300.dp).coerceAtLeast(0.dp)).clip(SlabShape).background(SolanceDesign.bg).padding(horizontal = 16.dp).padding(top = 26.dp, bottom = bottom),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SectionTitle("En qué se fue", Modifier.padding(horizontal = 8.dp))
        CategoryBreakdown(summary.categories)

        PaceTile(summary, Modifier.padding(top = 18.dp))

        TileRow {
            val half = Modifier.weight(1f).fillMaxHeight()
            StatTile(SolIcons.Store, summary.purchaseCount.toString(),
                (if (summary.purchaseCount == 1) "compra" else "compras") + if (summary.refundsThisMonth > 0) ", ya sin ${roundMoney(summary.refundsThisMonth)} devueltos" else "", SolPink, half, size = 84)
            StatTile(SolIcons.Payment, roundMoney(summary.paymentsThisMonth), if (current) "pagaste este mes" else "pagaste en $monthName", SolMint, half, size = 84)
        }

        if (summary.rewards.isNotEmpty()) {
            SectionTitle("Lo que ganaste", Modifier.padding(horizontal = 8.dp).padding(top = 18.dp))
            val colors = listOf(SolSky, SolLilac, SolLime, SolMint)
            val hidden = LocalHideAmounts.current
            summary.rewards.filter { RewardsCalculator.isAny(it.kind, it.year) }.withIndex().chunked(2).forEach { pair ->
                TileRow {
                    pair.forEach { (index, reward) ->
                        StatTile(SolIcons.Gift, rewardNumber(reward.kind, reward.amount),
                            RewardsCalculator.label(reward, hidden) + if (hidden) "" else "\n${rewardNumber(reward.kind, reward.year)} en ${selectedMonth.year}",
                            colors[index % colors.size], Modifier.weight(1f).fillMaxHeight(), size = 84)
                    }
                }
            }
            Text(if (summary.rewards.any { it.missingRate }) "Faltan compras por contar: conéctate a internet un momento para saber a cuánto está el dólar." else REWARDS_NOTE, Modifier.padding(horizontal = 8.dp), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
        }

        if (current && onOpenBudgets != null) {
            SectionTitle("Presupuestos", Modifier.padding(horizontal = 8.dp).padding(top = 18.dp)) { TextLink(if (budgets.isEmpty()) "Agregar" else "Ver todos", onOpenBudgets) }
            if (budgets.isEmpty()) Text("Ponle un tope a una categoría y te avisamos antes de pasarte.", Modifier.padding(horizontal = 8.dp), color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall)
            // Las tres más cerca de su tope; el resto está en Presupuestos.
            budgets.take(3).forEach { status ->
                FillPill(status.category, formatPercent(status.progress * 100.0), status.progress, budgetColor(status), icon = categoryIcon(status.category),
                    detail = if (status.remaining < 0) "Te pasaste por ${money(-status.remaining)}" else "Quedan ${money(status.remaining)}", onClick = onOpenBudgets, onClickLabel = "Ver presupuestos")
            }
        }

        if (current && actions != null && projection.months.any { it.total > 0 }) FutureTile(projection, actions.onOpenFuture)

        if (actions != null && current && summary.owedBy.isNotEmpty()) {
            SectionTitle("Te deben", Modifier.padding(horizontal = 8.dp).padding(top = 18.dp))
            val top = summary.owedBy.maxOf { it.second }.coerceAtLeast(1.0)
            var everyone by rememberSaveable { mutableStateOf(false) }
            summary.owedBy.take(if (everyone) Int.MAX_VALUE else 5).forEach { (name, amount) ->
                FillPill(name, money(amount), (amount / top).toFloat(), SolSun, icon = SolIcons.User, onClick = { actions.onOpenPerson(name) }, onClickLabel = "Ver lo que debe")
            }
            if (summary.owedBy.size > 5 && !everyone) TextLink("Ver a las ${summary.owedBy.size} personas", { everyone = true })
        }

        if (actions != null && summary.tags.isNotEmpty()) {
            SectionTitle("Etiquetas", Modifier.padding(horizontal = 8.dp).padding(top = 18.dp))
            val top = summary.tags.maxOfOrNull { it.amount }?.coerceAtLeast(1.0) ?: 1.0
            summary.tags.take(6).forEach { tag ->
                FillPill("#${tag.label}", money(tag.amount), (tag.amount / top).toFloat() * .8f, SolSky, onClick = { actions.onSearch("#${tag.label}") }, onClickLabel = "Ver compras")
            }
        }

        Tile(SolSun, Modifier.fillMaxWidth().padding(top = 18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Compras frente a pagos", Modifier.semantics { heading() }, color = toneInk, style = MaterialTheme.typography.headlineLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(3, 6, 12).forEach { count -> SolChip("$count meses", months == count, { onMonths(count) }) }
                }
                val monthsAgo = ChronoUnit.MONTHS.between(selectedMonth, YearMonth.now()).toInt()
                // El mes elegido siempre queda dentro de lo que se muestra.
                val hidden = if (monthsAgo >= months) monthsAgo else 0
                MonthlyChart(
                    summary.activity.ifEmpty { summary.months.map { MonthlyActivity(it.label, it.amount, 0.0) } }.dropLast(hidden).takeLast(months),
                    monthsAgo = monthsAgo - hidden,
                )
            }
        }

        // Lo que se debe hoy no pertenece a un mes pasado.
        if (current) PositionTile(summary)

        if (current && summary.cards.isNotEmpty()) {
            SectionTitle("Crédito por tarjeta", Modifier.padding(horizontal = 8.dp).padding(top = 18.dp))
            summary.cards.sortedByDescending { it.financials.usagePercentage }.forEach { entry ->
                val limited = entry.card.creditLimit > 0
                FillPill("${entry.card.cardNickname} · ${entry.card.lastFourDigits}", if (limited) formatPercent(entry.financials.usagePercentage.toDouble()) else "Sin límite",
                    entry.financials.usagePercentage / 100f, cardFill(entry.card), detail = money(entry.financials.currentBalance) + if (limited) " de ${money(entry.card.creditLimit)}" else "",
                    onClick = { onCardClick(entry.card.id) }, onClickLabel = "Ver tarjeta")
            }
            SectionTitle("Fechas de pago", Modifier.padding(horizontal = 8.dp).padding(top = 18.dp))
            PaymentTiles(summary.cards.sortedBy { it.financials.nextStatement.period.paymentDueDate }, today, onOpen = onCardClick, onPay = { onPay?.invoke(it) ?: onCardClick(it) })
        }

        SectionTitle("Tus hábitos", Modifier.padding(horizontal = 8.dp).padding(top = 18.dp))
        TileRow {
            val half = Modifier.weight(1f).fillMaxHeight()
            StatTile(null, roundMoney(summary.averagePurchase), "tu compra promedio", SolOrange, half, size = 60, minHeight = 116)
            StatTile(null, roundMoney(summary.medianPurchase), "lo que sueles gastar", SolLilac, half, size = 60, minHeight = 116)
        }
        StatTile(null, roundMoney(summary.largestPurchase), if (current) "tu compra más alta del mes" else "tu compra más alta de $monthName", SolSky, Modifier.fillMaxWidth(), size = 96, minHeight = 0)

        BigButton("Explorar movimientos", onMovements, Modifier.fillMaxWidth().padding(top = 18.dp))
        if (actions != null) BigButton("Descargar resumen de $monthName", { actions.onExport(selectedMonth) }, Modifier.fillMaxWidth(), icon = SolIcons.Export, outlined = true)
        TextLink(if (definitions) "Ocultar cómo se calculan" else "Cómo se calculan las métricas", { definitions = !definitions }, Modifier.align(Alignment.CenterHorizontally))
        AnimatedVisibility(definitions) {
            Text(
                "Datos locales de tus tarjetas. Los meses siguen la zona horaria del teléfono. Las compras a meses cuentan una vez, por su importe total; los pagos son abonos, no ingresos. Las devoluciones se descuentan de su compra y las bonificaciones de su categoría; ninguna cuenta como pago. El mes actual se compara hasta el mismo día del anterior, o su último día si es más corto. Lo que sueles gastar es la mediana, la compra de en medio: no se distorsiona con una compra grande aislada. Los saldos por compra reparten los pagos generales y específicos; los saldos a favor se aplican a la tarjeta. Los periodos sin registros se muestran en cero.",
                Modifier.padding(horizontal = 8.dp), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall,
            )
        }
    }
    }
}

@Composable
private fun PaceTile(summary: DashboardSummary, modifier: Modifier) {
    val previous = summary.previousComparableTotal
    val change = if (previous > 0) (summary.monthTotal / previous - 1) * 100 else null
    val month = if (summary.isCurrentMonth) "Este mes" else summary.monthLabel.substringBefore(' ').replaceFirstChar(Char::titlecase)
    Tile(SolLilac, modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row {
                Column(Modifier.weight(1f)) {
                    Text("Ritmo de gasto", Modifier.semantics { heading() }, color = toneInk, style = MaterialTheme.typography.headlineLarge)
                    Text(
                        when {
                            change == null -> "Aún no hay un mes anterior con el cual comparar."
                            !summary.isCurrentMonth -> changeText(summary.monthTotal, previous, "el mes anterior") + "."
                            else -> "Llevas " + changeText(summary.monthTotal, previous, "el mes anterior").replaceFirstChar(Char::lowercase) + " a esta fecha."
                        },
                        Modifier.padding(top = 2.dp), color = toneInk, style = MaterialTheme.typography.titleSmall,
                    )
                }
                // Sin cambio que contar no hay flecha.
                if (change != null && kotlin.math.abs(change) >= 1) Icon(if (change > 0) SolIcons.TrendUp else SolIcons.TrendDown, null, Modifier.size(44.dp), tint = toneInk)
            }
            PaceChart(summary.dailyCumulative, summary.previousDailyCumulative, currentLabel = month)
            MetricLine("Promedio al día", money(summary.monthTotal / summary.elapsedDays.coerceAtLeast(1)))
        }
    }
}

/** Lo que se debe hoy. El mosaico se llena con el crédito usado. */
@Composable
private fun PositionTile(summary: DashboardSummary) {
    val debt = MoneyMath.sumMajor(summary.cards.map { it.financials.currentBalance })
    val available = MoneyMath.sumMajor(summary.cards.map { it.financials.availableCredit })
    val limit = MoneyMath.sumMajor(summary.cards.map { it.card.creditLimit })
    val usage = if (limit > 0) debt / limit else 0.0
    FillTile(if (usage > .7) SolOrange else SolPink, usage.toFloat(), Modifier.fillMaxWidth()) {
        Text("Tu posición actual", Modifier.semantics { heading() }, color = toneInk, style = MaterialTheme.typography.titleMedium)
        MoneyDisplay(debt, Modifier.padding(top = 8.dp, bottom = 6.dp), size = 120.sp, cents = false)
        Text(
            when {
                summary.cards.isEmpty() -> "Agrega una tarjeta para ver tu capacidad de crédito."
                usage > 1 -> "Tu deuda supera el límite total registrado."
                limit > 0 -> "Usas ${formatPercent(usage * 100)} de tu crédito. Te quedan ${roundMoney(available)}."
                else -> "Lo que debes en todas tus tarjetas"
            },
            Modifier.padding(bottom = 18.dp).semantics { contentDescription = "Crédito utilizado: ${formatPercent(usage * 100)}" }, color = toneInk, style = MaterialTheme.typography.titleSmall,
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MetricLine("A meses", money(summary.msiRemaining))
            MetricLine("En compras de contado", money(summary.regularRemaining))
            MetricLine("Compras con saldo", summary.active.size.toString())
            val creditBalance = MoneyMath.sumMajor(summary.cards.map { it.financials.creditBalance })
            if (creditBalance > 0) MetricLine("Saldo a favor", money(creditBalance))
        }
    }
}

/** Los tres meses que siguen, como columnas. */
@Composable
private fun FutureTile(projection: Projection, onOpen: () -> Unit) {
    val months = projection.months.dropWhile { it.total <= 0 }.take(3)
    val max = months.maxOf { it.total }.coerceAtLeast(1.0)
    Tile(SolSky, Modifier.fillMaxWidth().padding(top = 18.dp), onClick = onOpen, onClickLabel = "Ver próximos meses") {
        Text("Próximos meses", Modifier.semantics { heading() }, color = toneInk, style = MaterialTheme.typography.headlineLarge)
        Text("Lo que ya debes pagar con lo comprado hasta hoy", color = toneInk, style = MaterialTheme.typography.titleSmall)
        Row(Modifier.padding(top = 18.dp).fillMaxWidth().height(156.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val fill = toneAction
            months.forEachIndexed { index, month ->
                val color = if (index == 0) fill else tonePanel
                Box(Modifier.weight(1f).fillMaxHeight().drawBehind {
                    val base = 72.dp.toPx()
                    val height = base + (size.height - base) * (month.total / max).toFloat()
                    drawRoundRect(color, Offset(0f, size.height - height), Size(size.width, height), CornerRadius(24.dp.toPx()))
                }.padding(12.dp), contentAlignment = Alignment.BottomStart) {
                    Column {
                        Text(monthTitle(month.month).substringBefore(' '), color = if (index == 0) toneOnAction else toneInk, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        Text(roundMoney(month.total), Modifier.shrinkToFit(), color = if (index == 0) toneOnAction else toneInk, style = MaterialTheme.typography.headlineMedium, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

/** A dónde se puede ir desde Análisis. Sin ellas (en la ventana del inicio) esos paneles no aparecen. */
class AnalysisActions(val onOpenFuture: () -> Unit, val onSearch: (String) -> Unit, val onExport: (YearMonth) -> Unit, val onOpenPerson: (String) -> Unit = onSearch)

/** "Marzo", o "Marzo 2028" si no es de este año. */
internal fun monthTitle(month: YearMonth): String =
    month.format(DateTimeFormatter.ofPattern(if (month.year == YearMonth.now().year) "MMMM" else "MMMM yyyy", FormatUtils.mexicanLocale)).replaceFirstChar(Char::titlecase)
