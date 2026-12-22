package com.example.solanceapp.ui.components

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.solanceapp.data.model.CardColorPalette
import com.example.solanceapp.ui.theme.SolOnAccent
import com.example.solanceapp.ui.theme.SolanceDesign

/**
 * Única fuente del color de una tarjeta. Antes cada pantalla lo calculaba a su manera y la
 * misma tarjeta podía verse azul en el carrusel y magenta en la barra de saldo.
 */
internal fun resolveCardGradient(gradientId: String?): List<Color> {
    val gradient = CardColorPalette.getGradientById(gradientId) ?: return defaultGradient
    return listOf(Color(gradient.primaryColor), Color(gradient.secondaryColor))
}

/** Tarjetas sin color elegido: el verde lima de la marca, como se han visto siempre. */
private val defaultGradient = listOf(Color(0xFFD4FF3A), Color(0xFF8FDB2C))

internal fun cardBrush(gradientId: String?): Brush = Brush.linearGradient(resolveCardGradient(gradientId))

/** Color de la tarjeta para puntos, barras y texto sobre la superficie actual. */
internal fun cardAccent(gradientId: String?): Color {
    val colors = resolveCardGradient(gradientId)
    return SolanceDesign.ink(colors.first(), minContrast = 3f)
}

/** Texto encima de la tarjeta: blanco o negro, el que mejor se lea en todo el degradado. */
internal fun cardContentColor(gradientId: String?): Color {
    val colors = resolveCardGradient(gradientId)
    val samples = colors + lerp(colors.first(), colors.last(), 0.5f)
    fun worst(ink: Color) = samples.minOf { SolanceDesign.contrast(ink, it) }
    return if (worst(Color.White) >= 3.2f || worst(Color.White) > worst(SolOnAccent)) Color.White else SolOnAccent
}
