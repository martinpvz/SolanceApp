package com.example.solanceapp.ui.components

import kotlin.math.hypot
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.layout.Spacer
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.solanceapp.ui.theme.StatusBarOver
import com.example.solanceapp.ui.theme.shrinkToFit
import kotlinx.coroutines.launch

/** Se terminó de pagar algo: la pantalla entera es del color de la tarjeta y el sol se pone los lentes. */
@Composable
fun Celebration(title: String, message: String, tone: CardTone, onDone: () -> Unit, onUndo: (() -> Unit)?) {
    BackHandler(onBack = onDone)
    StatusBarOver(tone.fill, tone.fill)
    val haptics = LocalHapticFeedback.current
    // Con el teléfono acostado el título cede lugar al sol.
    val low = LocalConfiguration.current.screenHeightDp < 480
    val still = animationsDisabled()
    val enter = remember { Animatable(if (still) 1f else 0f) }
    val glasses = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        if (still) return@LaunchedEffect
        launch { enter.animateTo(1f, spring(.5f, 170f)) }
        glasses.animateTo(1f, tween(460, delayMillis = 520))
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    val turn by if (still) remember { mutableFloatStateOf(0f) }
    else rememberInfiniteTransition(label = "rays").animateFloat(0f, 360f, infiniteRepeatable(tween(60_000, easing = LinearEasing)), label = "raysTurn")
    Box(
        Modifier.fillMaxSize().background(tone.fill)
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
    ) {
        val pale = tone.pale(.26f)
        Spacer(Modifier.fillMaxSize().drawWithCache {
            // Se arma de nuevo si cambia el tamaño, y alcanza la esquina más lejana en cualquier orientación.
            val center = Offset(size.width / 2, size.height * .36f)
            val reach = hypot(size.width / 2, size.height)
            val ray = Path().apply { moveTo(center.x, center.y); lineTo(center.x - reach * .085f, center.y - reach); lineTo(center.x + reach * .085f, center.y - reach); close() }
            onDrawBehind { repeat(12) { rotate(it * 30f + 15f + turn, center) { drawPath(ray, pale) } } }
        })
        Confetti()
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(top = 24.dp), contentAlignment = Alignment.Center) {
                SunFace(SunMood.COOL, Modifier.sizeIn(maxWidth = 380.dp, maxHeight = 380.dp).aspectRatio(1f).graphicsLayer {
                    scaleX = enter.value; scaleY = enter.value; rotationZ = -8f + (1f - enter.value) * -120f
                }, glasses = { glasses.value })
            }
            Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, Modifier.shrinkToFit(), color = tone.ink, style = MaterialTheme.typography.displayLarge.copy(fontSize = if (low) 84.sp else 136.sp, lineHeight = if (low) 78.sp else 122.sp), maxLines = 1, softWrap = false)
                Text(message, Modifier.padding(top = 6.dp, bottom = 28.dp), color = tone.ink, style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 24.sp), textAlign = TextAlign.Center)
            }
            BigButton("Qué paz", onDone, Modifier.fillMaxWidth(), color = tone.ink, ink = tone.fill)
            if (onUndo != null) TextLink("Deshacer", onUndo, Modifier.padding(end = 12.dp), color = tone.ink)
            Box(Modifier.heightIn(min = 12.dp))
        }
    }
}
