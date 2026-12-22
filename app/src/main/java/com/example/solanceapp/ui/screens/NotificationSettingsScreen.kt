package com.example.solanceapp.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.CardThumb
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.SolDivider
import com.example.solanceapp.ui.components.SolSheet
import com.example.solanceapp.ui.components.SolSurface
import com.example.solanceapp.ui.components.SolToggle
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.viewmodel.CardViewModel

@Composable
fun NotificationSettingsScreen(viewModel: CardViewModel, onNavigateBack: () -> Unit) {
    val cards by viewModel.allCards.collectAsState()
    val error by viewModel.error.collectAsState()
    var editing by remember { mutableStateOf<CreditCard?>(null) }
    var editingAll by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(SolanceDesign.bg).safeDrawingPadding()) {
        SolTopBar("Recordatorios", onNavigateBack)
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "permission") { PermissionNotice() }
            if (cards.isEmpty()) item(key = "empty") {
                MessageState("Sin tarjetas", "Agrega una tarjeta para recibir avisos de corte y de pago.", icon = Icons.Default.CreditCard)
            }
            items(cards, key = { it.id }) { card ->
                SolSurface(Modifier.fillMaxWidth(), onClick = { editing = card }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        CardThumb(card.customGradientId)
                        Column(Modifier.weight(1f)) {
                            Text(card.cardNickname, color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium)
                            Text(reminderSummary(card), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodySmall)
                        }
                        Icon(Icons.Default.ChevronRight, null, tint = SolanceDesign.textFaint)
                    }
                }
            }
            if (cards.size > 1) item(key = "all") {
                BigButton("Usar lo mismo en todas", { editingAll = true }, Modifier.fillMaxWidth(), outlined = true)
            }
        }
    }

    editing?.let { card ->
        ReminderSheet(card.cardNickname, card, "Guardar", { editing = null }) { viewModel.updateCard(it); editing = null }
    }
    // Se parte de lo que ya tiene la primera tarjeta, no de valores de fábrica.
    if (editingAll && cards.isNotEmpty()) ReminderSheet("Todas las tarjetas", cards.first(), "Aplicar a todas", { editingAll = false }) { base ->
        cards.forEach {
            viewModel.updateCard(it.copy(
                notificationsEnabled = base.notificationsEnabled,
                notifyBeforeCutoff = base.notifyBeforeCutoff, daysBeforeCutoff = base.daysBeforeCutoff,
                notifyBeforePayment = base.notifyBeforePayment, daysBeforePayment = base.daysBeforePayment,
            ))
        }
        editingAll = false
    }
    error?.let { MessageDialog("No se guardó el recordatorio", it, viewModel::clearError) }
}

private fun days(count: Int) = if (count == 1) "1 día" else "$count días"

private fun reminderSummary(card: CreditCard): String {
    if (!card.notificationsEnabled) return "Sin avisos"
    val parts = listOfNotNull(
        "corte ${days(card.daysBeforeCutoff)} antes".takeIf { card.notifyBeforeCutoff },
        "pago ${days(card.daysBeforePayment)} antes".takeIf { card.notifyBeforePayment },
    )
    return if (parts.isEmpty()) "Sin avisos" else parts.joinToString(" · ").replaceFirstChar(Char::titlecase)
}

@Composable
private fun PermissionNotice() {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    val openSettings = {
        context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted
        // Si Android ya no vuelve a preguntar, el único camino es la pantalla de permisos.
        if (!granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            (context as? Activity)?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == false
        ) openSettings()
    }
    LifecycleResumeEffect(Unit) {
        allowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose { }
    }
    if (allowed) return
    SolSurface(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Los avisos están apagados", color = SolanceDesign.warning, style = MaterialTheme.typography.titleLarge)
            Text("Sin este permiso no podemos recordarte tus fechas de corte y de pago.", color = SolanceDesign.textDim,
                style = MaterialTheme.typography.bodyMedium)
            BigButton("Permitir avisos", {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) request.launch(Manifest.permission.POST_NOTIFICATIONS)
                else openSettings()
            }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ReminderSheet(title: String, initial: CreditCard, action: String, onDismiss: () -> Unit, onSave: (CreditCard) -> Unit) {
    var draft by remember { mutableStateOf(initial) }
    SolSheet(title, onDismiss) {
        ToggleRow("Recibir avisos", draft.notificationsEnabled) { draft = draft.copy(notificationsEnabled = it) }
        AnimatedVisibility(draft.notificationsEnabled) {
            Column {
                SolDivider()
                ToggleRow("Antes del corte", draft.notifyBeforeCutoff) { draft = draft.copy(notifyBeforeCutoff = it) }
                AnimatedVisibility(draft.notifyBeforeCutoff) {
                    DaysStepper(draft.daysBeforeCutoff) { draft = draft.copy(daysBeforeCutoff = it) }
                }
                SolDivider()
                ToggleRow("Antes del pago", draft.notifyBeforePayment) { draft = draft.copy(notifyBeforePayment = it) }
                AnimatedVisibility(draft.notifyBeforePayment) {
                    DaysStepper(draft.daysBeforePayment) { draft = draft.copy(daysBeforePayment = it) }
                }
            }
        }
        BigButton(action, { onSave(draft) }, Modifier.fillMaxWidth().padding(top = 16.dp))
    }
}

@Composable
private fun ToggleRow(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).heightIn(min = 60.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), color = SolanceDesign.text, style = MaterialTheme.typography.bodyLarge)
        SolToggle(on)
    }
}

@Composable
private fun DaysStepper(value: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Con cuánta anticipación", Modifier.weight(1f), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
        IconBtn(Icons.Default.Remove, "Un día menos", { if (value > 1) onChange(value - 1) },
            tint = if (value > 1) SolanceDesign.text else SolanceDesign.textFaint)
        Text(days(value), Modifier.widthIn(min = 72.dp), color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center)
        IconBtn(Icons.Default.Add, "Un día más", { if (value < 15) onChange(value + 1) },
            tint = if (value < 15) SolanceDesign.text else SolanceDesign.textFaint)
    }
}
