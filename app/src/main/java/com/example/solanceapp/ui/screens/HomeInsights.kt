package com.example.solanceapp.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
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
fun AnalysisScreen(viewModel: CardsViewModel, onMovements: () -> Unit, onCardClick: (Long) -> Unit) {
    val state by viewModel.uiState.collectAsState()
    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { }
    }
    CompositionLocalProvider(LocalHideAmounts provides state.hideAmounts) {
        Column(
            Modifier.fillMaxSize().background(SolanceDesign.bg)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        ) {
            SolTopBar("Análisis", onBack = null, subtitle = state.dashboard.monthLabel.replaceFirstChar(Char::titlecase))
            when {
                state.isLoading && state.cards.isEmpty() -> LoadingIndicator()
                state.cards.isEmpty() -> MessageState(
                    title = "Aún no hay nada que analizar",
                    message = "Cuando agregues una tarjeta y registres compras, aquí verás en qué gastas y cuánto debes.",
                    icon = Icons.Default.PieChart,
                )
                else -> AnalysisContent(state.dashboard, onMovements, onCardClick,
                    Modifier.padding(bottom = SolanceDesign.tabBarSpace).navigationBarsPadding())
            }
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
        Column(Modifier.fillMaxSize().background(SolanceDesign.bg).windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag("financial-dashboard-header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconBtn(Icons.AutoMirrored.Filled.ArrowBack, "Cerrar panorama", onDismiss)
                Column {
                    Text("Panorama financiero", color = SolanceDesign.text, style = MaterialTheme.typography.titleLarge)
                    Text(summary.monthLabel.replaceFirstChar(Char::titlecase), color = SolanceDesign.textDim,
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            AnalysisContent(summary, onMovements, onCardClick, Modifier.padding(bottom = 24.dp))
        }
    }
}

@Composable
private fun AnalysisContent(
    summary: DashboardSummary,
    onMovements: () -> Unit,
    onCardClick: (Long) -> Unit,
    bottom: Modifier,
) {
    var months by rememberSaveable { mutableIntStateOf(6) }
    var definitions by rememberSaveable { mutableStateOf(false) }
    val debt = MoneyMath.sumMajor(summary.cards.map { it.financials.currentBalance })
    val available = MoneyMath.sumMajor(summary.cards.map { it.financials.availableCredit })
    val limit = MoneyMath.sumMajor(summary.cards.map { it.card.creditLimit })
    val usage = if (limit > 0) debt / limit else 0.0

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).testTag("financial-dashboard")
            .padding(horizontal = 20.dp).padding(top = 8.dp).then(bottom),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        PacePanel(summary, Modifier.appear(0))

        Row(Modifier.appear(1).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SolSurface(Modifier.weight(1f).fillMaxHeight()) {
                StatBlock("Compras del mes", money(summary.monthTotal),
                    sub = "${summary.purchaseCount} ${if (summary.purchaseCount == 1) "compra" else "compras"}")
            }
            SolSurface(Modifier.weight(1f).fillMaxHeight()) {
                StatBlock("Pagos del mes", money(summary.paymentsThisMonth), sub = "Abonos registrados")
            }
        }

        Panel("En qué estás gastando", "Compras de este mes", Modifier.appear(2)) { CategoryBreakdown(summary.categories) }

        Panel("Compras frente a pagos", "Toca un mes para ver sus importes", Modifier.appear(3)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(3, 6, 12).forEach { count -> SolChip("$count meses", months == count, { months = count }) }
            }
            MonthlyChart(summary.activity.ifEmpty { summary.months.map { MonthlyActivity(it.label, it.amount, 0.0) } }.takeLast(months))
        }

        Panel("Tu posición actual", "Saldo de todas tus tarjetas al día de hoy") {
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

        if (summary.cards.isNotEmpty()) {
            Panel("Crédito por tarjeta", "Uso del límite registrado") {
                summary.cards.sortedByDescending { it.financials.usagePercentage }.forEach { entry ->
                    Column(
                        Modifier.fillMaxWidth().springTap(onClickLabel = "Ver tarjeta") { onCardClick(entry.card.id) },
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MetricLine("${entry.card.cardNickname} · ${entry.card.lastFourDigits}",
                            if (entry.card.creditLimit > 0) formatPercent(entry.financials.usagePercentage.toDouble()) else "Sin límite")
                        ProgressBar(entry.financials.usagePercentage / 100f, color = cardAccent(entry.card.customGradientId))
                        Text("${money(entry.financials.currentBalance)} de ${money(entry.card.creditLimit)}",
                            color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Panel("Fechas de pago", "Lo que cubre cada corte sin generar intereses") {
                summary.cards.sortedBy { it.financials.nextStatement.period.paymentDueDate }.forEach { entry ->
                    val statement = entry.financials.nextStatement
                    Row(
                        Modifier.fillMaxWidth().springTap(onClickLabel = "Ver tarjeta") { onCardClick(entry.card.id) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CardThumb(entry.card.customGradientId)
                        Column(Modifier.weight(1f)) {
                            Text(entry.card.cardNickname, color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall)
                            Text("${FormatUtils.formatDayMonthYear(statement.period.paymentDueDate)} · ${if (statement.isClosed) "corte cerrado" else "estimado"}",
                                color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(money(statement.amountToAvoidInterest), color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }

        Panel("Tus hábitos de compra", "Compras de este mes") {
            MetricLine("Compra promedio", money(summary.averagePurchase))
            MetricLine("Compra típica (mediana)", money(summary.medianPurchase))
            MetricLine("Compra más alta", money(summary.largestPurchase))
        }

        BigButton("Explorar movimientos", onMovements, Modifier.fillMaxWidth(), outlined = true)
        TextButton(onClick = { definitions = !definitions }, Modifier.align(Alignment.CenterHorizontally)) {
            Text(if (definitions) "Ocultar cómo se calculan" else "Cómo se calculan las métricas", color = accentInk)
        }
        AnimatedVisibility(definitions) {
            Text(
                "Datos locales de tus tarjetas. Los meses siguen la zona horaria del teléfono. Las compras a meses cuentan una vez, por su importe total; los pagos son abonos, no ingresos. El mes actual se compara hasta el mismo día del anterior, o su último día si es más corto. La mediana es la compra de en medio: no se distorsiona con una compra grande aislada. Los saldos por compra reparten los pagos generales y específicos; los saldos a favor se aplican a la tarjeta. Los periodos sin registros se muestran en cero.",
                color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun PacePanel(summary: DashboardSummary, modifier: Modifier = Modifier) {
    val previous = summary.previousComparableTotal
    val change = if (previous > 0) (summary.monthTotal / previous - 1) * 100 else null
    Panel("Ritmo de gasto", "Del día 1 al ${summary.elapsedDays}", modifier) {
        PaceChart(summary.dailyCumulative, summary.previousDailyCumulative)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val up = change != null && change > 0
            if (change != null) Icon(
                if (up) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown, null,
                Modifier.size(20.dp), tint = if (up) SolanceDesign.warning else SolanceDesign.positive,
            )
            Text(
                when {
                    change == null -> "Aún no hay un mes anterior con el cual comparar."
                    else -> "Llevas ${formatPercent(kotlin.math.abs(change))} ${if (up) "más" else "menos"} que el mes anterior a esta fecha."
                },
                color = SolanceDesign.text, style = MaterialTheme.typography.bodyMedium,
            )
        }
        MetricLine("Promedio diario", money(summary.monthTotal / summary.elapsedDays.coerceAtLeast(1)))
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
