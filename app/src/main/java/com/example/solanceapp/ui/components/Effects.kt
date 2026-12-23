package com.example.solanceapp.ui.components

import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import com.example.solanceapp.ui.theme.SolSun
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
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

private class Confetto(random: Random) {
    val angle = -PI.toFloat() / 2 + (random.nextFloat() - .5f) * 2.4f
    val speed = .55f + random.nextFloat() * .85f
    val spin = (random.nextFloat() - .5f) * 1100f
    val size = .018f + random.nextFloat() * .028f
    val shape = random.nextInt(3)
    val color = random.nextInt(5)
    val delay = random.nextFloat() * .12f
}

/** Confeti de flores para los momentos que lo merecen: saldar una tarjeta o una compra. */
@Composable
fun Confetti(modifier: Modifier = Modifier) {
    if (animationsDisabled()) return
    val pieces = remember { Random(System.nanoTime()).let { random -> List(90) { Confetto(random) } } }
    val time = remember { Animatable(0f) }
    LaunchedEffect(Unit) { time.animateTo(1f, tween(1900, easing = LinearEasing)) }
    val colors = listOf(Color(0xFFD8FF3E), Color(0xFF2B35FF), Color(0xFFFF4B2B), Color.White, SolSun)
    val flowers = remember { listOf(4 to .4f, 5 to .45f, 8 to .24f).map { (petals, depth) -> petalPath(Offset.Zero, 1f, petals, depth) } }
    Canvas(modifier.fillMaxSize()) {
        val origin = Offset(size.width / 2, size.height * .46f)
        pieces.forEach { piece ->
            val t = (time.value - piece.delay).coerceAtLeast(0f)
            if (t <= 0f) return@forEach
            val reach = size.width * piece.speed
            val x = origin.x + cos(piece.angle) * reach * t * 1.5f
            val y = origin.y + sin(piece.angle) * reach * t * 1.7f + size.height * 1.05f * t * t
            val side = size.width * piece.size
            translate(x, y) {
                rotate(piece.spin * t, Offset.Zero) {
                    scale(side, side, Offset.Zero) {
                        drawPath(flowers[piece.shape], colors[piece.color], alpha = (1.6f * (1f - t / (1f - piece.delay))).coerceIn(0f, 1f))
                    }
                }
            }
        }
    }
}
