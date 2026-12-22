package com.example.solanceapp.ui.theme

import androidx.compose.ui.graphics.Color

// Acentos elegibles por la persona usuaria. Son rellenos: el texto encima va en SolOnAccent.
val SolLime = Color(0xFFD4FF3A)
val SolMagenta = Color(0xFFFF4B9F)
val SolCyan = Color(0xFF2FDCF5)
val SolViolet = Color(0xFF9B83FF)
val SolEmerald = Color(0xFF4FE38A)
val SolAmber = Color(0xFFFFB224)

val SolOnAccent = Color(0xFF0A0B0D)

/** Colores que cambian entre modo oscuro y modo claro. */
class SolPalette(
    val isDark: Boolean,
    val bg: Color,
    val bgElev: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val line: Color,
    val lineStrong: Color,
    val text: Color,
    val textDim: Color,
    val textFaint: Color,
    val positive: Color,
    val warning: Color,
    val danger: Color,
    /** Segunda serie de las gráficas: neutra para convivir con cualquier acento. */
    val chartNeutral: Color,
)

val SolDarkPalette = SolPalette(
    isDark = true,
    bg = Color(0xFF090A0C),
    bgElev = Color(0xFF0F1114),
    surface = Color(0xFF14161A),
    surfaceAlt = Color(0xFF1F2228),
    line = Color(0x14FFFFFF),
    lineStrong = Color(0x29FFFFFF),
    text = Color(0xFFF4F5F7),
    textDim = Color(0xFFA6ADB8),
    textFaint = Color(0xFF858C98),
    positive = Color(0xFF4FE38A),
    warning = Color(0xFFFFB224),
    danger = Color(0xFFFF6B81),
    chartNeutral = Color(0xFF76808F),
)

val SolLightPalette = SolPalette(
    isDark = false,
    bg = Color(0xFFF3F4F6),
    bgElev = Color(0xFFFAFAFB),
    surface = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFE9EBEF),
    line = Color(0x14000000),
    lineStrong = Color(0x29000000),
    text = Color(0xFF0E1013),
    textDim = Color(0xFF515965),
    textFaint = Color(0xFF656D79),
    positive = Color(0xFF0B7A3E),
    warning = Color(0xFF935900),
    danger = Color(0xFFC4233F),
    chartNeutral = Color(0xFF8C95A3),
)
