package com.example.solanceapp.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.SolSun
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Contorno de pétalos: con 12 es el sol; con menos, las flores del confeti. */
fun petalPath(center: Offset, radius: Float, petals: Int = 12, depth: Float = .26f): Path = Path().apply {
    val steps = petals * 14
    for (step in 0 until steps) {
        val angle = step * 2.0 * PI / steps
        val r = radius * (1f + depth * (.5 + .5 * cos(petals * angle)).pow(.7).toFloat() - depth / 2)
        val x = center.x + r * cos(angle).toFloat()
        val y = center.y + r * sin(angle).toFloat()
        if (step == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** El sol como forma: el botón de agregar y la marca de las tarjetas. */
object SunShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(petalPath(Offset(size.width / 2, size.height / 2), size.minDimension / 2 / 1.13f))
}

/** Cómo está el sol. Solo tiene cara al pagar y cuando una pantalla está vacía. */
enum class SunMood { PLAIN, UP, GO, COOL }

private class Glasses {
    val lenses = path("M-92-46h84q2 58-40 58t-44-58zM8-46h84q-2 58-44 58t-40-58z")
    val shine = path("M-72-34h17l-18 27zM28-34h17l-18 27z")
    val mouth = path("M-46 34h92q-4 54-46 54t-46-54z")
    val tongue = path("M-26 74q26-20 52 0-11 14-26 14t-26-14z")
    val open = path("M-20 36h44q-2 28-22 28t-22-28z")
    val smile = path("M-17 40q17 15 34 0")

    /** El blanco del ojo, para que el párpado no se salga de él. */
    val white = Path().apply { addOval(androidx.compose.ui.geometry.Rect(-26f, -34f, 26f, 34f)) }

    private fun path(data: String) = PathParser().parsePathString(data).toPath()
}

/**
 * El sol, dibujado para llenar el espacio que se le dé. [look] mueve las pupilas (de -1 a 1) y
 * parpadea de vez en cuando, salvo que la persona haya quitado las animaciones.
 */
@Composable
fun SunFace(mood: SunMood, modifier: Modifier = Modifier, look: () -> Offset = { Offset.Zero },
    /** De 0 a 1, cuánto han bajado los lentes de [SunMood.COOL]. */
    glasses: () -> Float = { 1f }) {
    val body = remember { petalPath(Offset.Zero, 150f) }
    val parts = remember { Glasses() }
    val still = animationsDisabled()
    val lid = remember { Animatable(0f) }
    if (!still && (mood == SunMood.UP || mood == SunMood.GO)) LaunchedEffect(Unit) {
        while (true) {
            delay(2_200L + Random.nextLong(2_600))
            lid.animateTo(1f, tween(70)); lid.animateTo(0f, tween(110))
        }
    }
    Canvas(modifier) {
        val unit = size.minDimension / 340f
        translate(size.width / 2, size.height / 2) {
            scale(unit, unit, Offset.Zero) {
                drawPath(body, SolSun)
                when (mood) {
                    SunMood.PLAIN -> Unit
                    SunMood.COOL -> {
                        val down = glasses()
                        drawPath(parts.mouth, SolInk); drawPath(parts.tongue, Color(0xFFFF4B2B))
                        if (down < 1f) { eye(parts.white, -29f, Offset(0f, -13f * (1f - down)), 0f); eye(parts.white, 29f, Offset(0f, -13f * (1f - down)), 0f) }
                        if (down > 0f) translate(0f, (1f - down) * -330f) {
                            drawLine(SolInk, Offset(-104f, -44f), Offset(104f, -44f), 11f, StrokeCap.Round)
                            drawPath(parts.lenses, SolInk); drawPath(parts.shine, Color.White)
                        }
                    }
                    else -> {
                        val rest = if (mood == SunMood.UP) Offset(1f, -13f) else Offset(9f, 2f)
                        val gaze = look()
                        val pupil = Offset((rest.x + gaze.x * 11f).coerceIn(-12f, 12f), (rest.y + gaze.y * 14f).coerceIn(-15f, 15f))
                        eye(parts.white, -29f, pupil, lid.value); eye(parts.white, 29f, pupil, lid.value)
                        if (mood == SunMood.UP) drawPath(parts.smile, SolInk, style = Stroke(9f, cap = StrokeCap.Round))
                        else drawPath(parts.open, SolInk)
                    }
                }
            }
        }
    }
}

private fun DrawScope.eye(white: Path, x: Float, pupil: Offset, lid: Float) = translate(x, -14f) {
    drawOval(Color.White, Offset(-25f, -33f), Size(50f, 66f))
    drawOval(SolInk, Offset(pupil.x - 13f, pupil.y - 17f), Size(26f, 34f))
    drawCircle(Color.White, 4.5f, Offset(pupil.x + 4f, pupil.y - 7f))
    if (lid > 0f) {
        clipPath(white) { drawRect(SolSun, Offset(-28f, -36f), Size(56f, 72f * lid)) }
        if (lid > .8f) drawLine(SolInk, Offset(-20f, 4f), Offset(20f, 4f), 7f, StrokeCap.Round)
    }
}

/** El sol girando despacio, mientras algo carga. */
@Composable
fun SpinningSun(modifier: Modifier = Modifier) {
    val body = remember { petalPath(Offset.Zero, 1f) }
    val turn by if (animationsDisabled()) remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    else rememberInfiniteTransition(label = "sun").animateFloat(0f, 360f, infiniteRepeatable(tween(2_600, easing = LinearEasing)), label = "sunTurn")
    Canvas(modifier.graphicsLayer { rotationZ = turn }) {
        translate(size.width / 2, size.height / 2) { scale(size.minDimension / 2.26f, size.minDimension / 2.26f, Offset.Zero) { drawPath(body, SolSun) } }
    }
}
