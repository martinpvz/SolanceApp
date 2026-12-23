package com.example.solanceapp.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.SolanceDesign
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Toque leve al cambiar de opción o abrir algo. */
fun HapticFeedback.tick() = performHapticFeedback(HapticFeedbackType.TextHandleMove)

/** La persona quitó las animaciones en los ajustes de Android. */
@Composable
fun animationsDisabled(): Boolean {
    val context = LocalContext.current
    return remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

/**
 * Luz de color detrás del contenido. Se mueve con [shift], por ejemplo al deslizar entre
 * tarjetas; quieta no redibuja nada, así que no gasta batería.
 */
fun Modifier.aurora(first: () -> Color, second: () -> Color, strength: Float, shift: () -> Float = { 0f }) = drawBehind {
    val width = size.width
    if (width <= 0f) return@drawBehind
    val area = Size(width, width * 1.35f)
    fun glow(color: Color, center: Offset, radius: Float, alpha: Float) = drawRect(
        Brush.radialGradient(0f to color.copy(alpha = alpha), .55f to color.copy(alpha = alpha * .32f), 1f to Color.Transparent,
            center = center, radius = radius),
        size = area,
    )
    val s = shift()
    glow(first(), Offset(width * (.18f + s * .28f), width * .02f), width * .95f, strength)
    glow(second(), Offset(width * (.98f - s * .30f), width * .34f), width * .80f, strength * .72f)
}

private class Confetto(random: Random) {
    val angle = -PI.toFloat() / 2 + (random.nextFloat() - .5f) * 2.4f
    val speed = .55f + random.nextFloat() * .85f
    val spin = (random.nextFloat() - .5f) * 1100f
    val size = .012f + random.nextFloat() * .014f
    val color = random.nextInt(5)
    val delay = random.nextFloat() * .12f
}

/** Confeti para los momentos que lo merecen: saldar una tarjeta o una compra. */
@Composable
fun Confetti(modifier: Modifier = Modifier) {
    if (animationsDisabled()) return
    val pieces = remember { Random(System.nanoTime()).let { random -> List(90) { Confetto(random) } } }
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) { time.animateTo(1f, tween(1900, easing = LinearEasing)) }
    val colors = listOf(LocalAccent.current, Color(0xFFFF6FAE), Color(0xFF4FA8FF), Color(0xFFFFB224), SolanceDesign.positive)
    Canvas(modifier.fillMaxSize()) {
        val origin = Offset(size.width / 2, size.height * .46f)
        pieces.forEach { piece ->
            val t = (time.value - piece.delay).coerceAtLeast(0f)
            if (t <= 0f) return@forEach
            val reach = size.width * piece.speed
            val x = origin.x + cos(piece.angle) * reach * t * 1.5f
            val y = origin.y + sin(piece.angle) * reach * t * 1.7f + size.height * 1.05f * t * t
            val side = size.width * piece.size
            rotate(piece.spin * t, Offset(x, y)) {
                drawRect(colors[piece.color], Offset(x - side / 2, y - side), Size(side, side * 1.9f), alpha = (1.6f * (1f - t / (1f - piece.delay))).coerceIn(0f, 1f))
            }
        }
    }
}
