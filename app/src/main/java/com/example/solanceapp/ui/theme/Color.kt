package com.example.solanceapp.ui.theme

import androidx.compose.ui.graphics.Color

/** Tinta de la app: casi negra, con un toque del azul de la marca. */
val SolInk = Color(0xFF0D0B1F)
val SolOnAccent = SolInk

/** El sol de Solance: el botón de agregar y los momentos que merecen cara. */
val SolSun = Color(0xFFFFCB05)
val SolLilac = Color(0xFFC9C4FF)
val SolPink = Color(0xFFFF9BD8)
val SolLime = Color(0xFFD8FF3E)
val SolOrange = Color(0xFFFF6A3D)
val SolMint = Color(0xFF7FEBC4)
val SolSky = Color(0xFF7CC8FF)

/**
 * Pareja de colores elegida en Ajustes. [field] cubre las pantallas grandes en modo claro (en oscuro
 * el fondo es casi negro), [deep] es su sombra para barras y rieles, y [pop] es lo que brilla encima.
 */
class SolBrand(val name: String, val label: String, val pop: Color, val field: Color, val deep: Color)

val SolBrands = listOf(
    SolBrand("LIME", "Azul y lima", Color(0xFFD8FF3E), Color(0xFF2B35FF), Color(0xFF1219A8)),
    SolBrand("MAGENTA", "Frambuesa y rosa", Color(0xFFFFB3E2), Color(0xFFA3005C), Color(0xFF6E003C)),
    SolBrand("CYAN", "Mar y celeste", Color(0xFF5CF0FF), Color(0xFF005F78), Color(0xFF003E50)),
    SolBrand("AMBER", "Teja y mango", Color(0xFFFFD84D), Color(0xFFAA3500), Color(0xFF702100)),
    SolBrand("VIOLET", "Uva y lila", Color(0xFFDCCBFF), Color(0xFF6320EE), Color(0xFF3F0FA6)),
    SolBrand("EMERALD", "Bosque y menta", Color(0xFF8DFFB5), Color(0xFF006B4B), Color(0xFF004530)),
)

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
    bg = Color(0xFF0B0A14),
    bgElev = Color(0xFF110F1E),
    surface = Color(0xFF191729),
    surfaceAlt = Color(0xFF292640),
    line = Color(0x14FFFFFF),
    lineStrong = Color(0x29FFFFFF),
    text = Color(0xFFF6F4FF),
    textDim = Color(0xFFB3AECB),
    textFaint = Color(0xFF928DAD),
    positive = Color(0xFF4FE38A),
    warning = Color(0xFFFFB224),
    danger = Color(0xFFFF6B81),
    chartNeutral = Color(0xFF807AA6),
)

val SolLightPalette = SolPalette(
    isDark = false,
    bg = Color(0xFFFFFFFF),
    bgElev = Color(0xFFF8F7FD),
    surface = Color(0xFFF1EFFA),
    surfaceAlt = Color(0xFFE6E2F5),
    line = Color(0x14000000),
    lineStrong = Color(0x29000000),
    text = Color(0xFF0D0B1F),
    textDim = Color(0xFF565170),
    textFaint = Color(0xFF676284),
    positive = Color(0xFF0B7A3E),
    warning = Color(0xFF935900),
    danger = Color(0xFFC01C3A),
    chartNeutral = Color(0xFF7A73A3),
)
