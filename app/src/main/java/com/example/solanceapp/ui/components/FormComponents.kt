package com.example.solanceapp.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.CircleShape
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
import com.example.solanceapp.ui.theme.LocalAccent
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

/** Monto que se está capturando. Cada cifra entra desde abajo al teclearla. */
@Composable
fun AmountEntry(amount: String, caption: String?, modifier: Modifier = Modifier, captionColor: Color = SolanceDesign.textDim) {
    val shown = groupThousands(amount.ifBlank { "0" })
    val size = when {
        shown.length <= 7 -> 60.sp
        shown.length <= 10 -> 48.sp
        else -> 38.sp
    }
    val style = MaterialTheme.typography.displayLarge.copy(fontSize = size, lineHeight = size * 1.1f)
    val color = if (amount.isBlank()) SolanceDesign.textFaint else SolanceDesign.text
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.heightIn(min = 72.dp).padding(horizontal = 20.dp).shrinkToFit().clearAndSetSemantics { contentDescription = "Monto: $$shown pesos" },
            verticalAlignment = Alignment.CenterVertically) {
            Text("$", color = SolanceDesign.textDim, style = style)
            // Al editar, el monto ya guardado aparece completo; después solo se mueve lo que cambia.
            val ready = remember { booleanArrayOf(false) }
            var digits = 0
            shown.forEach { char ->
                // La coma se identifica por las cifras que tiene antes: al recorrerse no arrastra a las demás.
                val id = if (char == ',') "coma$digits" else "${digits++}$char"
                key(id) { EnteringChar(char, ready[0] && char != ',', color, style) }
            }
            SideEffect { ready[0] = amount.isNotBlank() || ready[0] }
        }
        if (caption != null) Text(caption, color = captionColor, style = MaterialTheme.typography.bodyMedium)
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
    Column(modifier) {
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", ".", "0", "back").chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { key ->
                    Box(
                        Modifier.weight(1f).height(54.dp)
                            .semantics { contentDescription = if (key == "back") "Borrar" else "Tecla $key" }
                            .springTap {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onPress(key)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (key == "back") Icon(SolIcons.Backspace, null, Modifier.size(24.dp), tint = SolanceDesign.text)
                        else Text(key, Modifier.clearAndSetSemantics { }, color = SolanceDesign.text, style = MaterialTheme.typography.headlineLarge)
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
    onDone: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val border by animateColorAsState(
        when {
            error != null -> SolanceDesign.danger
            focused -> accentInk
            else -> Color.Transparent
        },
        tween(SolMotion.SHORT), label = "fieldBorder",
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            cursorBrush = SolidColor(accentInk),
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = SolanceDesign.text),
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
                Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(18.dp))
                    .background(SolanceDesign.surface).border(1.5.dp, border, RoundedCornerShape(18.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (icon != null) Icon(icon, null, Modifier.size(20.dp), tint = SolanceDesign.textDim)
                Column(Modifier.weight(1f)) {
                    Text(label, Modifier.clearAndSetSemantics { }, color = if (error != null) SolanceDesign.danger else SolanceDesign.textDim,
                        style = MaterialTheme.typography.labelSmall)
                    Row {
                        if (prefix != null) Text(prefix, color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyLarge)
                        Box(Modifier.weight(1f)) {
                            if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, Modifier.clearAndSetSemantics { },
                                color = SolanceDesign.textFaint, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                            field()
                        }
                    }
                }
            }
        }
        if (error != null) Text(error, Modifier.padding(start = 16.dp), color = SolanceDesign.danger, style = MaterialTheme.typography.bodySmall)
    }
}

/**
 * Confirmación al guardar: una palomita breve y una vibración antes de regresar. Con
 * [celebrate], además, confeti y el motivo: es para cuando se termina de pagar algo.
 */
@Composable
fun SavedOverlay(visible: Boolean, onFinished: () -> Unit, celebrate: String? = null) {
    if (!visible) return
    val haptics = LocalHapticFeedback.current
    val scale = remember { Animatable(0.4f) }
    val hold = remember { Animatable(0f) }
    val still = animationsDisabled()
    LaunchedEffect(Unit) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        scale.animateTo(1f, spring(0.55f, 420f))
        // Sin animaciones, el sistema las termina al instante: la confirmación igual debe alcanzar a leerse.
        if (still) delay(if (celebrate != null) 1_500 else 500)
        else hold.animateTo(1f, tween(if (celebrate != null) 1100 else 120))
        onFinished()
    }
    Box(
        Modifier.fillMaxSize().background(SolanceDesign.bg.copy(alpha = 0.82f)).semantics { contentDescription = "Guardado" }
            // Ya se guardó: nada de lo que está debajo debe responder.
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(28.dp)) {
            Box(
                Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }
                    .size(112.dp).clip(CircleShape).background(LocalAccent.current),
                contentAlignment = Alignment.Center,
            ) { Icon(SolIcons.Check, null, Modifier.size(56.dp), tint = SolanceDesign.onAccent) }
            if (celebrate != null) Text(celebrate, Modifier.padding(horizontal = 32.dp), color = SolanceDesign.text,
                style = MaterialTheme.typography.headlineSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        if (celebrate != null) Confetti()
    }
}
