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
    displayLarge = style(FontWeight.SemiBold, 56, 60, (-2.2).sp),
    displayMedium = style(FontWeight.SemiBold, 44, 48, (-1.6).sp),
    displaySmall = style(FontWeight.SemiBold, 34, 40, (-1.1).sp),
    headlineLarge = style(FontWeight.SemiBold, 28, 34, (-0.8).sp),
    headlineMedium = style(FontWeight.SemiBold, 24, 30, (-0.6).sp),
    headlineSmall = style(FontWeight.SemiBold, 20, 26, (-0.4).sp),
    titleLarge = style(FontWeight.SemiBold, 18, 24, (-0.3).sp),
    titleMedium = style(FontWeight.SemiBold, 16, 22, (-0.2).sp),
    titleSmall = style(FontWeight.Medium, 14, 20),
    bodyLarge = style(FontWeight.Normal, 16, 24),
    bodyMedium = style(FontWeight.Normal, 14, 20),
    bodySmall = style(FontWeight.Normal, 13, 18),
    labelLarge = style(FontWeight.SemiBold, 14, 20),
    labelMedium = style(FontWeight.Medium, 13, 18),
    labelSmall = style(FontWeight.Medium, 12, 16),
)
