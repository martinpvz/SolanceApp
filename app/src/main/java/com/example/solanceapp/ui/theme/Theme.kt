package com.example.solanceapp.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private class StatusRequest(val dark: Boolean)

/** Pantallas con fondo propio que piden el color de los iconos de arriba. Manda la última que entró. */
private val statusRequests = mutableStateListOf<StatusRequest>()

/** Iconos de la barra de estado para esta pantalla: oscuros si [dark], claros si no. */
@Composable
fun StatusBarIcons(dark: Boolean) {
    DisposableEffect(dark) {
        val request = StatusRequest(dark)
        statusRequests += request
        onDispose { statusRequests -= request }
    }
}

/** Iconos de arriba según el [background] que tienen detrás. */
@Composable
fun StatusBarOver(background: Color) = StatusBarIcons(dark = background.luminance() > .3f)

@Composable
fun SolanceAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    // La app ya eligió la paleta antes de dibujar (ver MainActivity): aquí solo cambia algo en pruebas y vistas previas.
    SolanceDesign.use(darkTheme)
    val palette = SolanceDesign.palette

    val accent = LocalAccent.current
    val primary = accentInk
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

    SystemBars(darkTheme)
    MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}

/** Aparte del tema: cambiar el color de los iconos no debe volver a componer la app entera. */
@Composable
private fun SystemBars(darkTheme: Boolean) {
    val view = LocalView.current
    val window = (view.context as? Activity)?.window
    val darkIcons = statusRequests.lastOrNull()?.dark ?: !darkTheme
    if (window != null) {
        SideEffect {
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = darkIcons
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
}
