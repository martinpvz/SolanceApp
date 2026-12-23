@file:OptIn(ExperimentalTextApi::class)

package com.example.solanceapp.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.example.solanceapp.R

/**
 * Geist (SIL OFL 1.1, licencia en assets/licenses). Va incluida para que los números se vean
 * igual en cualquier teléfono; antes dependían de la fuente de cada fabricante.
 */
val SolSans: FontFamily = FontFamily(
    listOf(400, 500, 600, 700, 800).map { weight ->
        Font(
            R.font.geist,
            weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
        )
    }
)

/**
 * Big Shoulders Display (SIL OFL 1.1, licencia en assets/licenses): la letra de los montos y los títulos.
 * Es angosta y muy gruesa, así una cifra larga puede ocupar toda la pantalla.
 */
val SolDisplay: FontFamily = FontFamily(
    Font(R.font.big_shoulders, weight = FontWeight.Black, variationSettings = FontVariation.Settings(FontVariation.weight(900))),
)

/** Alto de las mayúsculas y cifras de [SolDisplay], en proporción a su tamaño. */
const val DISPLAY_CAP = .8f

private fun display(size: Int, line: Int) = TextStyle(
    fontFamily = SolDisplay, fontWeight = FontWeight.Black, fontSize = size.sp, lineHeight = line.sp,
)

/** Monto dentro de una fila. */
val AmountStyle = display(24, 26)

/** Números de ancho fijo: las cifras no brincan al animarse y se alinean en columnas. */
private const val TABULAR = "tnum"

private fun style(weight: FontWeight, size: Int, line: Int, spacing: TextUnit = 0.sp) = TextStyle(
    fontFamily = SolSans,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = spacing,
    fontFeatureSettings = TABULAR,
)

val Typography = Typography(
    displayLarge = display(112, 98),
    displayMedium = display(76, 75),
    displaySmall = display(56, 55),
    headlineLarge = display(42, 42),
    headlineMedium = display(34, 35),
    headlineSmall = display(28, 30),
    titleLarge = style(FontWeight.Bold, 18, 24, (-0.3).sp),
    titleMedium = style(FontWeight.Bold, 16, 22, (-0.2).sp),
    titleSmall = style(FontWeight.SemiBold, 14, 20),
    bodyLarge = style(FontWeight.Normal, 16, 24),
    bodyMedium = style(FontWeight.Medium, 14, 20),
    bodySmall = style(FontWeight.Medium, 13, 18),
    labelLarge = style(FontWeight.Bold, 14, 20),
    labelMedium = style(FontWeight.SemiBold, 13, 18),
    labelSmall = style(FontWeight.SemiBold, 12, 16),
)
