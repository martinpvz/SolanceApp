package com.example.solanceapp.ui.components

import kotlin.math.ceil
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.graphics.graphicsLayer
import com.example.solanceapp.ui.theme.SolOrange
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import com.example.solanceapp.ui.theme.AmountStyle
import com.example.solanceapp.ui.theme.DISPLAY_CAP
import com.example.solanceapp.ui.theme.actionFill
import com.example.solanceapp.ui.theme.onAction
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.theme.LocalHideAmounts
import com.example.solanceapp.ui.theme.SolMotion
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.shrinkToFit
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.MoneyMath
import kotlin.math.abs

/** Texto de un monto; respeta la opción de ocultarlos. */
@Composable
fun money(amount: Double): String =
    if (LocalHideAmounts.current) HIDDEN_AMOUNT else FormatUtils.formatCurrency(amount)

const val HIDDEN_AMOUNT = "$ ••••"

/** Etiqueta pequeña que acompaña a un dato. */
@Composable
fun Eyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = toneSoft,
) {
    Text(text = text, modifier = modifier, color = color, style = MaterialTheme.typography.labelMedium)
}

@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = toneInk,
    /** Junto a varios botones el título se encoge en vez de partirse en dos renglones. */
    oneLine: Boolean = false,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = text,
            modifier = Modifier.weight(1f).then(if (oneLine) Modifier.wrapContentWidth(Alignment.Start).shrinkToFit() else Modifier).semantics { heading() },
            color = color,
            style = MaterialTheme.typography.headlineMedium,
            maxLines = if (oneLine) 1 else Int.MAX_VALUE,
        )
        trailing?.invoke()
    }
}

/** Enlace de texto a la derecha de un título de sección. */
@Composable
fun TextLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = toneAccent) {
    Box(
        modifier = modifier.heightIn(min = 48.dp).springTap(onClick = onClick).padding(start = 12.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Text(text, color = color, style = MaterialTheme.typography.labelLarge)
    }
}

/** Barra superior: el título es pequeño porque lo grande es lo que cuenta la pantalla. */
@Composable
fun SolTopBar(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    ink: Color = toneInk,
    actions: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(start = if (onBack == null) 26.dp else 12.dp, end = 12.dp, top = 4.dp).heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (onBack != null) IconBtn(SolIcons.Back, "Volver", onBack, filled = false, tint = ink)
        Column(Modifier.weight(1f)) {
            Text(title, Modifier.semantics { heading() }, color = ink, style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, color = ink.copy(alpha = .84f), style = MaterialTheme.typography.bodySmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        actions()
    }
}

/** Opción seleccionable. El color de relleno se anima al cambiar. */
@Composable
fun SolChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    dot: Color? = null,
) {
    val tone = LocalTone.current
    val bg by animateColorAsState(
        if (selected) tone?.ink ?: actionFill else tone?.panel ?: SolanceDesign.surface, tween(SolMotion.MEDIUM), label = "chipBg",
    )
    val fg = if (selected) tone?.fill ?: onAction else tone?.ink ?: SolanceDesign.text
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(bg)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        if (dot != null) Box(
            Modifier.size(12.dp).clip(CircleShape).background(dot)
                // El borde separa del fondo a los colores claros.
                .border(1.5.dp, if (selected) fg else fg.copy(alpha = .6f), CircleShape),
        )
        if (icon != null) Icon(icon, null, Modifier.size(16.dp), tint = fg)
        Text(label, color = fg, style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp), maxLines = 1)
    }
}

/** Botón principal. Deshabilitado pierde el color, para que se note que no responde. */
@Composable
fun BigButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = toneAction,
    /** Texto e icono; sin él se elige el que se lea sobre [color]. */
    ink: Color? = null,
    icon: ImageVector? = null,
    outlined: Boolean = false,
    enabled: Boolean = true,
) {
    val action = toneAction
    val bg by animateColorAsState(
        if (!enabled) LocalTone.current?.panel ?: SolanceDesign.surfaceAlt else if (outlined) Color.Transparent else color, tween(SolMotion.MEDIUM), label = "buttonBg",
    )
    val haptics = LocalHapticFeedback.current
    val fg = when {
        !enabled -> LocalTone.current?.ink?.copy(alpha = .5f) ?: SolanceDesign.textFaint
        ink != null -> ink
        outlined -> toneInk
        color == action -> toneOnAction
        else -> SolanceDesign.onColor(color, minContrast = 4.5f)
    }
    Row(
        modifier = modifier
            .springTap(enabled = enabled) { haptics.tick(); onClick() }
            .heightIn(min = 60.dp)
            .clip(CircleShape)
            .background(bg)
            .then(if (outlined && enabled) Modifier.border(2.5.dp, fg, CircleShape) else Modifier)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp), tint = fg)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, Modifier.shrinkToFit(), color = fg, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), maxLines = 1)
    }
}

/** Botón de icono con área táctil de 48 dp. */
@Composable
fun IconBtn(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    filled: Boolean = true,
    tint: Color = toneInk,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .springTap(enabled = enabled, onClick = onClick)
            .size(48.dp)
            .clip(CircleShape)
            .background(
                when {
                    active -> toneAction
                    filled -> LocalTone.current?.panel ?: SolanceDesign.surfaceAlt
                    else -> Color.Transparent
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, Modifier.size(24.dp), tint = if (active) toneOnAction else if (enabled) tint else tint.copy(alpha = .3f))
    }
}

/** Fila de etiqueta y valor. */
@Composable
fun MetricLine(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = toneInk) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), color = toneSoft, style = MaterialTheme.typography.titleSmall)
        Text(value, color = valueColor, style = AmountStyle)
    }
}

/** Barra de avance que se llena al aparecer y se mueve cuando cambia el valor. */
@Composable
fun ProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = toneAccent,
    track: Color = LocalTone.current?.panel ?: SolanceDesign.surfaceAlt,
    height: Dp = 16.dp,
) {
    val shown = rememberAnimatedValue(progress.coerceIn(0f, 1f))
    Canvas(modifier.fillMaxWidth().height(height)) {
        val r = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = r)
        val w = size.width * shown.value
        if (w > 0f) drawRoundRect(color, size = Size(w.coerceAtLeast(size.height), size.height), cornerRadius = r)
    }
}

/** Anima de 0 al valor la primera vez, y después entre un valor y el siguiente. */
@Composable
private fun rememberAnimatedValue(target: Float): androidx.compose.runtime.State<Float> {
    val value = remember { Animatable(0f) }
    LaunchedEffect(target) { value.animateTo(target, tween(SolMotion.CHART, easing = SolMotion.Emphasized)) }
    return value.asState()
}

/**
 * Monto principal: sube de cero la primera vez y después corre del valor anterior al nuevo.
 * El lector de pantalla recibe siempre el valor final.
 */
@Composable
fun MoneyDisplay(
    amount: Double,
    modifier: Modifier = Modifier,
    size: TextUnit = 84.sp,
    color: Color = toneInk,
    animate: Boolean = true,
    /** Falso en contenido que se descubre al deslizar: contar desde cero ahí solo estorba. */
    countUp: Boolean = true,
    /** Falso en los totales enormes: ahí los centavos solo le quitan tamaño a la cifra. */
    cents: Boolean = true,
) {
    val hidden = LocalHideAmounts.current
    var settled by rememberSaveable { mutableDoubleStateOf(if (animate && countUp) 0.0 else amount) }
    val fraction = remember { Animatable(1f) }
    var from by remember { mutableDoubleStateOf(settled) }
    LaunchedEffect(amount) {
        // Con el monto oculto no hay nada que ver contar.
        if (!animate || hidden || settled == amount) {
            settled = amount
            return@LaunchedEffect
        }
        // Si cambia a media animación, sigue desde la cifra que se está viendo.
        from += (settled - from) * fraction.value
        fraction.snapTo(0f)
        settled = amount
        fraction.animateTo(1f, tween(900, easing = SolMotion.Emphasized))
    }
    val f = fraction.value
    val shown = if (f >= 1f) settled else from + (settled - from) * f
    // Los centavos se ven, o no, según la cifra final: mientras cuenta no aparecen y desaparecen.
    val minor = cents && MoneyMath.toMinor(amount) % 100 != 0L
    BigAmount(if (hidden) HIDDEN_AMOUNT else if (f >= 1f) amountText(shown, cents) else amountText(shown, minor, fixed = minor), modifier, size, color,
        // El tamaño lo decide la cifra final: mientras cuenta no crece ni se encoge.
        reserve = if (hidden) HIDDEN_AMOUNT else amountText(amount, cents), spoken = if (hidden) "Monto oculto" else FormatUtils.formatCurrency(amount))
}

/** "$1,234.50", y sin centavos cuando son cero. */
private fun amountText(amount: Double, cents: Boolean = true, fixed: Boolean = false): String {
    val minor = MoneyMath.toMinor(abs(amount)).let { if (cents) it else (it + 50) / 100 * 100 }
    val whole = (if (amount < 0) "-$" else "$") + "%,d".format(java.util.Locale.US, minor / 100)
    return if (minor % 100 == 0L && !fixed) whole else whole + ".%02d".format(java.util.Locale.US, minor % 100)
}

/** Monto corto y sin centavos, para frases y mosaicos. */
@Composable
fun roundMoney(amount: Double): String = if (LocalHideAmounts.current) HIDDEN_AMOUNT else amountText(amount, cents = false)

/** Monto grande y quieto, para placas y mosaicos. */
@Composable
fun StillAmount(amount: Double, size: TextUnit, color: Color, modifier: Modifier = Modifier, cents: Boolean = true) {
    val hidden = LocalHideAmounts.current
    BigAmount(if (hidden) HIDDEN_AMOUNT else amountText(amount, cents), modifier, size, color, spoken = if (hidden) "Monto oculto" else FormatUtils.formatCurrency(amount))
}

/**
 * Cifra con los centavos arriba, como en una etiqueta de precio. Si no cabe, se encoge completa. Mide
 * lo que se ve de los números, sin el aire que la letra trae arriba y abajo, para poder pegarla a lo demás.
 */
@Composable
fun BigAmount(text: String, modifier: Modifier = Modifier, size: TextUnit, color: Color, reserve: String = text, spoken: String = text) {
    val style = MaterialTheme.typography.displayLarge.copy(fontSize = size, lineHeight = size * 1.2f)
    val minor = style.copy(fontSize = size * CENTS, lineHeight = size * CENTS * 1.2f)
    val measurer = rememberTextMeasurer()
    val wanted = remember(reserve, size, LocalDensity.current) {
        measurer.measure(reserve.substringBefore('.'), style, maxLines = 1, softWrap = false).size.width +
            if ('.' in reserve) measurer.measure("." + reserve.substringAfter('.'), minor, maxLines = 1, softWrap = false).size.width else 0
    }
    Layout(
        content = {
            Text(text.substringBefore('.'), color = color, style = style, maxLines = 1, softWrap = false)
            if ('.' in text) Text("." + text.substringAfter('.'), color = color, style = minor, maxLines = 1, softWrap = false)
        },
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
        measurePolicy = remember(wanted, size) { AmountPolicy(wanted, size) },
    )
}

private class AmountPolicy(private val wanted: Int, private val size: TextUnit) : MeasurePolicy {
    // Para igualar la altura de dos mosaicos se pregunta cuánto mide la cifra sin dibujarla.
    private fun IntrinsicMeasureScope.heightFor(width: Int) = ceil(size.toPx() * (DISPLAY_CAP + OVERSHOOT * 2.4f) * minOf(1f, width / wanted.coerceAtLeast(1).toFloat())).toInt()
    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = heightFor(width)
    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int) = heightFor(width)
    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = wanted
    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int) = 0

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val parts = measurables.map { it.measure(Constraints()) }
        val cap = size.toPx() * DISPLAY_CAP
        val full = maxOf(wanted, parts.sumOf { it.width }).coerceAtLeast(1)
        val fit = if (constraints.hasBoundedWidth) minOf(1f, constraints.maxWidth / full.toFloat()) else 1f
        val width = (maxOf(wanted, parts.sumOf { it.width }) * fit).toInt().coerceIn(constraints.minWidth, constraints.maxWidth)
        // El signo de pesos y las comas se salen un poco de la altura de los números.
        val over = size.toPx() * OVERSHOOT
        val height = ((cap + over * 2.4f) * fit).toInt().coerceIn(constraints.minHeight, constraints.maxHeight)
        return layout(width, height) {
            var x = 0f
            parts.forEachIndexed { index, part ->
                val top = part[FirstBaseline] - over - if (index == 0) cap else cap * CENTS
                part.placeWithLayer(x.toInt(), (-top * fit).toInt()) { scaleX = fit; scaleY = fit; transformOrigin = TransformOrigin(0f, 0f) }
                x += part.width * fit
            }
        }
    }
}

private const val CENTS = .42f
private const val OVERSHOOT = .115f

/** "Hoy", "Ayer" o "19 de diciembre". */
internal fun dayText(millis: Long): String = when (FormatUtils.daysUntil(millis)) {
    0 -> "Hoy"
    -1 -> "Ayer"
    else -> FormatUtils.formatDayMonth(millis)
}

/** Compra suelta sobre la hoja, sin caja: su icono lleva el color de la tarjeta y el monto va condensado. */
@Composable
fun SolanceTxRow(
    description: String,
    category: String,
    dateMillis: Long,
    amount: Double,
    cardAccent: Color,
    cardLast4: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    remainingAmount: Double? = null,
    isMsi: Boolean = false,
    msiPaid: Int = 0,
    msiMonths: Int = 0,
    isPaid: Boolean = false,
    isReserved: Boolean = false,
    showCard: Boolean = true,
    showDate: Boolean = true,
    /** Se parece demasiado a otro cobro reciente. */
    duplicate: Boolean = false,
) {
    val remaining = remainingAmount?.coerceIn(0.0, amount)
    val partiallyPaid = remaining != null && remaining > 0.0 && MoneyMath.toMinor(remaining) < MoneyMath.toMinor(amount)
    val date = remember(dateMillis) { dayText(dateMillis) }
    val status = when {
        duplicate -> "¿Cobro doble?"
        isPaid -> "Pagada"
        isReserved -> "Apartada"
        isMsi && msiMonths > 0 -> "$msiPaid de $msiMonths meses"
        partiallyPaid -> "Falta"
        else -> null
    }
    FlatRow(
        title = description,
        detail = listOfNotNull(date.takeIf { showDate }, cardLast4.takeIf { showCard }?.let { "•• $it" }, status).joinToString(" · "),
        modifier = modifier, onClick = onClick, detailColor = if (duplicate) SolanceDesign.warning else toneSoft,
        leading = { MerchantBadge(description, category, fill = tileFill(cardAccent)) },
    ) {
        Text(money(if (partiallyPaid) remaining!! else amount), color = if (isPaid) toneSoft else toneInk, style = AmountStyle, maxLines = 1)
    }
}

/** Renglón base de toda la app: icono de color, dos líneas y lo que importa a la derecha. */
@Composable
fun FlatRow(
    title: String,
    detail: String?,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    detailColor: Color = toneSoft,
    detailLines: Int = 1,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().then(if (onClick != null) Modifier.springTap(onClickLabel = onClickLabel, onClick = onClick) else Modifier)
            .heightIn(min = 70.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, color = toneInk, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!detail.isNullOrEmpty()) Text(detail, color = detailColor, style = MaterialTheme.typography.bodyMedium, maxLines = detailLines, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

/** Interruptor. La fila que lo contiene aporta el toque y la semántica. */
@Composable
fun SolToggle(on: Boolean, modifier: Modifier = Modifier, onChange: ((Boolean) -> Unit)? = null) {
    val track by animateColorAsState(
        if (on) toneAction else LocalTone.current?.panel ?: SolanceDesign.surfaceAlt, tween(SolMotion.MEDIUM), label = "toggleTrack",
    )
    val x by animateDpAsState(
        if (on) 23.dp else 3.dp, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium), label = "toggleX",
    )
    Box(
        modifier
            .then(if (onChange != null) Modifier.toggleable(on, role = Role.Switch, onValueChange = onChange) else Modifier)
            .size(width = 52.dp, height = 32.dp)
            .clip(CircleShape)
            .background(track)
            .border(1.dp, if (on) Color.Transparent else toneInk.copy(alpha = .16f), CircleShape),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier.offset { androidx.compose.ui.unit.IntOffset(x.roundToPx(), 0) }.size(26.dp).clip(CircleShape)
                .background(if (on) toneOnAction else LocalTone.current?.ink ?: SolanceDesign.textFaint),
        )
    }
}

/**
 * Para piezas de tamaño fijo (tarjeta, barra, accesos): el texto sigue el tamaño elegido en
 * Android hasta donde cabe. El resto de la app crece sin límite.
 */
@Composable
fun CompactText(content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val limit = (LocalConfiguration.current.screenWidthDp / 411f * 1.12f).coerceIn(.85f, 1.3f)
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(limit)), content = content)
}

/** Estado vacío o de error, con una salida clara. El sol se asoma por un lado. */
@Composable
fun MessageState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Column(modifier.fillMaxWidth().clipToBounds().padding(start = 26.dp, end = 26.dp, top = 22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (icon == SolIcons.Warning) IconBadge(icon, SolOrange, size = 72.dp)
        Text(title, Modifier.semantics { heading() }, color = toneInk, style = MaterialTheme.typography.displaySmall)
        Text(message, Modifier.padding(end = 24.dp), color = toneInk, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, lineHeight = 24.sp))
        if (actionLabel != null) BigButton(actionLabel, onAction)
        if (icon != SolIcons.Warning) Box(Modifier.fillMaxWidth().height(230.dp), contentAlignment = Alignment.TopEnd) {
            SunFace(SunMood.UP, Modifier.requiredSize(270.dp).offset(x = 46.dp, y = 14.dp).graphicsLayer { rotationZ = 9f })
        }
    }
}
