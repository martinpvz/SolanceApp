package com.example.solanceapp.ui.components

import com.example.solanceapp.ui.theme.onAction
import com.example.solanceapp.ui.theme.actionFill
import com.example.solanceapp.ui.theme.accentInk
import com.example.solanceapp.ui.theme.SolDarkPalette
import com.example.solanceapp.ui.theme.SolLime
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import com.example.solanceapp.data.model.CardColorPalette
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.fieldColor
import kotlin.math.sqrt

/** Única fuente del color de una tarjeta. Sin color elegido es el verde lima de la marca, como siempre. */
internal fun cardColor(gradientId: String?): Color = CardColorPalette.getGradientById(gradientId)?.let { Color(it.color) } ?: SolLime

/** Una pantalla o placa del color de una tarjeta: [fill] de fondo e [ink], el mismo color casi negro o casi blanco, encima. */
data class CardTone(val fill: Color, val ink: Color) {
    /** Panel dentro de la placa, sin dejar de ser del mismo color. */
    val panel: Color get() {
        val dark = ink.red + ink.green + ink.blue < 1.5f
        val light = lerp(fill, Color.White, if (dark) .42f else .16f)
        // Con texto claro, aclarar el fondo puede quitarle legibilidad: entonces se oscurece.
        return if (dark || SolanceDesign.contrast(ink, light) >= 4.8f) light else lerp(fill, Color.Black, .24f)
    }

    /** Texto secundario: más tenue solo si se sigue leyendo. */
    val soft: Color = panel.let { panel ->
        // También se usa dentro de los paneles y campos, no solo sobre el fondo.
        listOf(.8f, .87f, .94f).map { ink.copy(alpha = it) }.firstOrNull { soft -> listOf(fill, panel).all { SolanceDesign.contrast(soft.compositeOver(it), it) >= 4.6f } } ?: ink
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
        val base = cardColor(card.customGradientId)
        val options = shifts.map { lerp(base, if (it >= 0) Color.White else Color.Black, kotlin.math.abs(it)) }
        val fill = options.firstOrNull { option -> taken.all { distance(it, option) >= DISTINCT } }
            ?: options.maxBy { option -> taken.minOf { distance(it, option) } }
        taken += fill
        card.id to fill
    }
}

/** Pantalla pintada del color de una tarjeta: los campos y opciones que van encima toman su tono. */
internal val LocalTone = compositionLocalOf<CardTone?> { null }

/** Tinta, texto secundario, panel y botón del lugar donde se dibuja: los de la placa o, fuera de una, los del tema. */
internal val toneInk: Color @Composable @ReadOnlyComposable get() = LocalTone.current?.ink ?: SolanceDesign.text
internal val toneSoft: Color @Composable @ReadOnlyComposable get() = LocalTone.current?.soft ?: SolanceDesign.textDim
internal val tonePanel: Color @Composable @ReadOnlyComposable get() = LocalTone.current?.panel ?: SolanceDesign.surface
internal val toneAccent: Color @Composable @ReadOnlyComposable get() = LocalTone.current?.ink ?: accentInk
internal val toneAction: Color @Composable @ReadOnlyComposable get() = LocalTone.current?.ink ?: actionFill
internal val toneOnAction: Color @Composable @ReadOnlyComposable get() = LocalTone.current?.fill ?: onAction

/** Color del cuadro de un icono: el pedido o, sobre una placa de color, un tono de esa misma placa. */
@Composable
internal fun tileFill(color: Color): Color = LocalTone.current?.panel ?: color

/** Color de una pantalla o placa que no es de una tarjeta. En oscuro baja la luz y el color pasa al texto. */
@Composable
internal fun screenTone(color: Color): CardTone {
    val dark = SolanceDesign.isDark
    return remember(color, dark) { if (dark) CardTone.dimmed(color, SolDarkPalette.bg) else CardTone.of(color) }
}

/** El mismo color siempre encendido, para mosaicos y placas que hay que ver. */
@Composable
internal fun litTone(color: Color): CardTone = remember(color) { CardTone.of(color) }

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
    card?.let { LocalCardFills.current[it.id] } ?: cardColor(card?.customGradientId)

/** Colores de la pantalla de esta tarjeta, iguales en claro y en oscuro: es el momento de verla encendida. */
@Composable
internal fun cardTone(card: CreditCard?): CardTone {
    val fill = cardFill(card)
    return remember(fill) { CardTone.of(fill) }
}
