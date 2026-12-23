package com.example.solanceapp.ui.screens

import androidx.compose.foundation.layout.size
import com.example.solanceapp.ui.components.BigAmount
import com.example.solanceapp.ui.components.BigTitle
import com.example.solanceapp.ui.components.ColorScreen
import com.example.solanceapp.ui.components.FormSwitch
import com.example.solanceapp.ui.components.Tile
import com.example.solanceapp.ui.components.cardFill
import com.example.solanceapp.ui.components.screenTone
import com.example.solanceapp.ui.components.toneInk
import com.example.solanceapp.ui.theme.SolOrange
import com.example.solanceapp.ui.theme.SolSun
import com.example.solanceapp.ui.theme.navigationBarInset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.ui.components.SolIcons
import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.IconBtn
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.MessageState
import com.example.solanceapp.ui.components.SolSheet
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.utils.tryStart
import com.example.solanceapp.viewmodel.CardViewModel

@Composable
fun NotificationSettingsScreen(viewModel: CardViewModel, onNavigateBack: () -> Unit) {
    val loaded by viewModel.allCards.collectAsStateWithLifecycle()
    val cards = loaded.orEmpty()
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    LifecycleResumeEffect(Unit) {
        allowed = NotificationManagerCompat.from(context).areNotificationsEnabled()
        onPauseOrDispose { }
    }
    val error by viewModel.error.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<CreditCard?>(null) }
    var editingAll by remember { mutableStateOf(false) }

    ColorScreen("Recordatorios", onNavigateBack, screenTone(SolSun)) {
        LazyColumn(contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 32.dp + navigationBarInset()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!allowed) item(key = "permission") { PermissionNotice { allowed = it } }
            if (loaded?.isEmpty() == true) item(key = "empty") { MessageState("Sin tarjetas", "Agrega una tarjeta para recibir avisos de corte y de pago.") }
            if (cards.isNotEmpty()) item(key = "title") { BigTitle("Te avisamos", "a tiempo", modifier = Modifier.padding(horizontal = 10.dp).padding(bottom = 20.dp)) }
            items(cards, key = { it.id }) { card -> ReminderTile(card) { editing = card } }
            if (cards.size > 1) item(key = "all") { BigButton("Usar lo mismo en todas", { editingAll = true }, Modifier.fillMaxWidth().padding(top = 8.dp), outlined = true) }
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

/** Cuántos días antes avisa cada tarjeta, en grande. */
@Composable
private fun ReminderTile(card: CreditCard, onClick: () -> Unit) {
    val cutoff = card.daysBeforeCutoff.takeIf { card.notificationsEnabled && card.notifyBeforeCutoff }
    val payment = card.daysBeforePayment.takeIf { card.notificationsEnabled && card.notifyBeforePayment }
    Tile(cardFill(card), Modifier.fillMaxWidth(), onClick = onClick, onClickLabel = "Cambiar recordatorios") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(card.cardNickname, Modifier.weight(1f), color = toneInk, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(if (cutoff == null && payment == null) SolIcons.EyeOff else SolIcons.BellRinging, null, Modifier.size(28.dp), tint = toneInk)
        }
        if (cutoff == null && payment == null) Text("Sin avisos", Modifier.padding(top = 4.dp), color = toneInk, style = MaterialTheme.typography.titleMedium)
        else Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(cutoff to "del corte", payment to "del pago").forEach { (count, what) ->
                if (count != null) Column(Modifier.weight(1f)) {
                    BigAmount("$count", size = 88.sp, color = toneInk, spoken = "$count")
                    Text((if (count == 1) "día antes " else "días antes ") + what, Modifier.padding(top = 3.dp), color = toneInk, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }
}

@Composable
private fun PermissionNotice(onResult: (Boolean) -> Unit) {
    val context = LocalContext.current
    val openSettings = {
        context.tryStart(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName), Intent(Settings.ACTION_SETTINGS))
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onResult(granted)
        // Si Android ya no vuelve a preguntar, el único camino es la pantalla de permisos.
        if (!granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            (context as? Activity)?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == false
        ) openSettings()
    }
    Tile(SolOrange, Modifier.fillMaxWidth().padding(bottom = 10.dp), lit = true) {
        Text("Los avisos están apagados", color = toneInk, style = MaterialTheme.typography.headlineLarge)
        Text("Sin este permiso no podemos recordarte tus fechas de corte y de pago.", Modifier.padding(top = 4.dp, bottom = 14.dp), color = toneInk, style = MaterialTheme.typography.titleSmall)
        BigButton("Permitir avisos", {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) request.launch(Manifest.permission.POST_NOTIFICATIONS)
            else openSettings()
        }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun ReminderSheet(title: String, initial: CreditCard, action: String, onDismiss: () -> Unit, onSave: (CreditCard) -> Unit) {
    var draft by remember { mutableStateOf(initial) }
    SolSheet(title, onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FormSwitch("Recibir avisos", draft.notificationsEnabled, { draft = draft.copy(notificationsEnabled = it) }, SolIcons.BellRinging)
            AnimatedVisibility(draft.notificationsEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormSwitch("Antes del corte", draft.notifyBeforeCutoff, { draft = draft.copy(notifyBeforeCutoff = it) }, SolIcons.Calendar)
                    AnimatedVisibility(draft.notifyBeforeCutoff) { DaysStepper(draft.daysBeforeCutoff) { draft = draft.copy(daysBeforeCutoff = it) } }
                    FormSwitch("Antes del pago", draft.notifyBeforePayment, { draft = draft.copy(notifyBeforePayment = it) }, SolIcons.Payment)
                    AnimatedVisibility(draft.notifyBeforePayment) { DaysStepper(draft.daysBeforePayment) { draft = draft.copy(daysBeforePayment = it) } }
                }
            }
            BigButton(action, { onSave(draft) }, Modifier.fillMaxWidth().padding(top = 8.dp))
        }
    }
}

@Composable
private fun DaysStepper(value: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        IconBtn(SolIcons.Remove, "Un día menos", { onChange(value - 1) }, enabled = value > 1)
        Text(days(value), color = SolanceDesign.text, style = MaterialTheme.typography.displaySmall)
        IconBtn(SolIcons.Add, "Un día más", { onChange(value + 1) }, enabled = value < 15)
    }
}
