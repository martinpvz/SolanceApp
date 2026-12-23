package com.example.solanceapp.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.concurrent.ConcurrentHashMap

/** Color de acento elegido en Ajustes. */
val LocalAccent = compositionLocalOf { SolBrands.first().pop }

/** Cuando es verdadero, los montos se muestran como puntos. */
val LocalHideAmounts = staticCompositionLocalOf { false }

fun accentColorFromName(name: String): Color = (SolBrands.find { it.name == name } ?: SolBrands.first()).pop

/** Tokens visuales de Solance. Responden al modo claro u oscuro del tema activo. */
object SolanceDesign {
    var palette by mutableStateOf(SolDarkPalette)
        internal set

    fun use(dark: Boolean) {
        val wanted = if (dark) SolDarkPalette else SolLightPalette
        if (palette !== wanted) palette = wanted
    }

    val isDark get() = palette.isDark
    val bg get() = palette.bg
    val bgElev get() = palette.bgElev
    val surface get() = palette.surface
    val surfaceAlt get() = palette.surfaceAlt
    val line get() = palette.line
    val lineStrong get() = palette.lineStrong
    val text get() = palette.text
    val textDim get() = palette.textDim
    val textFaint get() = palette.textFaint
    val positive get() = palette.positive
    val warning get() = palette.warning
    val danger get() = palette.danger
    val chartNeutral get() = palette.chartNeutral
    val onAccent get() = SolOnAccent

    val padCard: Dp = 20.dp
    val padScreen: Dp = 20.dp
    val radius: Dp = 24.dp

    /** Espacio que ocupa la barra inferior flotante, para que nada quede debajo. */
    val tabBarSpace: Dp = 108.dp

    /** Tinta para lo que va encima de [color]: blanca si se lee bien, y si no la oscura. */
    fun onColor(color: Color, minContrast: Float = 3f): Color {
        val white = contrast(Color.White, color)
        return if (white >= minContrast || white >= contrast(SolOnAccent, color)) Color.White else SolOnAccent
    }

    private data class InkKey(val color: Color, val surface: Color, val minContrast: Float)
    private val inks = ConcurrentHashMap<InkKey, Color>()

    /** Versión legible de un color sobre la superficie actual (texto, iconos y trazos). */
    fun ink(color: Color, minContrast: Float = 4.5f): Color =
        // Se pide en cada dibujo y son pocos colores: se calcula una sola vez.
        inks.getOrPut(InkKey(color, surface, minContrast)) { readable(color, minContrast) }

    private fun readable(color: Color, minContrast: Float): Color {
        val target = if (isDark) Color.White else Color.Black
        var result = color
        var step = 0f
        while (contrast(result, surface) < minContrast && step < 1f) {
            step += 0.05f
            result = lerp(color, target, step)
        }
        return result
    }

    fun contrast(a: Color, b: Color): Float {
        val la = a.luminance() + 0.05f
        val lb = b.luminance() + 0.05f
        return if (la > lb) la / lb else lb / la
    }
}

/** La pareja de colores a la que pertenece el acento activo. */
val solBrand: SolBrand
    @Composable @ReadOnlyComposable get() = LocalAccent.current.let { pop -> SolBrands.find { it.pop == pop } ?: SolBrands.first() }

/** Acento apto para texto, iconos y trazos: el color profundo en claro y el que brilla en oscuro. */
val accentInk: Color
    @Composable @ReadOnlyComposable get() = SolanceDesign.ink(if (SolanceDesign.isDark) solBrand.pop else solBrand.field)

/** Relleno de lo que se toca o está elegido, y lo que va encima. En claro es tinta; en oscuro, el color que brilla. */
val actionFill: Color
    @Composable @ReadOnlyComposable get() = if (SolanceDesign.isDark) solBrand.pop else SolInk
val onAction: Color
    @Composable @ReadOnlyComposable get() = if (SolanceDesign.isDark) SolInk else solBrand.pop

/** Fondo de las pantallas grandes (Inicio, Análisis, bienvenida) y su riel. */
val fieldColor: Color
    @Composable @ReadOnlyComposable get() = if (SolanceDesign.isDark) SolanceDesign.bg else solBrand.field
val fieldTrack: Color
    @Composable @ReadOnlyComposable get() = if (SolanceDesign.isDark) SolanceDesign.surfaceAlt else solBrand.deep
