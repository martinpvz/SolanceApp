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

@Composable
fun SolanceAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    // La app ya eligió la paleta antes de dibujar (ver MainActivity): aquí solo cambia algo en pruebas y vistas previas.
    SolanceDesign.use(darkTheme)
    val palette = SolanceDesign.palette

    val accent = LocalAccent.current
    // En claro, el acento puro no se lee sobre blanco: Material usa su versión legible.
    val primary = if (darkTheme) accent else accentInk
    val onPrimary = if (darkTheme) SolOnAccent else Color.White
    val base = if (darkTheme) darkColorScheme() else lightColorScheme()
    val colorScheme = base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = palette.surfaceAlt,
        onPrimaryContainer = palette.text,
        secondary = primary,
        onSecondary = onPrimary,
        secondaryContainer = accent,
        onSecondaryContainer = SolOnAccent,
        tertiary = primary,
        onTertiary = onPrimary,
        background = palette.bg,
        onBackground = palette.text,
        surface = palette.surface,
        onSurface = palette.text,
        surfaceVariant = palette.surfaceAlt,
        onSurfaceVariant = palette.textDim,
        surfaceTint = palette.surface,
        surfaceContainerLowest = palette.bg,
        surfaceContainerLow = palette.surface,
        surfaceContainer = palette.surface,
        surfaceContainerHigh = palette.surface,
        surfaceContainerHighest = palette.surfaceAlt,
        error = palette.danger,
        onError = if (darkTheme) SolOnAccent else Color.White,
        errorContainer = palette.danger.copy(alpha = 0.14f),
        onErrorContainer = palette.danger,
        outline = palette.lineStrong,
        outlineVariant = palette.line,
        scrim = Color.Black,
    )

    val view = LocalView.current
    val window = (view.context as? Activity)?.window
    if (window != null) {
        SideEffect {
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
