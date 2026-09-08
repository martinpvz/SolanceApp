package com.example.solanceapp.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.runtime.remember
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.SolMono
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.utils.MoneyMath

/** Mono eyebrow label — small, uppercase, tracked. */
@Composable
fun Eyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = SolanceDesign.textFaint,
) {
    Text(
        text = text.uppercase(),
        modifier = modifier,
        color = color,
        fontFamily = SolMono,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.6.sp,
    )
}

@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Eyebrow(text = text)
        Spacer(Modifier.weight(1f))
        if (trailing != null) trailing()
    }
}

/** A rounded surface with a subtle 1px line — the design's "Surface" primitive. */
@Composable
fun SolSurface(
    modifier: Modifier = Modifier,
    padded: Boolean = true,
    radius: Dp = 20.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val base = modifier
        .clip(RoundedCornerShape(radius))
        .background(SolanceDesign.surface)
        .border(1.dp, SolanceDesign.line, RoundedCornerShape(radius))
    val tappable = if (onClick != null) base.springTap(onClick = onClick) else base
    Box(
        modifier = if (padded) tappable.padding(SolanceDesign.padCard) else tappable,
        content = { content() },
    )
}

/** Pill chip — active = solid accent, inactive = outlined. */
@Composable
fun SolChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = LocalAccent.current,
) {
    val bg = if (selected) activeColor else Color.White.copy(alpha = 0.04f)
    val fg = if (selected) SolanceDesign.onAccent else SolanceDesign.textDim
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .then(
                if (!selected) Modifier.border(1.dp, SolanceDesign.line, RoundedCornerShape(999.dp))
                else Modifier
            )
            .springTap(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Big neo-brutalist button. Solid by default, outlined variant available. */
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
    val bg = if (outlined) Color.Transparent else color
    val fg = if (outlined) color else SolanceDesign.onAccent
    val borderMod = if (outlined)
        Modifier.border(1.5.dp, color, RoundedCornerShape(18.dp)) else Modifier

    Row(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .then(borderMod)
            .springTap(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = text,
            color = fg,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
        )
    }
}

/** Small icon button — 40x40, rounded square. */
@Composable
fun IconBtn(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    tint: Color = SolanceDesign.text,
) {
    val accent = LocalAccent.current
    val bg = if (active) accent.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.04f)
    val fg = if (active) accent else tint
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, SolanceDesign.line, RoundedCornerShape(12.dp))
            .springTap(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier.size(18.dp),
        )
    }
}

/** Stat block: tiny eyebrow + bold tabular number. */
@Composable
fun StatBlock(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = SolanceDesign.text,
    sub: String? = null,
) {
    Column(modifier = modifier) {
        Eyebrow(text = label)
        Spacer(Modifier.height(6.dp))
        Text(
            text = value,
            color = valueColor,
            fontFamily = SolMono,
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.6).sp,
        )
        if (sub != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = sub,
                color = SolanceDesign.textFaint,
                fontSize = 11.sp,
            )
        }
    }
}

/** Donut chart — animated stroke. Renders empty track + colored arc. */
@Composable
fun Donut(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = LocalAccent.current,
    strokeWidth: Dp = 14.dp,
    trackColor: Color = Color.White.copy(alpha = 0.06f),
    centerContent: (@Composable () -> Unit)? = null,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(140.dp)) {
            val sw = strokeWidth.toPx()
            val arcSize = Size(size.minDimension - sw, size.minDimension - sw)
            val topLeft = Offset(
                (size.width - arcSize.width) / 2f,
                (size.height - arcSize.height) / 2f,
            )
            // Track
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = sw, cap = StrokeCap.Round),
            )
            // Progress
            drawArc(
                brush = SolidColor(color),
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = sw, cap = StrokeCap.Round),
            )
        }
        if (centerContent != null) Box(contentAlignment = Alignment.Center) { centerContent() }
    }
}

/** Money display — splits "$" + integer + ".00" with mono and dim fractional. */
@Composable
fun MoneyDisplay(
    amount: Double,
    modifier: Modifier = Modifier,
    integerSize: androidx.compose.ui.unit.TextUnit = 44.sp,
    decimalSize: androidx.compose.ui.unit.TextUnit = 18.sp,
    color: Color = SolanceDesign.text,
    dimColor: Color = SolanceDesign.textDim,
) {
    val abs = kotlin.math.abs(amount)
    val whole = abs.toLong()
    val cents = ((abs - whole) * 100).toLong().coerceIn(0, 99)
    val sign = if (amount < 0) "-" else ""
    val annotated = buildAnnotatedString {
        withStyle(
            SpanStyle(
                color = dimColor,
                fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
                fontSize = decimalSize,
                fontWeight = FontWeight.Black,
            )
        ) { append("$sign$") }
        withStyle(
            SpanStyle(
                color = color,
                fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
                fontSize = integerSize,
                fontWeight = FontWeight.Black,
                letterSpacing = (-2.0).sp,
            )
        ) { append(formatThousands(whole)) }
        withStyle(
            SpanStyle(
                color = dimColor,
                fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
                fontSize = decimalSize,
                fontWeight = FontWeight.Black,
            )
        ) { append(".%02d".format(cents)) }
    }
    Text(text = annotated, modifier = modifier)
}

/** Per-category color (matches mockup palette). */
fun categoryAccent(category: String): Color = when (category) {
    "Comida y Bebidas" -> SolanceDesign.magentaWarm
    "Supermercado"     -> SolanceDesign.amber
    "Transporte"       -> SolanceDesign.cyan
    "Entretenimiento"  -> SolanceDesign.violet
    "Salud"            -> SolanceDesign.emerald
    "Ropa y Accesorios"-> SolanceDesign.magenta
    "Servicios"        -> SolanceDesign.lime
    "Tecnología"       -> SolanceDesign.cyan
    "Viajes"           -> SolanceDesign.emerald
    "Hogar"            -> SolanceDesign.lime
    "Educación"        -> SolanceDesign.violet
    else               -> SolanceDesign.textDim
}

/** Per-category icon. */
fun categoryIcon(category: String): androidx.compose.ui.graphics.vector.ImageVector = when (category) {
    "Comida y Bebidas" -> Icons.Default.Restaurant
    "Supermercado"     -> Icons.Default.ShoppingCart
    "Transporte"       -> Icons.Default.DirectionsCar
    "Entretenimiento"  -> Icons.Default.MusicNote
    "Salud"            -> Icons.Default.LocalHospital
    "Ropa y Accesorios"-> Icons.Default.Checkroom
    "Servicios"        -> Icons.Default.Build
    "Tecnología"       -> Icons.Default.PhoneIphone
    "Viajes"           -> Icons.Default.Flight
    "Hogar"            -> Icons.Default.Home
    "Educación"        -> Icons.Default.School
    else               -> Icons.Default.Sell
}

private fun formatThousands(n: Long): String {
    val s = n.toString()
    val sb = StringBuilder()
    var count = 0
    for (i in s.length - 1 downTo 0) {
        sb.append(s[i])
        count++
        if (count % 3 == 0 && i != 0) sb.append(',')
    }
    return sb.reverse().toString()
}

/**
 * Heavy money/number text — stacks a stroked text behind a filled text to
 * visually thicken the glyphs beyond what FontWeight.Black can do on devices
 * (like Samsung) whose default font lacks a true Black variant.
 */
@Composable
fun HeavyAmount(
    text: String,
    color: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier,
    letterSpacing: androidx.compose.ui.unit.TextUnit = (-2.0).sp,
    strokeWidthPx: Float = (fontSize.value / 16f).coerceAtLeast(1.5f),
) {
    val baseStyle = androidx.compose.ui.text.TextStyle(
        color = color,
        fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
        fontSize = fontSize,
        fontWeight = FontWeight.Black,
        letterSpacing = letterSpacing,
    )
    Box(modifier = modifier) {
        // Stroke pass — thickens the outline
        Text(
            text = text,
            style = baseStyle.copy(
                drawStyle = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = strokeWidthPx,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round,
                ),
            ),
            maxLines = 1,
        )
        // Fill pass — solid color on top
        Text(
            text = text,
            style = baseStyle,
            maxLines = 1,
        )
    }
}

/**
 * Solance transaction row — matches the redesign mockup.
 * - Date pill on left (mono day + month abbrev)
 * - Category-tinted icon box (with accent dot if auto-detected)
 * - Description + meta (CAT · •last4 · MSI badge)
 * - Right: amount in tabular nums + thin MSI progress bar
 *
 * Pass `categoryAccent`/`categoryIcon` to color the category box.
 */
@Composable
fun SolanceTxRow(
    description: String,
    category: String,
    dateMillis: Long,
    amount: Double,
    cardAccent: Color,
    cardLast4: String,
    categoryAccent: Color,
    categoryIcon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    remainingAmount: Double? = null,
    isMsi: Boolean = false,
    msiPaid: Int = 0,
    msiMonths: Int = 0,
    isPaid: Boolean = false,
    isReserved: Boolean = false,
    autoDetected: Boolean = false,
    showCard: Boolean = true,
) {
    val cal = remember(dateMillis) {
        java.util.Calendar.getInstance().apply { timeInMillis = dateMillis }
    }
    val day = cal.get(java.util.Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
    val months = listOf("ENE","FEB","MAR","ABR","MAY","JUN","JUL","AGO","SEP","OCT","NOV","DIC")
    val mon = months[cal.get(java.util.Calendar.MONTH)]
    val opacity = if (isPaid) 0.55f else 1f
    val normalizedRemaining = remainingAmount?.coerceIn(0.0, amount)
    val isPartiallyPaid = normalizedRemaining != null &&
        normalizedRemaining > 0.0 &&
        MoneyMath.toMinor(normalizedRemaining) < MoneyMath.toMinor(amount)
    val displayedAmount = if (isPartiallyPaid) normalizedRemaining else amount

    Row(
        modifier = modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.springTap(onClick = onClick) else it }
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Date pill
        Column(
            modifier = Modifier
                .width(40.dp)
                .height(46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.025f * opacity))
                .border(1.dp, SolanceDesign.line, RoundedCornerShape(12.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = day,
                color = SolanceDesign.text.copy(alpha = opacity),
                fontFamily = SolMono,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
            )
            Text(
                text = mon,
                color = SolanceDesign.textFaint,
                fontFamily = SolMono,
                fontSize = 8.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp,
            )
        }
        Spacer(Modifier.width(10.dp))

        // Category icon
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(categoryAccent.copy(alpha = 0.12f))
                .border(1.dp, categoryAccent.copy(alpha = 0.25f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = categoryIcon,
                contentDescription = null,
                tint = categoryAccent,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(10.dp))

        // Description + meta
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = description,
                color = SolanceDesign.text.copy(alpha = opacity),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                textDecoration = if (isPaid)
                    androidx.compose.ui.text.style.TextDecoration.LineThrough
                else null,
            )
            Spacer(Modifier.height(2.dp))
            // Meta: render as a single Text with inline AnnotatedString to avoid Row layout issues
            val metaAnnotated = androidx.compose.ui.text.buildAnnotatedString {
                withStyle(
                    androidx.compose.ui.text.SpanStyle(
                        color = SolanceDesign.textFaint,
                        fontFamily = SolMono,
                        fontSize = 10.sp,
                        letterSpacing = 0.6.sp,
                    )
                ) { append(category.uppercase()) }
                if (showCard) {
                    withStyle(
                        androidx.compose.ui.text.SpanStyle(
                            color = SolanceDesign.textFaint,
                            fontSize = 10.sp,
                        )
                    ) { append(" · ") }
                    withStyle(
                        androidx.compose.ui.text.SpanStyle(
                            color = cardAccent,
                            fontFamily = SolMono,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.4.sp,
                        )
                    ) { append("•$cardLast4") }
                }
                if (isMsi && msiMonths > 0) {
                    withStyle(
                        androidx.compose.ui.text.SpanStyle(
                            color = LocalAccent.current,
                            fontFamily = SolMono,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp,
                        )
                    ) { append("  MSI $msiPaid/$msiMonths") }
                }
                if (isReserved) {
                    withStyle(
                        androidx.compose.ui.text.SpanStyle(
                            color = LocalAccent.current,
                            fontFamily = SolMono,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp,
                        )
                    ) { append("  APARTADO") }
                }
                if (isPartiallyPaid) {
                    withStyle(
                        androidx.compose.ui.text.SpanStyle(
                            color = LocalAccent.current,
                            fontFamily = SolMono,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp,
                        )
                    ) { append("  RESTANTE") }
                }
            }
            Text(
                text = metaAnnotated,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.width(8.dp))

        Text(
            text = "$" + "%,.2f".format(displayedAmount),
            color = if (isPaid) SolanceDesign.textDim else SolanceDesign.text,
            fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
            fontSize = 15.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = (-0.3).sp,
            maxLines = 1,
        )
    }
}

/**
 * Section group used on Settings — eyebrow title + a SolSurface containing rows
 * separated by 1px dividers. Matches the Solance mockup.
 */
@Composable
fun SolSettingsGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(modifier = modifier.padding(horizontal = 20.dp)) {
        Eyebrow(
            text = title,
            modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(SolanceDesign.surface)
                .border(1.dp, SolanceDesign.line, RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp),
        ) {
            Column { content() }
        }
    }
}

/**
 * Settings row — colored icon box + label + (value | toggle | chevron).
 * Pass `last = true` on the final row to skip the bottom divider.
 */
@Composable
fun SolSettingRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconBg: Color,
    label: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    toggle: Boolean? = null,
    onToggleChange: ((Boolean) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    labelColor: Color = SolanceDesign.text,
    last: Boolean = false,
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .let {
                    when {
                        toggle != null && onToggleChange != null ->
                            it.springTap { onToggleChange(!toggle) }
                        onClick != null -> it.springTap(onClick = onClick)
                        else -> it
                    }
                }
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = SolanceDesign.onAccent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = label,
                color = labelColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            when {
                toggle != null -> SolToggle(
                    on = toggle,
                    onChange = { onToggleChange?.invoke(it) },
                )
                value != null -> Text(
                    text = value,
                    color = SolanceDesign.textFaint,
                    fontFamily = SolMono,
                    fontSize = 13.sp,
                )
                onClick != null -> Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = SolanceDesign.textFaint,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        if (!last) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(SolanceDesign.line),
            )
        }
    }
}

/** Solance toggle — pill with accent color when on, dark when off. */
@Composable
fun SolToggle(on: Boolean, onChange: (Boolean) -> Unit) {
    val accent = LocalAccent.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .background(if (on) accent else SolanceDesign.surfaceAlt)
            .springTap { onChange(!on) }
            .padding(3.dp),
        horizontalArrangement = if (on) Arrangement.End else Arrangement.Start,
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(if (on) SolanceDesign.onAccent else SolanceDesign.textFaint),
        )
        Spacer(modifier = Modifier.width(if (on) 0.dp else 18.dp))
    }
}

/** Quick-action tile — used on Home (Compra/Pago/Análisis row). */
@Composable
fun QuickAction(
    label: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    solid: Boolean = false,
) {
    val bg = if (solid) color else color.copy(alpha = 0.10f)
    val fg = if (solid) SolanceDesign.onAccent else color
    val borderColor = if (solid) Color.Transparent else color.copy(alpha = 0.3f)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .springTap(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}
