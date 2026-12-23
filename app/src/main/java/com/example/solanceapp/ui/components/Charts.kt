package com.example.solanceapp.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.solanceapp.ui.theme.SolMotion
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentInk
import com.example.solanceapp.ui.theme.rememberChartProgress
import com.example.solanceapp.ui.theme.shrinkToFit
import com.example.solanceapp.utils.ConsumptionBucket
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.utils.MonthlyActivity

@Composable
fun ChartLegend(label: String, color: Color, dashed: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.size(width = 14.dp, height = 10.dp)) {
            if (dashed) drawLine(
                color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
            ) else drawCircle(color, size.height / 2)
        }
        Text(label, color = SolanceDesign.textDim, style = MaterialTheme.typography.labelMedium)
    }
}

/**
 * Gasto acumulado del mes contra el mes anterior, en la misma escala. Al deslizar el dedo se
 * lee cualquier día.
 */
@Composable
fun PaceChart(
    current: List<ConsumptionBucket>, previous: List<ConsumptionBucket>, modifier: Modifier = Modifier,
    currentLabel: String = "Este mes",
) {
    val days = maxOf(previous.size, current.size, 28)
    val max = maxOf(current.maxOfOrNull { it.amount } ?: 0.0, previous.maxOfOrNull { it.amount } ?: 0.0).coerceAtLeast(1.0)
    val progress = rememberChartProgress(current)
    var scrubbed by remember(current) { mutableStateOf<Int?>(null) }
    val day = scrubbed ?: (current.size - 1).coerceAtLeast(0)
    val line = accentInk
    val neutral = SolanceDesign.chartNeutral
    val grid = SolanceDesign.line
    val surface = SolanceDesign.surface

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column {
                ChartLegend("$currentLabel, día ${day + 1}", line)
                Text(current.getOrNull(day)?.let { money(it.amount) } ?: "Aún no llega",
                    color = SolanceDesign.text, style = MaterialTheme.typography.titleLarge)
            }
            Column {
                ChartLegend("Mes anterior", neutral, dashed = true)
                Text((previous.getOrNull(day) ?: previous.lastOrNull())?.let { money(it.amount) } ?: money(0.0),
                    color = SolanceDesign.textDim, style = MaterialTheme.typography.titleLarge)
            }
        }
        val description = "Gasto acumulado: ${money(current.lastOrNull()?.amount ?: 0.0)} al día ${current.size}. " +
            "Mes anterior completo: ${money(previous.lastOrNull()?.amount ?: 0.0)}."
        Canvas(
            Modifier.fillMaxWidth().height(170.dp)
                .semantics { contentDescription = description }
                .pointerInput(days) {
                    detectTapGestures {
                        // Tocar otra vez el mismo día regresa a hoy.
                        val tapped = (it.x / size.width * days).toInt().coerceIn(0, days - 1)
                        scrubbed = tapped.takeIf { it != scrubbed }
                    }
                }
                .pointerInput(days) {
                    detectHorizontalDragGestures(
                        onDragStart = { scrubbed = (it.x / size.width * days).toInt().coerceIn(0, days - 1) },
                        onDragEnd = { scrubbed = null },
                        onDragCancel = { scrubbed = null },
                    ) { change, _ ->
                        change.consume()
                        scrubbed = (change.position.x / size.width * days).toInt().coerceIn(0, days - 1)
                    }
                },
        ) {
            val top = 8.dp.toPx()
            val h = size.height - top - 2.dp.toPx()
            fun point(index: Int, amount: Double) =
                Offset(size.width * (index + 0.5f) / days, top + h * (1f - (amount / max).toFloat()))
            repeat(3) { i ->
                val y = top + h * i / 2f
                drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            fun path(points: List<ConsumptionBucket>) = Path().apply {
                points.forEachIndexed { i, p -> point(i, p.amount).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
            }
            clipRect(right = size.width * progress.value) {
                if (previous.isNotEmpty()) drawPath(
                    path(previous), neutral,
                    style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))),
                )
                if (current.isNotEmpty()) {
                    val trace = path(current)
                    val area = Path().apply {
                        addPath(trace)
                        lineTo(point(current.lastIndex, 0.0).x, top + h)
                        lineTo(point(0, 0.0).x, top + h)
                        close()
                    }
                    drawPath(area, Brush.verticalGradient(listOf(line.copy(alpha = .28f), Color.Transparent), top, top + h))
                    drawPath(trace, line, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
            if (scrubbed != null) {
                val x = size.width * (day + 0.5f) / days
                drawLine(neutral, Offset(x, top), Offset(x, top + h), 1.dp.toPx())
            }
            current.getOrNull(day)?.takeIf { progress.value > 0.95f || scrubbed != null }?.let {
                val p = point(day, it.amount)
                drawCircle(surface, 7.dp.toPx(), p)
                drawCircle(line, 5.dp.toPx(), p)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("Día 1", "${days / 2}", "$days").forEach {
                Text(it, color = SolanceDesign.textFaint, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/** Compras y pagos por mes. Al tocar un mes se leen sus dos valores. */
@Composable
fun MonthlyChart(series: List<MonthlyActivity>, modifier: Modifier = Modifier, monthsAgo: Int = 0) {
    var selected by remember(series.size, monthsAgo) { mutableIntStateOf((series.size - 1 - monthsAgo).coerceIn(0, (series.size - 1).coerceAtLeast(0))) }
    val max = series.maxOfOrNull { maxOf(it.purchases, it.payments) }?.coerceAtLeast(1.0) ?: 1.0
    val progress = rememberChartProgress(series.size)
    val purchase = accentInk
    val payment = SolanceDesign.chartNeutral
    val current = series.getOrNull(selected)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (current != null) {
            Text(current.label, color = SolanceDesign.textDim, style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Column {
                    ChartLegend("Compras", purchase)
                    Text(money(current.purchases), color = SolanceDesign.text, style = MaterialTheme.typography.titleLarge)
                }
                Column {
                    ChartLegend("Pagos", payment)
                    Text(money(current.payments), color = SolanceDesign.text, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
        Row(Modifier.fillMaxWidth().height(180.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            series.forEachIndexed { index, point ->
                val active = index == selected
                val spoken = "${point.label}: compras ${money(point.purchases)}, pagos ${money(point.payments)}"
                val bg by animateColorAsState(
                    if (active) SolanceDesign.surfaceAlt else Color.Transparent, tween(SolMotion.MEDIUM), label = "monthBg",
                )
                Column(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(bg)
                        .selectable(active) { selected = index }
                        .semantics { contentDescription = spoken }
                        .padding(horizontal = 3.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Canvas(Modifier.weight(1f).widthIn(max = 34.dp).fillMaxWidth()) {
                        val gap = 2.dp.toPx()
                        val w = (size.width - gap) / 2
                        val r = 4.dp.toPx().coerceAtMost(w / 2)
                        listOf(point.purchases to purchase, point.payments to payment).forEachIndexed { i, (value, color) ->
                            val bar = (size.height * (value / max).toFloat() * progress.value)
                            if (value > 0) {
                                val height = bar.coerceAtLeast(3.dp.toPx())
                                val x = i * (w + gap)
                                // Solo se redondea el extremo del dato; la base queda recta.
                                drawPath(Path().apply {
                                    addRoundRect(androidx.compose.ui.geometry.RoundRect(
                                        x, size.height - height, x + w, size.height,
                                        topLeftCornerRadius = androidx.compose.ui.geometry.CornerRadius(r),
                                        topRightCornerRadius = androidx.compose.ui.geometry.CornerRadius(r),
                                    ))
                                }, color, alpha = if (active) 1f else .72f)
                            }
                        }
                    }
                    Text(
                        if (series.size > 8) point.label.take(1).uppercase() else point.label.substringBefore(' '),
                        Modifier.padding(top = 6.dp),
                        color = if (active) SolanceDesign.text else SolanceDesign.textDim,
                        style = MaterialTheme.typography.labelSmall, maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Reparto por categoría: anillo con el total y lista tocable con icono, monto y porcentaje. */
@Composable
fun CategoryBreakdown(categories: List<ConsumptionBucket>, modifier: Modifier = Modifier) {
    val total = MoneyMath.sumMajor(categories.map { it.amount })
    if (total <= 0) {
        Text("Sin compras en este mes.", color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
        return
    }
    val rest = categories.drop(5)
    val buckets = categories.take(5) +
        if (rest.isEmpty()) emptyList() else listOf(ConsumptionBucket("Otras", MoneyMath.sumMajor(rest.map { it.amount })))
    var selected by remember(categories) { mutableStateOf<Int?>(null) }
    val progress = rememberChartProgress(categories)
    val focus = selected?.let(buckets::getOrNull)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(200.dp).semantics { contentDescription = "Distribución del consumo por categoría" }) {
                val stroke = 20.dp.toPx()
                val side = size.minDimension - stroke - 6.dp.toPx()
                val origin = Offset((size.width - side) / 2, (size.height - side) / 2)
                val gap = if (buckets.size > 1) 3f else 0f
                var start = -90f
                buckets.forEachIndexed { index, bucket ->
                    val sweep = (bucket.amount / total * 360).toFloat()
                    val active = selected == null || selected == index
                    drawArc(
                        categoryAccent(bucket.label), start + gap / 2, ((sweep - gap) * progress.value).coerceAtLeast(0.5f), false,
                        origin, Size(side, side), alpha = if (active) 1f else .25f,
                        style = Stroke(if (selected == index) stroke + 5.dp.toPx() else stroke),
                    )
                    start += sweep
                }
            }
            Column(Modifier.widthIn(max = 144.dp).shrinkToFit(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(focus?.label ?: "Total del mes", Modifier.widthIn(max = 120.dp), color = SolanceDesign.textDim,
                    style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(money(focus?.amount ?: total), color = SolanceDesign.text, style = MaterialTheme.typography.headlineSmall)
            }
        }
        buckets.forEachIndexed { index, bucket ->
            val dim by animateFloatAsState(if (selected == null || selected == index) 1f else .45f, label = "categoryDim")
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .selectable(selected == index) { selected = if (selected == index) null else index }
                    .heightIn(min = 56.dp).padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CategoryBadge(bucket.label, size = 38.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(bucket.label, Modifier.weight(1f), color = SolanceDesign.text.copy(alpha = dim),
                            style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(money(bucket.amount), color = SolanceDesign.text.copy(alpha = dim), style = MaterialTheme.typography.titleSmall)
                        Text(formatPercent(bucket.amount / total * 100), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
                    }
                    ProgressBar((bucket.amount / total).toFloat(), color = categoryAccent(bucket.label).copy(alpha = dim), height = 5.dp)
                }
            }
        }
    }
}

/** Barras pequeñas con el gasto a lo largo del período visible. */
@Composable
fun SpendStrip(buckets: List<Double>, modifier: Modifier = Modifier) {
    val max = buckets.maxOrNull()?.coerceAtLeast(1.0) ?: return
    val progress = rememberChartProgress(buckets)
    val color = accentInk
    val track = SolanceDesign.surfaceAlt
    Canvas(modifier.fillMaxWidth().height(44.dp).semantics { contentDescription = "Gasto a lo largo del período" }) {
        val gap = 3.dp.toPx()
        val w = (size.width - gap * (buckets.size - 1)) / buckets.size
        buckets.forEachIndexed { i, value ->
            val h = if (value <= 0) 3.dp.toPx() else (size.height * (value / max).toFloat() * progress.value).coerceAtLeast(5.dp.toPx())
            drawRoundRect(
                if (value <= 0) track else color, Offset(i * (w + gap), size.height - h), Size(w, h),
                androidx.compose.ui.geometry.CornerRadius(minOf(3.dp.toPx(), w / 2)),
            )
        }
    }
}

/** "12% más que", o "3.4 veces lo de" cuando el porcentaje deja de decir algo. */
fun changeText(now: Double, before: Double, period: String): String {
    val ratio = now / before
    val change = (ratio - 1) * 100
    return when {
        kotlin.math.abs(change) < 1 -> "Igual que $period"
        ratio >= 3 -> String.format(FormatUtils.mexicanLocale, "%.1f veces lo de %s", ratio, period).replace("de el ", "del ")
        else -> "${formatPercent(kotlin.math.abs(change))} ${if (change > 0) "más" else "menos"} que $period"
    }
}

fun formatPercent(value: Double): String = String.format(FormatUtils.mexicanLocale, "%.0f%%", value)
