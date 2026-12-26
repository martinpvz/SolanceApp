package com.example.solanceapp.ui.components

import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.text.font.FontWeight
import com.example.solanceapp.ui.theme.fadingBackground
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.SolSun
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.theme.SolMotion
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentInk
import com.example.solanceapp.ui.theme.shrinkToFit
import com.example.solanceapp.ui.theme.springTap
import kotlinx.coroutines.delay

/** "1234.5" → "1,234.5": separa miles sin tocar lo que se está escribiendo. */
fun groupThousands(raw: String): String {
    val whole = raw.substringBefore('.')
    val grouped = whole.reversed().chunked(3).joinToString(",").reversed()
    return if ('.' in raw) grouped + "." + raw.substringAfter('.') else grouped
}

/** Monto que se está capturando. Llena el ancho y cada cifra entra desde abajo al teclearla. */
@Composable
fun AmountEntry(
    amount: String, caption: String?, modifier: Modifier = Modifier, captionColor: Color = toneInk,
    color: Color = toneInk,
) {
    val shown = groupThousands(amount.ifBlank { "0" })
    // Manda el alto de la pantalla: ni un teléfono chico ni la letra grande dejan sin lugar a lo demás.
    val room = LocalConfiguration.current.screenHeightDp * .168f
    val size = with(LocalDensity.current) { minOf(150f, room).coerceAtLeast(64f).dp.toSp() }
    val style = MaterialTheme.typography.displayLarge.copy(fontSize = size, lineHeight = size * 1.2f)
    val tone = if (amount.isBlank()) color.copy(alpha = .38f) else color
    Column(modifier.fillMaxWidth()) {
        // Solo la altura de las cifras: el aire que trae la letra separaría demasiado lo que va debajo.
        val height = with(LocalDensity.current) { size.toDp() }
        Box(Modifier.fillMaxWidth().height(height).padding(horizontal = 24.dp), contentAlignment = Alignment.CenterStart) {
            Row(Modifier.wrapContentHeight(unbounded = true).shrinkToFit().clearAndSetSemantics { contentDescription = "Monto: $$shown pesos" },
                verticalAlignment = Alignment.CenterVertically) {
                Text("$", color = tone, style = style)
                // Al editar, el monto ya guardado aparece completo; después solo se mueve lo que cambia.
                val ready = remember { booleanArrayOf(false) }
                var digits = 0
                shown.forEach { char ->
                    // La coma se identifica por las cifras que tiene antes: al recorrerse no arrastra a las demás.
                    val id = if (char == ',') "coma$digits" else "${digits++}$char"
                    key(id) { EnteringChar(char, ready[0] && char != ',', tone, style) }
                }
                SideEffect { ready[0] = amount.isNotBlank() || ready[0] }
            }
        }
        if (caption != null) Text(caption, Modifier.padding(horizontal = 26.dp).padding(top = 6.dp), color = captionColor, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun EnteringChar(char: Char, animate: Boolean, color: Color, style: TextStyle) {
    val shown = remember { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(SolMotion.MEDIUM, easing = SolMotion.Emphasized)) }
    Text(
        char.toString(), Modifier.graphicsLayer { alpha = shown.value; translationY = (1f - shown.value) * size.height / 3 },
        color = color, style = style,
    )
}

/** Teclado numérico propio, con respuesta táctil. Deja su lugar al de Android mientras se escribe un texto. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NumericKeypad(onPress: (String) -> Unit, modifier: Modifier = Modifier) {
    if (WindowInsets.isImeVisible) return
    val haptics = LocalHapticFeedback.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", ".", "0", "back").chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { key ->
                    Box(
                        Modifier.weight(1f).height(if (LocalConfiguration.current.screenHeightDp < 700) 48.dp else 54.dp)
                            .semantics { contentDescription = if (key == "back") "Borrar" else "Tecla $key" }
                            .springTap {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPress(key)
                            }.clip(RoundedCornerShape(24.dp)).background(if (SolanceDesign.isDark) SolanceDesign.surfaceAlt else SolanceDesign.surface),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (key == "back") Icon(SolIcons.Backspace, null, Modifier.size(24.dp), tint = SolanceDesign.text)
                        else CompactText { Text(key, Modifier.clearAndSetSemantics { }, color = SolanceDesign.text, style = MaterialTheme.typography.headlineLarge) }
                    }
                }
            }
        }
    }
}

internal fun handleKeypad(key: String, current: String, set: (String) -> Unit) {
    when (key) {
        "back" -> set(current.dropLast(1))
        "." -> if ('.' !in current) set(if (current.isEmpty()) "0." else "$current.")
        else -> set(if (current == "0" || current.isEmpty()) key else current + key)
    }
}

/**
 * Formulario con un monto: la pantalla se pinta del color [fill], el de la tarjeta elegida, y el teclado
 * vive en una hoja que sube desde abajo.
 */
@Composable
internal fun AmountScreen(
    title: String, onBack: () -> Unit, fill: Color, amount: String, caption: String?, subtitle: String? = null,
    actions: @Composable () -> Unit = {}, footer: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit,
) {
    val tone = remember(fill) { CardTone.of(fill) }
    val window = LocalConfiguration.current
    val form: @Composable (Modifier) -> Unit = { modifier ->
        ColorScreen(title, onBack, tone, modifier, subtitle, actions, bottom = SolanceDesign.bg) {
            AmountEntry(amount, caption, Modifier.padding(bottom = 8.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 14.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
        }
    }
    // Con el teléfono acostado el teclado va al lado: debajo no dejaría ver lo que se captura.
    if (window.screenHeightDp < 480 && window.screenWidthDp >= 560) Row(Modifier.fillMaxSize().fadingBackground(fill)) {
        form(Modifier.weight(1f).imePadding())
        Box(Modifier.width(340.dp).fillMaxHeight().verticalScroll(rememberScrollState(), reverseScrolling = true), contentAlignment = Alignment.BottomCenter) { FormFooter { footer() } }
    } else Column(Modifier.fillMaxSize()) {
        form(Modifier.weight(1f))
        Box(Modifier.fadingBackground(fill)) { FormFooter { footer() } }
    }
}

/** Campo de texto. La etiqueta queda dentro y nunca desaparece al escribir. */
@Composable
fun SolField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    accessibilityLabel: String = label,
    keyboardType: KeyboardType = KeyboardType.Text,
    icon: ImageVector? = null,
    prefix: String? = null,
    error: String? = null,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Next,
    visualTransformation: androidx.compose.ui.text.input.VisualTransformation = androidx.compose.ui.text.input.VisualTransformation.None,
    minLines: Int = 1,
    onDone: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val tone = LocalTone.current
    val dim = toneSoft
    val border by animateColorAsState(
        when {
            error != null -> tone?.ink ?: SolanceDesign.danger
            focused -> tone?.ink ?: accentInk
            else -> Color.Transparent
        },
        tween(SolMotion.SHORT), label = "fieldBorder",
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = minLines == 1,
            minLines = minLines,
            maxLines = minLines * 2 - 1,
            cursorBrush = SolidColor(tone?.ink ?: accentInk),
            textStyle = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, color = tone?.ink ?: SolanceDesign.text),
            visualTransformation = visualTransformation,
            keyboardActions = KeyboardActions(onDone = { onDone?.invoke(); defaultKeyboardAction(ImeAction.Done) }),
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                imeAction = imeAction,
                capitalization = if (keyboardType == KeyboardType.Text) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
            ),
            modifier = Modifier.fillMaxWidth()
                .onFocusChanged { focused = it.isFocused }
                .semantics {
                    contentDescription = accessibilityLabel
                    if (error != null) error(error)
                },
        ) { field ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(FieldShape)
                    .background(tone?.panel ?: restSurface).border(2.5.dp, border, FieldShape)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (icon != null) Icon(icon, null, Modifier.size(24.dp), tint = tone?.ink ?: SolanceDesign.text)
                Column(Modifier.weight(1f)) {
                    Text(label, Modifier.clearAndSetSemantics { }, color = if (error != null) tone?.ink ?: SolanceDesign.danger else dim,
                        style = MaterialTheme.typography.labelMedium)
                    Row {
                        if (prefix != null) Text(prefix, color = dim, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp))
                        Box(Modifier.weight(1f)) {
                            if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, Modifier.clearAndSetSemantics { },
                                color = toneSoft,
                                // Se distingue de lo escrito por lo delgada, no por lo tenue.
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp, fontWeight = FontWeight.Normal), maxLines = 1)
                            field()
                        }
                    }
                }
            }
        }
        if (error != null) Text(error, Modifier.padding(start = 18.dp), color = tone?.ink ?: SolanceDesign.danger, style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * Confirmación al guardar: el sol con una palomita y una vibración antes de regresar. Con [onUndo] espera un poco más
 * para dar tiempo de arrepentirse; tocar en otra parte regresa enseguida.
 */
@Composable
fun SavedOverlay(visible: Boolean, onFinished: () -> Unit, onUndo: (() -> Unit)? = null) {
    if (!visible) return
    val haptics = LocalHapticFeedback.current
    val scale = remember { Animatable(0.4f) }
    val hold = remember { Animatable(0f) }
    val still = animationsDisabled()
    var undoing by remember { mutableStateOf(false) }
    val finish by rememberUpdatedState(onFinished)
    LaunchedEffect(Unit) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        scale.animateTo(1f, spring(0.5f, 420f))
        // Sin animaciones, el sistema las termina al instante: la confirmación igual debe alcanzar a leerse.
        if (onUndo != null) delay(UNDO_MILLIS) else if (still) delay(500) else hold.animateTo(1f, tween(120))
        if (!undoing) finish()
    }
    Box(
        Modifier.fillMaxSize().background((LocalTone.current?.fill ?: SolanceDesign.bg).copy(alpha = 0.86f)).semantics { contentDescription = "Guardado" }
            // Ya se guardó: nada de lo que está debajo debe responder.
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val changes = awaitPointerEvent().changes
                        if (onUndo != null && changes.any { it.changedToUp() }) finish()
                        changes.forEach { it.consume() }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value; rotationZ = (scale.value - 1f) * 90f }.size(148.dp).background(SolSun, SunShape),
            contentAlignment = Alignment.Center,
        ) { Icon(SolIcons.Check, null, Modifier.size(64.dp), tint = SolInk) }
        if (onUndo != null) TextLink("Deshacer", { if (!undoing) { undoing = true; onUndo() } }, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 40.dp), color = toneInk)
    }
}

private const val UNDO_MILLIS = 2_800L
