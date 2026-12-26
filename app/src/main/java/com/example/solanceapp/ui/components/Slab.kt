package com.example.solanceapp.ui.components

import androidx.compose.runtime.derivedStateOf
import com.example.solanceapp.ui.theme.fadingBackground
import androidx.compose.ui.text.style.TextOverflow
import com.example.solanceapp.ui.theme.AmountStyle
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import com.example.solanceapp.ui.theme.rememberChartProgress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.solanceapp.ui.theme.StatusBarOver
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.ui.theme.screenInsets
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.AnimationSpec
import kotlinx.coroutines.Job
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.text.rememberTextMeasurer
import com.example.solanceapp.ui.theme.onAction
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.SolLilac
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.shrinkToFit
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Placas apiladas: solo se redondean arriba, y la siguiente cubre el pie de la anterior. */
val SlabShape = RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp)

/** Curva de los mosaicos grandes. */
val TileShape = RoundedCornerShape(36.dp)

/** Pantalla completa de un solo color: su barra, sus textos y sus botones toman ese tono. */
@Composable
internal fun ColorScreen(
    title: String, onBack: (() -> Unit)?, tone: CardTone, modifier: Modifier = Modifier, subtitle: String? = null,
    actions: @Composable () -> Unit = {},
    /** Lo que queda detrás de los botones de Android, si no es el mismo color. */
    bottom: Color = tone.fill,
    content: @Composable ColumnScope.() -> Unit,
) {
    StatusBarOver(tone.fill, bottom)
    CompositionLocalProvider(LocalTone provides tone) {
        Column(modifier.fillMaxSize().fadingBackground(tone.fill).screenInsets()) {
            SolTopBar(title, onBack, subtitle = subtitle, actions = actions)
            content()
        }
    }
}

/** El color de la placa que llega hasta abajo, según el `contentType` de sus renglones; [field] si ninguna. */
@Composable
internal fun LazyListState.bottomFill(fills: Map<Long, Color>, field: Color): Color {
    val card by remember(this) {
        derivedStateOf {
            val info = layoutInfo
            info.visibleItemsInfo.lastOrNull()?.takeIf { it.offset + it.size >= info.viewportEndOffset }?.contentType as? Long
        }
    }
    return fills[card] ?: field
}

/** Placa a todo lo ancho. Se dibuja sobre [under], el color de la placa que cubre. */
@Composable
internal fun Slab(
    tone: CardTone, under: Color, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, onClickLabel: String? = null,
    padding: PaddingValues = PaddingValues(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 28.dp), content: @Composable ColumnScope.() -> Unit,
) = CompositionLocalProvider(LocalTone provides tone) {
    Column(
        modifier.fillMaxWidth().background(under).clip(SlabShape).background(tone.fill)
            .then(if (onClick != null) Modifier.springTap(onClickLabel = onClickLabel, onClick = onClick) else Modifier).padding(padding),
        content = content,
    )
}

/** Mosaico de color. Con [lit] se queda encendido también en oscuro: es para lo que pide atención. */
@Composable
internal fun Tile(
    color: Color, modifier: Modifier = Modifier, lit: Boolean = false, onClick: (() -> Unit)? = null, onClickLabel: String? = null,
    padding: Dp = 20.dp, content: @Composable ColumnScope.() -> Unit,
) = ToneTile(if (lit) litTone(color) else screenTone(color), modifier, onClick, onClickLabel, padding, content)

@Composable
internal fun ToneTile(
    tone: CardTone, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, onClickLabel: String? = null,
    padding: Dp = 20.dp, content: @Composable ColumnScope.() -> Unit,
) = CompositionLocalProvider(LocalTone provides tone) {
    Column(
        modifier.then(if (onClick != null) Modifier.springTap(onClickLabel = onClickLabel, onClick = onClick) else Modifier)
            .clip(TileShape).background(tone.fill).padding(padding),
        verticalArrangement = Arrangement.SpaceBetween, content = content,
    )
}

/** Mosaico con icono, un dato grande y qué es. */
@Composable
internal fun StatTile(
    icon: ImageVector?, value: String, label: String, color: Color, modifier: Modifier = Modifier, lit: Boolean = false,
    size: Int = 44, minHeight: Int = 148, onClick: (() -> Unit)? = null,
) = Tile(color, modifier.heightIn(min = minHeight.dp), lit, onClick) {
    if (icon != null) Icon(icon, null, Modifier.size(30.dp), tint = toneInk)
    Column(Modifier.padding(top = 14.dp)) {
        BigAmount(value, size = size.sp, color = toneInk, spoken = value)
        Text(label, Modifier.padding(top = 2.dp), color = toneInk, style = MaterialTheme.typography.titleSmall)
    }
}

/** Mosaico que se llena desde abajo: lo lleno es lo usado. */
@Composable
internal fun FillTile(
    color: Color, share: Float, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, onClickLabel: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tone = screenTone(color)
    val level = rememberChartProgress(color)
    CompositionLocalProvider(LocalTone provides tone) {
        Column(
            modifier.then(if (onClick != null) Modifier.springTap(onClickLabel = onClickLabel, onClick = onClick) else Modifier)
                .clip(TileShape).background(tone.pale(.55f)).drawBehind {
                    val height = size.height * share.coerceIn(0f, 1f) * level.value
                    drawRect(tone.fill, Offset(0f, size.height - height), Size(size.width, height))
                }.padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween, content = content,
        )
    }
}

/** [fill], acercado lo necesario al blanco o al negro para que se lea [ink] encima. */
internal fun legibleUnder(ink: Color, fill: Color): Color {
    val away = if (SolanceDesign.contrast(Color.White, ink) > SolanceDesign.contrast(Color.Black, ink)) Color.White else Color.Black
    var step = 0f
    while (step < 1f && SolanceDesign.contrast(ink, lerp(fill, away, step)) < 4.6f) step += .05f
    return lerp(fill, away, step.coerceAtMost(1f))
}

/** Renglón que es su propia barra: cuánto es, de qué, y qué tanto representa. */
@Composable
internal fun FillPill(
    label: String, value: String, share: Float, color: Color, modifier: Modifier = Modifier, icon: ImageVector? = null, detail: String? = null,
    onClick: (() -> Unit)? = null, onClickLabel: String? = null,
) {
    val tone = screenTone(color)
    val level = rememberChartProgress(label)
    // En oscuro el relleno sube de luz: el tono apagado casi no se distingue de la hoja.
    val ink = if (SolanceDesign.isDark) SolanceDesign.text else SolInk
    val bar = remember(color, tone, ink) { legibleUnder(ink, if (SolanceDesign.isDark) lerp(tone.fill, color, .28f) else color) }
    Row(
        modifier.fillMaxWidth().then(if (onClick != null) Modifier.springTap(onClickLabel = onClickLabel, onClick = onClick) else Modifier)
            .clip(RoundedCornerShape(24.dp)).background(lerp(SolanceDesign.surface, bar, .22f))
            .drawBehind { drawRoundRect(bar, size = Size(size.width * share.coerceIn(0f, 1f) * level.value, size.height), cornerRadius = CornerRadius(24.dp.toPx())) }
            .heightIn(min = 68.dp).padding(horizontal = 18.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(27.dp), tint = ink)
        Column(Modifier.weight(1f)) {
            Text(label, color = ink, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (detail != null) Text(detail, color = ink, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(value, color = ink, style = AmountStyle, maxLines = 1)
    }
}

/** Título de un mosaico. Una sola palabra se encoge antes que partirse. */
@Composable
internal fun TileTitle(text: String) {
    val word = ' ' !in text.trim()
    Text(text, if (word) Modifier.shrinkToFit() else Modifier, color = toneInk, style = MaterialTheme.typography.headlineSmall, maxLines = if (word) 1 else 3, softWrap = !word)
}

/** Dos mosaicos de la misma altura. */
@Composable
fun TileRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) =
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)

/** Lo justo para que la cola de una «p» no toque el acento de la línea de abajo. */
private const val TITLE_LINE = .98f

/** Título enorme en varias líneas; se encoge completo si una no cabe. */
@Composable
fun BigTitle(vararg lines: String, modifier: Modifier = Modifier, color: Color = toneInk, size: Int = 112) {
    val base = MaterialTheme.typography.displayLarge
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier.clearAndSetSemantics { contentDescription = lines.joinToString(" "); heading() }) {
        val room = constraints.maxWidth
        // Todas las líneas van del mismo tamaño: el que permite la más larga.
        val fit = remember(room, size, base, lines.toList(), LocalDensity.current) {
            val widest = (lines.maxOfOrNull { measurer.measure(it, base.copy(fontSize = size.sp), softWrap = false, maxLines = 1).size.width } ?: 0).coerceAtLeast(1)
            minOf(1f, room / widest.toFloat() * .99f)
        }
        Text(lines.joinToString("\n"), color = color, style = base.copy(fontSize = size.sp * fit, lineHeight = size.sp * fit * TITLE_LINE), softWrap = false)
    }
}

/** Pantalla vacía completa: el sol se asoma desde abajo, mirando hacia lo que falta por hacer. */
@Composable
fun EmptyScreen(first: String, second: String, message: String, actionLabel: String?, onAction: () -> Unit, modifier: Modifier = Modifier) {
    val ink = if (SolanceDesign.isDark) SolLilac else SolInk
    val rise = remember { Animatable(1f) }
    LaunchedEffect(Unit) { rise.animateTo(0f, spring(.62f, 120f)) }
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val room = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            BigTitle(first, second, modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 20.dp), color = ink, size = 136)
            Text(message, Modifier.padding(start = 26.dp, end = 48.dp, top = 18.dp), color = ink, style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 25.sp))
            if (actionLabel != null) BigButton(actionLabel, onAction, Modifier.padding(start = 24.dp, top = 22.dp), color = ink, ink = if (SolanceDesign.isDark) SolInk else Color.White, icon = SolIcons.Add)
            Box(Modifier.fillMaxWidth().padding(top = 20.dp).height((room - 400.dp).coerceIn(240.dp, 460.dp)), contentAlignment = Alignment.TopCenter) {
                SunFace(SunMood.UP, Modifier.requiredSize(430.dp).graphicsLayer { translationY = 75.dp.toPx() + rise.value * size.height; rotationZ = 7f + rise.value * 40f })
            }
        }
    }
}

/** Fondo de [EmptyScreen], para que la barra superior quede del mismo color. */
val emptyField: Color get() = if (SolanceDesign.isDark) Color(0xFF1C1840) else SolLilac

/**
 * Botón que se desliza hasta el final para confirmar: evita registrar un pago por un toque sin querer.
 * Un lector de pantalla o un control externo lo activa como cualquier botón.
 */
@Composable
fun SlideToConfirm(label: String, spoken: String, onConfirm: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, track: Color = SolInk, ink: Color = Color.White) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val confirm by rememberUpdatedState(onConfirm)
    // El dedo mueve la posición al instante; solo el regreso y el final van animados.
    var shift by remember { mutableFloatStateOf(0f) }
    var motion by remember { mutableStateOf<Job?>(null) }
    // Desde que se suelta hasta que el sol empieza a regresar no se puede volver a confirmar.
    var confirming by remember { mutableStateOf(false) }
    suspend fun slideTo(target: Float, spec: AnimationSpec<Float>) = animate(shift, target, animationSpec = spec) { value, _ -> shift = value }
    BoxWithConstraints(
        modifier.fillMaxWidth().height(84.dp).background(if (enabled) track else LocalTone.current?.panel ?: SolanceDesign.surfaceAlt, CircleShape).clearAndSetSemantics {
            contentDescription = spoken
            role = Role.Button
            if (enabled) onClick { if (!confirming) confirm(); true } else disabled()
        },
        contentAlignment = Alignment.CenterStart,
    ) {
        // Puede cambiar con la pantalla abierta: los gestos leen siempre el ancho actual.
        val end by rememberUpdatedState(with(LocalDensity.current) { (maxWidth - 84.dp).toPx() }.coerceAtLeast(1f))
        val ready = enabled && !confirming
        // Un toque no registra nada, pero enseña hacia dónde se desliza.
        fun hint() { motion?.cancel(); motion = scope.launch { slideTo(end * .16f, tween(140)); slideTo(0f, spring(.4f, 300f)) } }
        // El gesto vive en el riel, que no se mueve: así el sol sigue al dedo sin quedarse atrás.
        Box(
            Modifier.fillMaxSize().pointerInput(ready) { if (ready) detectTapGestures { hint() } }.draggable(
                rememberDraggableState { delta -> shift = (shift + delta).coerceIn(0f, end) },
                Orientation.Horizontal, enabled = ready,
                onDragStarted = { motion?.cancel() },
                onDragStopped = {
                    val done = shift > end * .82f
                    // Se confirma en cuanto se suelta: volver a tomar el sol no puede cancelarlo ni repetirlo.
                    if (done && !confirming) { confirming = true; haptics.performHapticFeedback(HapticFeedbackType.LongPress); confirm() }
                    motion = scope.launch {
                        // Si faltó algo por revisar, el sol regresa a su lugar.
                        if (done) { slideTo(end, tween(90)); delay(450); confirming = false }
                        slideTo(0f, spring(.6f, 260f))
                    }
                },
            ),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                label, Modifier.fillMaxWidth().padding(start = 104.dp, end = 24.dp).shrinkToFit().graphicsLayer { alpha = 1f - (shift / end * 1.5f).coerceIn(0f, 1f) },
                color = if (enabled) ink else LocalTone.current?.ink ?: SolanceDesign.textFaint, style = MaterialTheme.typography.titleLarge, maxLines = 1,
            )
            SunFace(
                SunMood.GO,
                Modifier.offset { IntOffset(shift.toInt() - 4.dp.roundToPx(), 0) }.requiredSize(96.dp)
                    .graphicsLayer { rotationZ = shift / end * 360f; alpha = if (enabled) 1f else .45f },
                // Mientras rueda, mira hacia adelante.
                look = { Offset(shift / end, 0f) },
            )
        }
    }
}

/**
 * Fondo de una lista que empieza con el color [field] y a partir del elemento [start] es una hoja [sheet].
 * La hoja llega hasta abajo aunque su contenido sea corto o se esté moviendo.
 */
fun Modifier.fieldAndSheet(list: LazyListState, start: Int, field: Color, sheet: Color): Modifier = drawBehind {
    drawRect(field)
    val first = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index >= start } ?: return@drawBehind
    val top = (first.offset - list.layoutInfo.viewportStartOffset).toFloat() + if (first.index == start) 44.dp.toPx() else 0f
    drawRect(sheet, Offset(0f, top.coerceAtLeast(0f)))
}
