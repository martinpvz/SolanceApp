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

private class StatusRequest(val dark: Boolean, val darkBottom: Boolean?)

/** Pantallas con fondo propio que piden el color de los iconos de Android. Manda la última que entró. */
private val statusRequests = mutableStateListOf<StatusRequest>()

/**
 * Iconos de Android según lo que tienen detrás: [background] arriba y [bottom] abajo. Sin [bottom], los de
 * abajo siguen al tema, porque ahí hay una hoja o la barra de la app.
 */
@Composable
fun StatusBarOver(background: Color, bottom: Color? = null) {
    val dark = background.luminance() > .3f
    val darkBottom = bottom?.let { it.luminance() > .3f }
    DisposableEffect(dark, darkBottom) {
        val request = StatusRequest(dark, darkBottom)
        statusRequests += request
        onDispose { statusRequests -= request }
    }
}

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
    val request = statusRequests.lastOrNull()
    val darkIcons = request?.dark ?: !darkTheme
    val darkBottom = request?.darkBottom ?: !darkTheme
    if (window != null) {
        SideEffect {
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = darkIcons
                isAppearanceLightNavigationBars = darkBottom
            }
        }
    }
}
