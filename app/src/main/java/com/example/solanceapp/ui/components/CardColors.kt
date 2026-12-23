package com.example.solanceapp.ui.components

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import com.example.solanceapp.data.model.CardColorPalette
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.ui.theme.SolOnAccent
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.fieldColor
import kotlin.math.sqrt

/**
 * Única fuente del color de una tarjeta. Antes cada pantalla lo calculaba a su manera y la
 * misma tarjeta podía verse azul en el carrusel y magenta en la barra de saldo.
 */
internal fun resolveCardGradient(gradientId: String?): List<Color> {
    val gradient = CardColorPalette.getGradientById(gradientId) ?: return defaultGradient
    return listOf(Color(gradient.primaryColor), Color(gradient.secondaryColor))
}

/** Tarjetas sin color elegido: el verde lima de la marca, como se han visto siempre. */
private val defaultGradient = listOf(Color(0xFFD8FF3E), Color(0xFFB4EE2E))

internal fun cardBrush(gradientId: String?): Brush = Brush.linearGradient(resolveCardGradient(gradientId))

/** Texto encima de la tarjeta: blanco o negro, el que mejor se lea en todo el degradado. */
internal fun cardContentColor(gradientId: String?): Color {
    val colors = resolveCardGradient(gradientId)
    val samples = colors + lerp(colors.first(), colors.last(), 0.5f)
    fun worst(ink: Color) = samples.minOf { SolanceDesign.contrast(ink, it) }
    return if (worst(Color.White) >= 3.2f || worst(Color.White) > worst(SolOnAccent)) Color.White else SolOnAccent
}

/** Texto secundario de la tarjeta: más tenue solo donde el color de fondo lo permite sin dejar de leerse. */
internal fun cardSoftColor(gradientId: String?): Color {
    val ink = cardContentColor(gradientId)
    val soft = ink.copy(alpha = .78f)
    val colors = resolveCardGradient(gradientId)
    val readable = (colors + lerp(colors.first(), colors.last(), .5f)).all { SolanceDesign.contrast(soft.compositeOver(it), it) >= 4.5f }
    return if (readable) soft else ink
}

/** Una pantalla o placa del color de una tarjeta: [fill] de fondo e [ink], el mismo color casi negro o casi blanco, encima. */
data class CardTone(val fill: Color, val ink: Color) {
    /** Panel dentro de la placa, sin dejar de ser del mismo color. */
    val panel: Color get() {
        val dark = ink.red + ink.green + ink.blue < 1.5f
        val light = lerp(fill, Color.White, if (dark) .42f else .16f)
        // Con texto claro, aclarar el fondo puede quitarle legibilidad: entonces se oscurece.
        return if (dark || SolanceDesign.contrast(ink, light) >= 4.8f) light else lerp(fill, Color.Black, .24f)
    }

    /** Tono claro para mosaicos e iconos con el mismo texto encima. */
    fun pale(amount: Float): Color = lerp(fill, if (ink.red + ink.green + ink.blue < 1.5f) Color.White else Color.Black, amount)

    companion object {
        fun of(fill: Color): CardTone {
            val target = if (SolanceDesign.contrast(Color.Black, fill) >= SolanceDesign.contrast(Color.White, fill)) Color.Black else Color.White
            // Tinta teñida del mismo color; si no alcanza a leerse bien, se acerca al negro o al blanco puros.
            var mix = .86f
            while (mix < 1f && SolanceDesign.contrast(lerp(fill, target, mix), fill) < 5f) mix += .02f
            return CardTone(fill, lerp(fill, target, mix.coerceAtMost(1f)))
        }

        /** La misma tarjeta con la luz apagada: fondo hondo y su color en el texto. */
        fun dimmed(fill: Color, background: Color): CardTone {
            val low = lerp(background, fill, .2f)
            var step = 0f
            while (step < 1f && SolanceDesign.contrast(lerp(fill, Color.White, step), low) < 5f) step += .05f
            return CardTone(low, lerp(fill, Color.White, step))
        }
    }
}

private fun distance(a: Color, b: Color): Float {
    val x = a.convert(ColorSpaces.Oklab); val y = b.convert(ColorSpaces.Oklab)
    val l = x.red - y.red; val g = x.green - y.green; val m = x.blue - y.blue
    return sqrt(l * l + g * g + m * m)
}

/** Variantes que se prueban, de la más parecida a la más distinta, cuando un color ya está ocupado. */
private val shifts = listOf(0f, .3f, -.28f, .52f, -.48f, .7f, -.62f)
private const val DISTINCT = .085f

/**
 * Color de cada tarjeta cuando se ven juntas. Dos tarjetas del mismo color, o una del color del
 * fondo, se separan aclarando u oscureciendo la segunda: así nunca se confunden.
 */
internal fun cardFills(cards: List<CreditCard>, background: Color): Map<Long, Color> {
    val taken = mutableListOf(background)
    return cards.sortedBy { it.id }.associate { card ->
        val base = resolveCardGradient(card.customGradientId).first()
        val options = shifts.map { lerp(base, if (it >= 0) Color.White else Color.Black, kotlin.math.abs(it)) }
        val fill = options.firstOrNull { option -> taken.all { distance(it, option) >= DISTINCT } }
            ?: options.maxBy { option -> taken.minOf { distance(it, option) } }
        taken += fill
        card.id to fill
    }
}

/** Pantalla pintada del color de una tarjeta: los campos y opciones que van encima toman su tono. */
internal val LocalTone = compositionLocalOf<CardTone?> { null }

/** Colores ya repartidos entre todas las tarjetas, para que cada una sea del mismo tono en toda la app. */
internal val LocalCardFills = staticCompositionLocalOf<Map<Long, Color>> { emptyMap() }

@Composable
internal fun rememberCardFills(cards: List<CreditCard>): Map<Long, Color> {
    val background = fieldColor
    val shared = LocalCardFills.current
    return if (cards.all { it.id in shared }) shared else remember(cards, background) { cardFills(cards, background) }
}

@Composable @ReadOnlyComposable
internal fun cardFill(card: CreditCard?): Color =
    card?.let { LocalCardFills.current[it.id] } ?: resolveCardGradient(card?.customGradientId).first()

/** Color de la tarjeta para puntos y barras sobre la superficie actual. */
@Composable @ReadOnlyComposable
internal fun cardDot(card: CreditCard?): Color = SolanceDesign.ink(cardFill(card), minContrast = 3f)

/** Colores de la pantalla de esta tarjeta, iguales en claro y en oscuro: es el momento de verla encendida. */
@Composable
internal fun cardTone(card: CreditCard?): CardTone {
    val fill = cardFill(card)
    return remember(fill) { CardTone.of(fill) }
}
