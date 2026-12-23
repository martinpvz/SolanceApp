package com.example.solanceapp.ui.components

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.LocalHideAmounts
import com.example.solanceapp.ui.theme.SolMotion
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentInk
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
    color: Color = SolanceDesign.textDim,
) {
    Text(text = text, modifier = modifier, color = color, style = MaterialTheme.typography.labelMedium)
}

@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            modifier = Modifier.weight(1f).semantics { heading() },
            color = SolanceDesign.text,
            style = MaterialTheme.typography.headlineSmall,
        )
        trailing?.invoke()
    }
}

/** Enlace de texto a la derecha de un título de sección. */
@Composable
fun TextLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.heightIn(min = 48.dp).springTap(onClick = onClick).padding(start = 12.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Text(text, color = accentInk, style = MaterialTheme.typography.labelLarge)
    }
}

/** Superficie base: se separa del fondo por tono, sin contorno. */
@Composable
fun SolSurface(
    modifier: Modifier = Modifier,
    padded: Boolean = true,
    radius: Dp = SolanceDesign.radius,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .then(if (onClick != null) Modifier.springTap(onClick = onClick) else Modifier)
            .clip(RoundedCornerShape(radius))
            .background(SolanceDesign.surface)
            .then(if (padded) Modifier.padding(SolanceDesign.padCard) else Modifier),
        content = { content() },
    )
}

@Composable
fun SolDivider(modifier: Modifier = Modifier) = HorizontalDivider(modifier, color = SolanceDesign.line)

/** Barra superior de las pantallas secundarias. */
@Composable
fun SolTopBar(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (onBack != null) IconBtn(SolIcons.Back, "Volver", onBack)
        Column(Modifier.weight(1f).padding(start = if (onBack == null) 4.dp else 0.dp)) {
            Text(
                title,
                modifier = Modifier.semantics { heading() },
                color = SolanceDesign.text,
                style = if (onBack == null) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) Text(
                subtitle, color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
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
    val bg by animateColorAsState(
        if (selected) LocalAccent.current else SolanceDesign.surfaceAlt, tween(SolMotion.MEDIUM), label = "chipBg",
    )
    val fg = if (selected) SolanceDesign.onAccent else SolanceDesign.text
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(bg)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (dot != null) Box(
            Modifier.size(10.dp).clip(CircleShape).background(dot)
                .then(if (selected) Modifier.border(1.dp, SolanceDesign.onAccent, CircleShape) else Modifier),
        )
        if (icon != null) Icon(icon, null, Modifier.size(16.dp), tint = fg)
        Text(label, color = fg, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Botón principal. Deshabilitado pierde el color, para que se note que no responde. */
@Composable
fun BigButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = LocalAccent.current,
    icon: ImageVector? = null,
    outlined: Boolean = false,
    enabled: Boolean = true,
) {
    val bg by animateColorAsState(
        if (outlined || !enabled) SolanceDesign.surfaceAlt else color, tween(SolMotion.MEDIUM), label = "buttonBg",
    )
    val haptics = LocalHapticFeedback.current
    val fg = when {
        !enabled -> SolanceDesign.textFaint
        outlined -> SolanceDesign.text
        color == LocalAccent.current -> SolanceDesign.onAccent
        else -> SolanceDesign.onColor(color, minContrast = 4.5f)
    }
    Row(
        modifier = modifier
            .springTap(enabled = enabled) { haptics.tick(); onClick() }
            .heightIn(min = 56.dp)
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp), tint = fg)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = fg, style = MaterialTheme.typography.titleMedium, maxLines = 1)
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
    tint: Color = SolanceDesign.text,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .springTap(enabled = enabled, onClick = onClick)
            .size(48.dp)
            .clip(CircleShape)
            .background(
                when {
                    active -> LocalAccent.current
                    filled -> SolanceDesign.surfaceAlt
                    else -> Color.Transparent
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, Modifier.size(20.dp), tint = if (active) SolanceDesign.onAccent else if (enabled) tint else tint.copy(alpha = .3f))
    }
}

/** Dato con su etiqueta. */
@Composable
fun StatBlock(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = SolanceDesign.text,
    sub: String? = null,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Eyebrow(label)
        Text(value, Modifier.shrinkToFit(), color = valueColor, style = MaterialTheme.typography.titleLarge, maxLines = 1)
        if (sub != null) Text(sub, color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
    }
}

/** Fila de etiqueta y valor. */
@Composable
fun MetricLine(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = SolanceDesign.text) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
        Text(value, color = valueColor, style = MaterialTheme.typography.titleSmall)
    }
}

/** Barra de avance que se llena al aparecer y se mueve cuando cambia el valor. */
@Composable
fun ProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = accentInk,
    track: Color = SolanceDesign.surfaceAlt,
    height: Dp = 8.dp,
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

/** Anillo de avance. */
@Composable
fun Donut(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = accentInk,
    strokeWidth: Dp = 12.dp,
    trackColor: Color = SolanceDesign.surfaceAlt,
    centerContent: (@Composable () -> Unit)? = null,
) {
    val shown = rememberAnimatedValue(progress.coerceIn(0f, 1f))
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = strokeWidth.toPx()
            val side = size.minDimension - sw
            val topLeft = Offset((size.width - side) / 2f, (size.height - side) / 2f)
            val stroke = Stroke(sw, cap = StrokeCap.Round)
            drawArc(trackColor, 0f, 360f, false, topLeft, Size(side, side), style = stroke)
            if (shown.value > 0f) drawArc(color, -90f, 360f * shown.value, false, topLeft, Size(side, side), style = stroke)
        }
        if (centerContent != null) Box(Modifier.padding(strokeWidth + 4.dp).shrinkToFit()) { centerContent() }
    }
}

/**
 * Monto principal: sube de cero la primera vez y después corre del valor anterior al nuevo.
 * El lector de pantalla recibe siempre el valor final.
 */
@Composable
fun MoneyDisplay(
    amount: Double,
    modifier: Modifier = Modifier,
    integerSize: TextUnit = 52.sp,
    decimalSize: TextUnit = 24.sp,
    color: Color = SolanceDesign.text,
    dimColor: Color = SolanceDesign.textDim,
    animate: Boolean = true,
    /** Falso en contenido que se descubre al deslizar: contar desde cero ahí solo estorba. */
    countUp: Boolean = true,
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
    val minor = MoneyMath.toMinor(abs(shown))
    val style = MaterialTheme.typography.displayLarge.copy(fontSize = integerSize, lineHeight = integerSize * 1.1f)
    val text = buildAnnotatedString {
        withStyle(SpanStyle(color = dimColor)) { append(if (shown < 0 && !hidden) "-$" else "$") }
        if (hidden) {
            append(" ••••")
        } else {
            append("%,d".format(java.util.Locale.US, minor / 100))
            withStyle(SpanStyle(color = dimColor, fontSize = decimalSize, letterSpacing = (-0.5).sp)) {
                append(".%02d".format(java.util.Locale.US, minor % 100))
            }
        }
    }
    val spoken = if (hidden) "Monto oculto" else FormatUtils.formatCurrency(amount)
    Text(
        text = text,
        modifier = modifier.shrinkToFit().clearAndSetSemantics { contentDescription = spoken },
        color = color,
        style = style,
        maxLines = 1,
    )
}

/** Texto de monto grande sin animación, para captura con teclado. */
@Composable
fun HeavyAmount(text: String, color: Color, fontSize: TextUnit, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        style = MaterialTheme.typography.displayLarge.copy(fontSize = fontSize, lineHeight = fontSize * 1.1f),
        maxLines = 1,
    )
}

/** Fila de compra: categoría, descripción, contexto y monto. */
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
    val date = remember(dateMillis) { FormatUtils.formatDayMonth(dateMillis) }
    val status = when {
        duplicate -> "¿Cobro doble?"
        isPaid -> "Pagada"
        isReserved -> "Apartada"
        isMsi && msiMonths > 0 -> "$msiPaid de $msiMonths MSI"
        partiallyPaid -> "Restante"
        else -> null
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.springTap(onClick = onClick) else Modifier)
            .heightIn(min = 72.dp)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        MerchantBadge(description, category)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                description,
                color = SolanceDesign.text,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (showCard) Box(Modifier.size(7.dp).clip(CircleShape).background(cardAccent))
                Text(
                    listOfNotNull(cardLast4.takeIf { showCard }, date.takeIf { showDate }, category).joinToString(" · "),
                    color = SolanceDesign.textDim,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                money(if (partiallyPaid) remaining!! else amount),
                color = if (isPaid) SolanceDesign.textDim else SolanceDesign.text,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
            )
            if (status != null) Text(
                status,
                color = if (duplicate) SolanceDesign.warning else if (isPaid) SolanceDesign.positive else SolanceDesign.textDim,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
            )
        }
    }
}

/** Grupo de filas de Ajustes. */
@Composable
fun SolSettingsGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.padding(horizontal = 20.dp).padding(top = 24.dp)) {
        Text(
            title,
            Modifier.padding(start = 4.dp, bottom = 10.dp).semantics { heading() },
            color = SolanceDesign.textDim,
            style = MaterialTheme.typography.labelLarge,
        )
        SolSurface(padded = false, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 16.dp), content = content)
        }
    }
}

/** Fila de Ajustes con icono y valor, interruptor o flecha. */
@Composable
fun SolSettingRow(
    icon: ImageVector,
    iconBg: Color,
    label: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    detail: String? = null,
    toggle: Boolean? = null,
    onToggleChange: ((Boolean) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    labelColor: Color = SolanceDesign.text,
    last: Boolean = false,
    enabled: Boolean = true,
    detailColor: Color = SolanceDesign.textDim,
) {
    val iconTint = SolanceDesign.ink(iconBg)
    Column(modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    when {
                        toggle != null && onToggleChange != null ->
                            Modifier.toggleable(toggle, enabled, role = Role.Switch, onValueChange = onToggleChange)
                        onClick != null -> Modifier.springTap(onClick = onClick)
                        else -> Modifier
                    }
                )
                .heightIn(min = 64.dp)
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IconBadge(icon, iconTint, size = 40.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(label, color = labelColor, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp))
                if (detail != null) Text(detail, color = detailColor, style = MaterialTheme.typography.bodySmall)
            }
            if (value != null) Text(value, color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
            if (toggle != null) SolToggle(on = toggle)
            else if (onClick != null) Icon(
                SolIcons.Next, null, Modifier.size(16.dp), tint = SolanceDesign.textFaint,
            )
        }
        if (!last) SolDivider(Modifier.padding(start = 54.dp))
    }
}

/** Interruptor. La fila que lo contiene aporta el toque y la semántica. */
@Composable
fun SolToggle(on: Boolean, modifier: Modifier = Modifier, onChange: ((Boolean) -> Unit)? = null) {
    val track by animateColorAsState(
        if (on) LocalAccent.current else SolanceDesign.surfaceAlt, tween(SolMotion.MEDIUM), label = "toggleTrack",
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
            .border(1.dp, if (on) Color.Transparent else SolanceDesign.lineStrong, CircleShape),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier.offset { androidx.compose.ui.unit.IntOffset(x.roundToPx(), 0) }.size(26.dp).clip(CircleShape)
                .background(if (on) SolanceDesign.onAccent else SolanceDesign.textFaint),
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

/** Atajo de Inicio: placa con icono y nombre debajo. */
@Composable
fun QuickAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    solid: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    Column(
        modifier = modifier.springTap { haptics.tick(); onClick() }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.size(60.dp).clip(RoundedCornerShape(21.dp)).background(if (solid) LocalAccent.current else SolanceDesign.surface)
                .border(1.dp, if (solid) Color.Transparent else SolanceDesign.line, RoundedCornerShape(21.dp)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, Modifier.size(27.dp), tint = if (solid) SolanceDesign.onAccent else accentInk) }
        Text(label, Modifier.padding(horizontal = 2.dp).shrinkToFit(), color = SolanceDesign.text, style = MaterialTheme.typography.labelMedium.copy(letterSpacing = (-.2).sp), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
    }
}

/** Estado vacío o de error, con una salida clara. */
@Composable
fun MessageState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (icon != null) Box(
            Modifier.padding(bottom = 6.dp), contentAlignment = Alignment.Center,
        ) { IconBadge(icon, accentInk, size = 76.dp) }
        Text(title, color = SolanceDesign.text, style = MaterialTheme.typography.headlineSmall,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text(message, color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (actionLabel != null) BigButton(actionLabel, onAction, Modifier.padding(top = 10.dp))
    }
}
