package com.example.solanceapp.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.accentInk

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
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = SolanceDesign.surface,
        titleContentColor = SolanceDesign.text,
        textContentColor = SolanceDesign.textDim,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onConfirm) {
                Text(confirmLabel, color = if (destructive) SolanceDesign.danger else accentInk)
            }
        },
        dismissButton = dismissLabel?.let { { TextButton(onDismiss) { Text(it, color = SolanceDesign.textDim) } } },
    )
}

@Composable
fun MessageDialog(title: String, message: String, onDismiss: () -> Unit) =
    ConfirmDialog(title, message, "Entendido", onDismiss, onDismiss, dismissLabel = null)
