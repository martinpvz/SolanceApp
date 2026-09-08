package com.example.solanceapp.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// Solance redesign — dark-first, lime accent, OLED background.
private val SolanceDarkScheme = darkColorScheme(
    primary = SolLime,
    onPrimary = SolOnAccent,
    primaryContainer = SolSurfaceAlt,
    onPrimaryContainer = SolLime,
    secondary = SolCyan,
    onSecondary = SolOnAccent,
    secondaryContainer = SolSurfaceAlt,
    onSecondaryContainer = SolCyan,
    tertiary = SolMagenta,
    onTertiary = SolOnAccent,
    tertiaryContainer = SolSurfaceAlt,
    onTertiaryContainer = SolMagenta,
    background = SolBg,
    onBackground = SolText,
    surface = SolSurface,
    onSurface = SolText,
    surfaceVariant = SolSurfaceAlt,
    onSurfaceVariant = SolTextDim,
    surfaceTint = SolLime,
    error = SolDanger,
    onError = SolOnAccent,
    errorContainer = Color(0xFF2A0E14),
    onErrorContainer = SolDanger,
    outline = SolLineStrong,
    outlineVariant = SolLine,
    scrim = Color(0xCC000000),
)

// Light scheme — kept minimal for the rare user that toggles light mode.
private val SolanceLightScheme = lightColorScheme(
    primary = Color(0xFF1F2937),
    onPrimary = Color.White,
    secondary = SolCyan,
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xFF0A0A0B),
    surface = Color.White,
    onSurface = Color(0xFF0A0A0B),
    surfaceVariant = Color(0xFFF1F3F4),
    onSurfaceVariant = Color(0xFF5F6368),
    error = SolDanger,
    outline = Color(0xFFDADCE0),
)

@Composable
fun SolanceAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    @Suppress("UNUSED_PARAMETER") dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    // Solance is a dark-first design. We honor the user's light-mode preference
    // but the design lives in dark.
    val accent = LocalAccent.current
    val colorScheme = if (darkTheme) {
        SolanceDarkScheme.copy(
            primary = accent,
            onPrimaryContainer = accent,
            surfaceTint = accent,
        )
    } else {
        SolanceLightScheme.copy(
            primary = accent,
            onPrimaryContainer = accent,
            surfaceTint = accent,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
