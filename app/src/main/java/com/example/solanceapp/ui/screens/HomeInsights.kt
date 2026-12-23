package com.example.solanceapp.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.ui.components.DialogSystemBars
import com.example.solanceapp.ui.components.changeText
import com.example.solanceapp.utils.Projection
import java.time.temporal.ChronoUnit
import com.example.solanceapp.ui.components.SolDivider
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
import com.example.solanceapp.ui.components.MonthSwitcher
import com.example.solanceapp.ui.components.SolIcons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import com.example.solanceapp.ui.components.CardThumb
import com.example.solanceapp.ui.components.CategoryBreakdown
import com.example.solanceapp.ui.components.Donut
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.MetricLine
import com.example.solanceapp.ui.components.MonthlyChart
import com.example.solanceapp.ui.components.PaceChart
import com.example.solanceapp.ui.components.ProgressBar
import com.example.solanceapp.ui.components.SolChip
import com.example.solanceapp.ui.components.SolSurface
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.components.StatBlock
import com.example.solanceapp.ui.components.cardAccent
import com.example.solanceapp.ui.components.formatPercent
import com.example.solanceapp.ui.components.money
import com.example.solanceapp.ui.theme.LocalHideAmounts
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentInk
import com.example.solanceapp.ui.theme.appear
import com.example.solanceapp.ui.theme.springTap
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
    CompositionLocalProvider(LocalHideAmounts provides state.hideAmounts) {
        Column(
            Modifier.fillMaxSize().background(SolanceDesign.bg)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        ) {
            SolTopBar("Análisis", onBack = null) {
                if (state.cards.isNotEmpty()) MonthSwitcher(
                    shortMonth(state.month),
                    onPrevious = { viewModel.selectMonth(state.month.minusMonths(1)) }.takeIf { state.month > state.oldestMonth },
                    onNext = { viewModel.selectMonth(state.month.plusMonths(1)) }.takeIf { !state.dashboard.isCurrentMonth },
                )
            }
            var months by rememberSaveable { mutableIntStateOf(6) }
            when {
                state.isLoading && state.cards.isEmpty() -> LoadingIndicator()
                state.cards.isEmpty() -> MessageState(
                    title = "Aún no hay nada que analizar",
                    message = "Cuando agregues una tarjeta y registres compras, aquí verás en qué gastas y cuánto debes.",
                    icon = SolIcons.Analysis,
                )
                // El desplazamiento y el rango elegido son de la pantalla: cambiar de mes no regresa al principio.
                else -> DashboardColumn(Modifier.padding(bottom = SolanceDesign.tabBarSpace).navigationBarsPadding()) { AnimatedContent(
                    state.dashboard, contentKey = { it.monthLabel },
                    transitionSpec = { fadeIn(tween(SolMotion.MEDIUM, 40)) togetherWith fadeOut(tween(SolMotion.SHORT)) }, label = "analysisMonth",
                ) { summary ->
                    AnalysisContent(summary, onMovements, onCardClick, state.today, onPay, budgets, onOpenBudgets, state.month, months, { months = it }, projection, actions)
                } }
            }
        }
    }
}

/** "Este mes" o "oct 2026". */
private fun shortMonth(month: YearMonth): String = if (month == YearMonth.now()) "Este mes"
else month.format(DateTimeFormatter.ofPattern("MMM yyyy", FormatUtils.mexicanLocale)).replace(".", "").replaceFirstChar(Char::titlecase)

/** El mismo análisis como ventana, cuando no hay navegación disponible. */
@Composable
internal fun ConsumptionSheet(
    summary: DashboardSummary,
    onDismiss: () -> Unit,
    onMovements: () -> Unit,
    onCardClick: (Long) -> Unit = {},
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        DialogSystemBars()
        Column(Modifier.fillMaxSize().background(SolanceDesign.bg).windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag("financial-dashboard-header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconBtn(SolIcons.Back, "Cerrar panorama", onDismiss)
                Column {
                    Text("Panorama financiero", color = SolanceDesign.text, style = MaterialTheme.typography.titleLarge)
                    Text(summary.monthLabel.replaceFirstChar(Char::titlecase), color = SolanceDesign.textDim,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            var months by rememberSaveable { mutableIntStateOf(6) }
            DashboardColumn(Modifier.padding(bottom = 24.dp)) { AnalysisContent(summary, onMovements, onCardClick, months = months, onMonths = { months = it }) }
        }
    }
}

@Composable
private fun DashboardColumn(bottom: Modifier, content: @Composable () -> Unit) = Box(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("financial-dashboard")
        .padding(horizontal = 20.dp).padding(top = 8.dp).then(bottom),
) { content() }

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
) {
    val current = summary.isCurrentMonth
    val monthName = summary.monthLabel.substringBefore(' ')
    var definitions by rememberSaveable { mutableStateOf(false) }
    val debt = MoneyMath.sumMajor(summary.cards.map { it.financials.currentBalance })
    val available = MoneyMath.sumMajor(summary.cards.map { it.financials.availableCredit })
    val limit = MoneyMath.sumMajor(summary.cards.map { it.card.creditLimit })
    val usage = if (limit > 0) debt / limit else 0.0

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PacePanel(summary, Modifier.appear(0))

        Row(Modifier.appear(1).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SolSurface(Modifier.weight(1f).fillMaxHeight()) {
                StatBlock(if (current) "Compras del mes" else "Compras", money(summary.monthTotal),
                    sub = "${summary.purchaseCount} ${if (summary.purchaseCount == 1) "compra" else "compras"}" +
                        if (summary.refundsThisMonth > 0) ", ya sin ${money(summary.refundsThisMonth)} devueltos" else "")
            }
            SolSurface(Modifier.weight(1f).fillMaxHeight()) {
                StatBlock(if (current) "Pagos del mes" else "Pagos", money(summary.paymentsThisMonth), sub = "Abonos registrados")
            }
        }

        Panel(if (current) "En qué estás gastando" else "En qué gastaste", if (current) "Compras de este mes" else "Compras de $monthName", Modifier.appear(2)) { CategoryBreakdown(summary.categories) }

        if (current && onOpenBudgets != null) BudgetsPanel(budgets, onOpenBudgets)

        if (current && actions != null && projection.months.any { it.total > 0 }) FuturePanel(projection, actions.onOpenFuture)

        if (actions != null && (summary.tags.isNotEmpty() || (current && summary.receivable > 0))) Panel("Etiquetas y reembolsos", "Toca una para ver sus compras") {
            Column {
                if (current && summary.receivable > 0) TagRow("Por cobrar", summary.receivable, SolIcons.User) { actions.onSearch("por cobrar") }
                summary.tags.take(6).forEach { tag -> TagRow("#${tag.label}", tag.amount, SolIcons.General) { actions.onSearch("#${tag.label}") } }
            }
        }

        Panel("Compras frente a pagos", "Toca un mes para ver sus importes", Modifier.appear(3)) {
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

        // Lo que se debe hoy no pertenece a un mes pasado.
        if (current) Panel("Tu posición actual", "Saldo de todas tus tarjetas al día de hoy") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Donut(
                    usage.toFloat(),
                    Modifier.size(108.dp).semantics { contentDescription = "Crédito utilizado: ${formatPercent(usage * 100)}" },
                    color = if (usage > 1) SolanceDesign.danger else accentInk,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(formatPercent(usage * 100), color = SolanceDesign.text, style = MaterialTheme.typography.titleLarge)
                        Text("usado", color = SolanceDesign.textDim, style = MaterialTheme.typography.labelSmall)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatBlock("Deuda actual", money(debt))
                    StatBlock("Disponible", money(available))
                }
            }
            if (summary.cards.isEmpty()) Text("Agrega una tarjeta para ver tu capacidad de crédito.",
                color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
            if (usage > 1) Text("Tu deuda supera el límite total registrado.",
                color = SolanceDesign.danger, style = MaterialTheme.typography.bodyMedium)
            MetricLine("Pendiente a meses", money(summary.msiRemaining))
            MetricLine("Pendiente en compras regulares", money(summary.regularRemaining))
            MetricLine("Compras con saldo", summary.active.size.toString())
            val creditBalance = MoneyMath.sumMajor(summary.cards.map { it.financials.creditBalance })
            if (creditBalance > 0) MetricLine("Saldo a favor", money(creditBalance), valueColor = SolanceDesign.positive)
        }

        if (current && summary.cards.isNotEmpty()) {
            Panel("Crédito por tarjeta", "Uso del límite registrado") {
                summary.cards.sortedByDescending { it.financials.usagePercentage }.forEach { entry ->
                    Column(
                        Modifier.fillMaxWidth().springTap(onClickLabel = "Ver tarjeta") { onCardClick(entry.card.id) },
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MetricLine("${entry.card.cardNickname} · ${entry.card.lastFourDigits}",
                            if (entry.card.creditLimit > 0) formatPercent(entry.financials.usagePercentage.toDouble()) else "Sin límite")
                        ProgressBar(entry.financials.usagePercentage / 100f, color = cardAccent(entry.card.customGradientId))
                        Text(money(entry.financials.currentBalance) + if (entry.card.creditLimit > 0) " de ${money(entry.card.creditLimit)}" else "",
                            color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Panel("Fechas de pago", "Lo que cubre cada corte sin generar intereses") {
                Column {
                    summary.cards.sortedBy { it.financials.nextStatement.period.paymentDueDate }.forEachIndexed { index, entry ->
                        if (index > 0) SolDivider(Modifier.padding(start = 60.dp))
                        PaymentDueRow(entry, today, { onCardClick(entry.card.id) }, { onPay?.invoke(entry.card.id) ?: onCardClick(entry.card.id) })
                    }
                }
            }
        }

        Panel("Tus hábitos de compra", if (current) "Compras de este mes" else "Compras de $monthName") {
            MetricLine("Compra promedio", money(summary.averagePurchase))
            MetricLine("Compra típica (mediana)", money(summary.medianPurchase))
            MetricLine("Compra más alta", money(summary.largestPurchase))
        }

        BigButton("Explorar movimientos", onMovements, Modifier.fillMaxWidth(), outlined = true)
        if (actions != null) BigButton("Descargar resumen de $monthName", { actions.onExport(selectedMonth) }, Modifier.fillMaxWidth(), icon = SolIcons.Export, outlined = true)
        TextButton(onClick = { definitions = !definitions }, Modifier.align(Alignment.CenterHorizontally)) {
            Text(if (definitions) "Ocultar cómo se calculan" else "Cómo se calculan las métricas", color = accentInk)
        }
        AnimatedVisibility(definitions) {
            Text(
                "Datos locales de tus tarjetas. Los meses siguen la zona horaria del teléfono. Las compras a meses cuentan una vez, por su importe total; los pagos son abonos, no ingresos. Las devoluciones se descuentan de su compra y las bonificaciones de su categoría; ninguna cuenta como pago. El mes actual se compara hasta el mismo día del anterior, o su último día si es más corto. La mediana es la compra de en medio: no se distorsiona con una compra grande aislada. Los saldos por compra reparten los pagos generales y específicos; los saldos a favor se aplican a la tarjeta. Los periodos sin registros se muestran en cero.",
                color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun PacePanel(summary: DashboardSummary, modifier: Modifier = Modifier) {
    val previous = summary.previousComparableTotal
    val change = if (previous > 0) (summary.monthTotal / previous - 1) * 100 else null
    val month = if (summary.isCurrentMonth) "Este mes" else summary.monthLabel.substringBefore(' ').replaceFirstChar(Char::titlecase)
    Panel("Ritmo de gasto", "Del día 1 al ${summary.elapsedDays}", modifier) {
        PaceChart(summary.dailyCumulative, summary.previousDailyCumulative, currentLabel = month)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val up = change != null && change > 0
            // Sin cambio que contar no hay flecha.
            if (change != null && kotlin.math.abs(change) >= 1) Icon(
                if (up) SolIcons.TrendUp else SolIcons.TrendDown, null,
                Modifier.size(20.dp), tint = if (up) SolanceDesign.warning else SolanceDesign.positive,
            )
            Text(
                when {
                    change == null -> "Aún no hay un mes anterior con el cual comparar."
                    !summary.isCurrentMonth -> changeText(summary.monthTotal, previous, "el mes anterior") + "."
                    else -> "Llevas " + changeText(summary.monthTotal, previous, "el mes anterior").replaceFirstChar(Char::lowercase) + " a esta fecha."
                },
                color = SolanceDesign.text, style = MaterialTheme.typography.bodyMedium,
            )
        }
        MetricLine("Promedio diario", money(summary.monthTotal / summary.elapsedDays.coerceAtLeast(1)))
    }
}

/** Las tres categorías más cerca de su tope; el resto está en Presupuestos. */
@Composable
private fun BudgetsPanel(budgets: List<BudgetStatus>, onOpen: () -> Unit) {
    SolSurface(Modifier.fillMaxWidth()) {
        Column {
            SectionTitle("Presupuestos", trailing = { TextLink(if (budgets.isEmpty()) "Agregar" else "Ver todos", onOpen) })
            if (budgets.isEmpty()) Text("Ponle un tope a una categoría y te avisamos antes de pasarte.", color = SolanceDesign.textDim,
                style = MaterialTheme.typography.bodyMedium)
            budgets.take(3).forEach { BudgetRow(it, onOpen) }
        }
    }
}

@Composable
private fun Panel(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    SolSurface(modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, color = SolanceDesign.text, style = MaterialTheme.typography.titleLarge)
                Text(subtitle, color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
            }
            content()
        }
    }
}

/** A dónde se puede ir desde Análisis. Sin ellas (en la ventana del inicio) esos paneles no aparecen. */
class AnalysisActions(val onOpenFuture: () -> Unit, val onSearch: (String) -> Unit, val onExport: (YearMonth) -> Unit)

@Composable
private fun FuturePanel(projection: Projection, onOpen: () -> Unit) {
    SolSurface(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle("Próximos meses", trailing = { TextLink("Ver todos", onOpen) })
            Text("Lo que ya debes pagar con lo comprado hasta hoy y tus suscripciones", color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
            projection.months.dropWhile { it.total <= 0 }.take(3).forEach { MetricLine(monthTitle(it.month), money(it.total)) }
        }
    }
}

@Composable
private fun TagRow(label: String, amount: Double, icon: ImageVector, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().springTap(onClickLabel = "Ver compras", onClick = onClick).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, Modifier.size(18.dp), tint = SolanceDesign.textDim)
        Text(label, Modifier.weight(1f), color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(money(amount), color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall)
        Icon(SolIcons.Next, null, Modifier.size(14.dp), tint = SolanceDesign.textDim)
    }
}

/** "Marzo", o "Marzo 2028" si no es de este año. */
internal fun monthTitle(month: YearMonth): String =
    month.format(DateTimeFormatter.ofPattern(if (month.year == YearMonth.now().year) "MMMM" else "MMMM yyyy", FormatUtils.mexicanLocale)).replaceFirstChar(Char::titlecase)
