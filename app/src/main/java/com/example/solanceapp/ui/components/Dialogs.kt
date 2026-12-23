package com.example.solanceapp.ui.components

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import com.example.solanceapp.ui.theme.SolInk
import com.example.solanceapp.ui.theme.SolOrange
import com.example.solanceapp.ui.theme.springTap
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.example.solanceapp.ui.theme.SolanceDesign

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    dismissLabel: String? = "Cancelar",
) {
    Dialog(onDismiss) {
        CompositionLocalProvider(LocalTone provides null) {
            Column(
                Modifier.widthIn(max = 420.dp).fillMaxWidth().clip(RoundedCornerShape(40.dp))
                    .background(if (SolanceDesign.isDark) SolanceDesign.surface else SolanceDesign.bg).verticalScroll(rememberScrollState()).padding(26.dp),
            ) {
                Text(title, Modifier.semantics { heading() }, color = SolanceDesign.text, style = MaterialTheme.typography.headlineLarge)
                Text(message, Modifier.padding(top = 10.dp, bottom = 22.dp), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyLarge)
                if (destructive) BigButton(confirmLabel, onConfirm, Modifier.fillMaxWidth(), color = SolOrange, ink = SolInk)
                else BigButton(confirmLabel, onConfirm, Modifier.fillMaxWidth())
                if (dismissLabel != null) Box(Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 52.dp).springTap(onClick = onDismiss), contentAlignment = Alignment.Center) {
                    Text(dismissLabel, color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
fun MessageDialog(title: String, message: String, onDismiss: () -> Unit) =
    ConfirmDialog(title, message, "Entendido", onDismiss, onDismiss, dismissLabel = null)

/** Una ventana aparte no hereda el color de los iconos de Android: sin esto quedan claros sobre claro. */
@Composable
internal fun DialogSystemBars(
    /** Color de la ventana detrás de los iconos, si no es el fondo del tema. */
    background: Color = SolanceDesign.bg,
) {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window ?: return
    val light = background.luminance() > .3f
    SideEffect {
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }
    }
}
