package com.example.solanceapp.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.solanceapp.ui.components.Eyebrow
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.resolveCardGradient
import com.example.solanceapp.ui.theme.*
import com.example.solanceapp.utils.*
import java.text.SimpleDateFormat
import java.util.Locale

private val chartColors = listOf(Color(0xFFD4FF32), Color(0xFF32D6E6), Color(0xFFFF3294), Color(0xFFA998FF), Color(0xFFFFB84D), Color(0xFF8292A8))

@Composable
internal fun ConsumptionSheet(summary: DashboardSummary, onDismiss: () -> Unit, onMovements: () -> Unit,
                              onCardClick: (Long) -> Unit = {}) {
    var months by rememberSaveable { mutableIntStateOf(6) }
    var definitions by rememberSaveable { mutableStateOf(false) }
    val debt = MoneyMath.sumMajor(summary.cards.map { it.financials.currentBalance })
    val available = MoneyMath.sumMajor(summary.cards.map { it.financials.availableCredit })
    val limit = MoneyMath.sumMajor(summary.cards.map { it.card.creditLimit })
    val usage = if (limit > 0) debt / limit else 0.0
    val comparison = if (summary.previousComparableTotal > 0) (summary.monthTotal / summary.previousComparableTotal - 1) * 100 else null
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(SolanceDesign.bg).windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).testTag("financial-dashboard-header"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconBtn(Icons.AutoMirrored.Filled.ArrowBack, "Cerrar panorama", onDismiss)
                Column {
                    Eyebrow("ANÁLISIS")
                    Text("Panorama financiero", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = SolanceDesign.text)
                }
            }
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).testTag("financial-dashboard")
                .padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Tus tarjetas · ${summary.monthLabel}", color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
                AnalyticsPanel("Tu posición actual", "Saldo de todas tus tarjetas al día de hoy") {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Box(Modifier.size(100.dp), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize().semantics { contentDescription = "Crédito utilizado: ${percent(usage * 100)}" }) {
                                val stroke = 10.dp.toPx()
                                drawArc(SolanceDesign.line, -90f, 360f, false, Offset(stroke, stroke), Size(size.width - 2 * stroke, size.height - 2 * stroke), style = Stroke(stroke))
                                drawArc(chartColors[0], -90f, (usage.coerceIn(0.0, 1.0) * 360).toFloat(), false, Offset(stroke, stroke), Size(size.width - 2 * stroke, size.height - 2 * stroke), style = Stroke(stroke, cap = StrokeCap.Round))
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(percent(usage * 100), color = SolanceDesign.text, fontWeight = FontWeight.Bold)
                                Text("utilizado", color = SolanceDesign.textDim, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Deuda actual", color = SolanceDesign.textDim, style = MaterialTheme.typography.labelMedium)
                            Text(FormatUtils.formatCurrency(debt), color = LocalAccent.current, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("Disponible: ${FormatUtils.formatCurrency(available)}", color = SolanceDesign.text, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (summary.cards.isEmpty()) Text("Agrega una tarjeta para ver tu capacidad de crédito.", color = SolanceDesign.textDim)
                    if (usage > 1) Text("Tu deuda supera el límite total registrado.", color = SolanceDesign.danger)
                    MetricLine("Pendiente MSI", FormatUtils.formatCurrency(summary.msiRemaining))
                    MetricLine("Compras regulares pendientes", FormatUtils.formatCurrency(summary.regularRemaining))
                    MetricLine("Compras activas", summary.active.size.toString())
                    val creditBalance = MoneyMath.sumMajor(summary.cards.map { it.financials.creditBalance })
                    if (creditBalance > 0) MetricLine("Saldo a favor", FormatUtils.formatCurrency(creditBalance))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricTile("Compras del mes", FormatUtils.formatCurrency(summary.monthTotal), "${summary.purchaseCount} compras", Modifier.weight(1f))
                    MetricTile("Pagos del mes", FormatUtils.formatCurrency(summary.paymentsThisMonth), "Abonos registrados", Modifier.weight(1f), chartColors[1])
                }
                AnalyticsPanel("Ritmo de gasto", "Del día 1 al ${summary.elapsedDays} · ${summary.monthLabel}") {
                    Text(if (comparison == null) "Sin base de comparación en el mes anterior" else "${if (comparison >= 0) "+" else ""}${percent(comparison)} frente al mismo tramo del mes anterior",
                        color = if (comparison != null && comparison > 0) chartColors[2] else SolanceDesign.text, style = MaterialTheme.typography.bodyMedium)
                    CumulativeChart(summary.dailyCumulative)
                    MetricLine("Promedio diario", FormatUtils.formatCurrency(summary.monthTotal / summary.elapsedDays.coerceAtLeast(1)))
                    MetricLine("Compras menos pagos del mes", FormatUtils.formatCurrency(MoneyMath.fromMinor(MoneyMath.toMinor(summary.monthTotal) - MoneyMath.toMinor(summary.paymentsThisMonth))))
                }
                AnalyticsPanel("Compras frente a pagos", "Importes por mes · el último mes sigue en curso") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(3, 6, 12).forEach { count -> FilterChip(selected = months == count, onClick = { months = count }, label = { Text("$count meses") }) }
                    }
                    val series = summary.activity.ifEmpty { summary.months.map { MonthlyActivity(it.label, it.amount, 0.0) } }.takeLast(months)
                    MonthlyChart(series)
                }
                AnalyticsPanel("En qué estás gastando", "Distribución de las compras de este mes") {
                    CategoryDonut(summary.categories)
                }
                AnalyticsPanel("Tus hábitos de compra", "Estadísticas de las compras de este mes") {
                    MetricLine("Compra promedio", FormatUtils.formatCurrency(summary.averagePurchase))
                    MetricLine("Mediana", FormatUtils.formatCurrency(summary.medianPurchase))
                    MetricLine("Compra más alta", FormatUtils.formatCurrency(summary.largestPurchase))
                    Text("La mediana representa la compra central: ayuda a distinguir el gasto habitual de compras grandes aisladas.", color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
                }
                if (summary.cards.isNotEmpty()) {
                    AnalyticsPanel("Crédito por tarjeta", "Uso del límite registrado en cada tarjeta") {
                        summary.cards.sortedByDescending { it.financials.usagePercentage }.forEach { entry ->
                            val color = resolveCardGradient(entry.card.customGradientId).first()
                            Column(Modifier.fillMaxWidth().clickable { onCardClick(entry.card.id) }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                MetricLine("${entry.card.cardNickname} · ${entry.card.lastFourDigits}", percent(entry.financials.usagePercentage.toDouble()))
                                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(SolanceDesign.line)) {
                                    Box(Modifier.fillMaxWidth((entry.financials.usagePercentage / 100).coerceIn(0f, 1f)).fillMaxHeight().background(color))
                                }
                                Text("${FormatUtils.formatCurrency(entry.financials.currentBalance)} de ${FormatUtils.formatCurrency(entry.card.creditLimit)}", color = SolanceDesign.textDim, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    AnalyticsPanel("Fechas y pagos por cubrir", "Consulta el detalle antes de tu fecha límite") {
                        summary.cards.sortedBy { it.financials.nextStatement.period.paymentDueDate }.forEach { entry ->
                            val statement = entry.financials.nextStatement
                            Column(Modifier.fillMaxWidth().clickable { onCardClick(entry.card.id) }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                MetricLine(entry.card.cardNickname, FormatUtils.formatCurrency(statement.amountToAvoidInterest))
                                Text("${SimpleDateFormat("d MMM yyyy", Locale.forLanguageTag("es-MX")).format(statement.period.paymentDueDate)} · ${if (statement.isClosed) "Corte cerrado" else "Estimado · ciclo abierto"}", color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                TextButton(onClick = { definitions = !definitions }) { Text(if (definitions) "Ocultar detalle de las métricas" else "Cómo se calculan las métricas") }
                if (definitions) Text("Datos locales de tus tarjetas. Los meses siguen la zona horaria del teléfono. Las compras MSI cuentan una vez por su importe total; los pagos son abonos, no ingresos. El mes actual se compara hasta el mismo día del anterior (o su último día si es más corto). Compras menos pagos es un flujo registrado, no ahorro. Los saldos por compra distribuyen los pagos generales y específicos; los saldos a favor se aplican a la tarjeta. Las fechas de pago y sus importes usan los mismos cálculos del detalle de tarjeta. Los periodos sin registros se muestran en cero.", color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
                Button(onClick = onMovements, modifier = Modifier.fillMaxWidth()) { Text("Explorar movimientos") }
            }
        }
    }
}

@Composable
private fun AnalyticsPanel(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(SolanceDesign.surface).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
        }
        content()
    }
}

@Composable
private fun MetricTile(label: String, value: String, detail: String, modifier: Modifier, color: Color = chartColors[0]) {
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(SolanceDesign.surface).padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, color = SolanceDesign.textDim, style = MaterialTheme.typography.labelMedium)
        Text(value, color = color, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(detail, color = SolanceDesign.textFaint, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun MetricLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
        Text(value, color = SolanceDesign.text, style = MaterialTheme.typography.bodyMedium, fontFamily = SolMono)
    }
}

@Composable
private fun CumulativeChart(points: List<ConsumptionBucket>) {
    val max = (points.maxOfOrNull { it.amount } ?: 0.0).coerceAtLeast(1.0)
    Text("Acumulado · ${FormatUtils.formatCurrency(points.lastOrNull()?.amount ?: 0.0)}", color = chartColors[0], style = MaterialTheme.typography.labelMedium)
    Canvas(Modifier.fillMaxWidth().height(130.dp).semantics { contentDescription = "Gasto acumulado diario. " + points.joinToString { "Día ${it.label}: ${FormatUtils.formatCurrency(it.amount)}" } }) {
        val inset = 5.dp.toPx()
        val width = size.width - inset * 2
        val height = size.height - inset * 2
        repeat(4) { drawLine(SolanceDesign.line, Offset(inset, inset + height * it / 3), Offset(inset + width, inset + height * it / 3), 1.dp.toPx()) }
        val path = Path().apply { moveTo(inset, inset + height) }
        points.forEachIndexed { i, point -> path.lineTo(inset + width * (i + 1) / points.size.coerceAtLeast(1), inset + height * (1 - point.amount / max).toFloat()) }
        drawPath(path, chartColors[0], style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Inicio · $0", color = SolanceDesign.textFaint, style = MaterialTheme.typography.labelSmall)
        Text("Día ${points.size.coerceAtLeast(1)}", color = SolanceDesign.textFaint, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun MonthlyChart(series: List<MonthlyActivity>) {
    var selected by remember(series) { mutableIntStateOf((series.size - 1).coerceAtLeast(0)) }
    val max = (series.maxOfOrNull { maxOf(it.purchases, it.payments) } ?: 0.0).coerceAtLeast(1.0)
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Legend("Compras", chartColors[0]); Legend("Pagos", chartColors[1])
    }
    Text("Máximo del gráfico: ${FormatUtils.formatCurrency(series.maxOfOrNull { maxOf(it.purchases, it.payments) } ?: 0.0)}", color = SolanceDesign.textFaint, style = MaterialTheme.typography.labelSmall)
    Row(Modifier.fillMaxWidth().height(150.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.Bottom) {
        series.forEachIndexed { index, point ->
            Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(6.dp))
                .background(if (selected == index) SolanceDesign.line else Color.Transparent)
                .clickable { selected = index }
                .semantics { contentDescription = "${point.label}: compras ${point.purchases}, pagos ${point.payments}" }, verticalArrangement = Arrangement.Bottom) {
                Row(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
                    Box(Modifier.weight(1f).fillMaxHeight((point.purchases / max).toFloat().coerceIn(0f, 1f)).background(chartColors[0], RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)))
                    Box(Modifier.weight(1f).fillMaxHeight((point.payments / max).toFloat().coerceIn(0f, 1f)).background(chartColors[1], RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)))
                }
                Text(point.label.substringBefore(' '), Modifier.padding(top = 6.dp), color = SolanceDesign.textDim, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
    series.getOrNull(selected)?.let {
        Text(it.label, color = SolanceDesign.text, fontWeight = FontWeight.Bold)
        MetricLine("Compras", FormatUtils.formatCurrency(it.purchases))
        MetricLine("Pagos", FormatUtils.formatCurrency(it.payments))
    }
}

@Composable
private fun CategoryDonut(categories: List<ConsumptionBucket>) {
    val total = MoneyMath.sumMajor(categories.map { it.amount })
    if (total <= 0) { Text("Aún no hay compras este mes.", color = SolanceDesign.textDim); return }
    val buckets = categories.take(5) + if (categories.size > 5) listOf(ConsumptionBucket("Otras", MoneyMath.sumMajor(categories.drop(5).map { it.amount }))) else emptyList()
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(156.dp).semantics { contentDescription = "Distribución del consumo por categoría" }) {
            var start = -90f
            buckets.forEachIndexed { index, bucket ->
                val sweep = (bucket.amount / total * 360).toFloat()
                drawArc(chartColors[index], start, sweep, false, Offset(15.dp.toPx(), 15.dp.toPx()), Size(size.width - 30.dp.toPx(), size.height - 30.dp.toPx()), style = Stroke(20.dp.toPx()))
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(categories.size.toString(), style = MaterialTheme.typography.headlineMedium, color = SolanceDesign.text, fontWeight = FontWeight.Bold)
            Text("categorías", color = SolanceDesign.textDim, style = MaterialTheme.typography.labelSmall)
        }
    }
    buckets.forEachIndexed { index, bucket ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(8.dp).background(chartColors[index], RoundedCornerShape(4.dp)))
            Text(bucket.label, Modifier.weight(1f), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${percent(bucket.amount / total * 100)} · ${FormatUtils.formatCurrency(bucket.amount)}", color = SolanceDesign.text, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun Legend(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(8.dp).background(color, RoundedCornerShape(4.dp)))
        Text(label, color = SolanceDesign.textDim, style = MaterialTheme.typography.labelSmall)
    }
}

private fun percent(value: Double) = String.format(Locale.forLanguageTag("es-MX"), "%.1f%%", value)
