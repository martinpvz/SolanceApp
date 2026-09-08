package com.example.solanceapp.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** CompositionLocal for the user-selected primary accent color. */
val LocalAccent = compositionLocalOf { SolLime }

/** Maps an accent key (as stored in DataStore) to the corresponding Color. */
fun accentColorFromName(name: String): Color = when (name) {
    "MAGENTA" -> SolMagenta
    "CYAN"    -> SolCyan
    "AMBER"   -> SolAmber
    "VIOLET"  -> SolViolet
    "EMERALD" -> SolEmerald
    else      -> SolLime
}

/**
 * Solance design tokens — single source of truth for the redesign.
 */
object SolanceDesign {
    // Surfaces
    val bg = SolBg
    val bgElev = SolBgElev1
    val surface = SolSurface
    val surfaceAlt = SolSurfaceAlt
    val line = SolLine
    val lineStrong = SolLineStrong

    // Text
    val text = SolText
    val textDim = SolTextDim
    val textFaint = SolTextFaint

    // Accents
    val lime = SolLime
    val limeBright = SolLimeBright
    val magenta = SolMagenta
    val magentaWarm = SolMagentaWarm
    val cyan = SolCyan
    val violet = SolViolet
    val emerald = SolEmerald
    val amber = SolAmber
    val danger = SolDanger
    val onAccent = SolOnAccent

    // Radii
    val rSm: Dp = 10.dp
    val rMd: Dp = 16.dp
    val rLg: Dp = 22.dp
    val rXl: Dp = 28.dp

    // Standard surface paddings
    val padCard: Dp = 18.dp
    val padScreen: Dp = 20.dp

    // Built-in card gradients (matches design's "color picker")
    val gradientLime    = listOf(SolLime,    SolLimeBright, SolBg)
    val gradientMagenta = listOf(SolMagenta, SolMagentaWarm, Color(0xFF1A0010))
    val gradientCyan    = listOf(SolCyan,    SolViolet,     Color(0xFF000A18))
    val gradientAmber   = listOf(SolAmber,   SolMagentaWarm, Color(0xFF1A0A00))
    val gradientEmerald = listOf(SolEmerald, Color(0xFF10B981), Color(0xFF000A08))
    val gradientOnyx    = listOf(Color(0xFF444444), Color(0xFF222222), SolBg)

    val allGradients = listOf(
        "Lima"      to gradientLime,
        "Magenta"   to gradientMagenta,
        "Cyan"      to gradientCyan,
        "Ámbar"     to gradientAmber,
        "Esmeralda" to gradientEmerald,
        "Onyx"      to gradientOnyx,
    )

    /** Subtle hero gradient for the home top card. */
    @Composable
    fun heroBrush(): Brush {
        val accent = LocalAccent.current
        return Brush.linearGradient(
            listOf(
                accent.copy(alpha = 0.12f),
                accent.copy(alpha = 0.06f),
                accent.copy(alpha = 0.04f),
            )
        )
    }
}

/**
 * Spring-tap modifier — scales to 0.96 while pressed with an overshoot spring,
 * AND handles the tap callback via Modifier.clickable (with no ripple).
 * Using clickable + interactionSource is more reliable than detectTapGestures
 * because the press state is not lost on recomposition.
 */
fun Modifier.springTap(
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    if (!enabled) return@composed this
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "springTap",
    )
    this
        .scale(scale)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
        )
}
