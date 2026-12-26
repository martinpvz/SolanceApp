package com.example.solanceapp.ui.components

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.runtime.mutableIntStateOf
import com.example.solanceapp.ui.theme.actionFill
import com.example.solanceapp.ui.theme.onAction
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Reminder
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.springTap
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.MoneyMath
import com.example.solanceapp.utils.ReminderDebt
import com.example.solanceapp.utils.Reminders
import com.example.solanceapp.utils.localNow
import com.example.solanceapp.utils.tryStart
import java.time.LocalDate
import java.time.LocalTime

/** Si Android deja mostrar avisos y cómo pedirlo. */
class NoticePermission(val allowed: Boolean, val ask: () -> Unit)

@Composable
fun rememberNoticePermission(): NoticePermission {
    val context = LocalContext.current
    fun check() = NotificationManagerCompat.from(context).areNotificationsEnabled()
    var allowed by remember { mutableStateOf(check()) }
    // Se pudo cambiar en los ajustes del teléfono.
    LifecycleResumeEffect(Unit) { allowed = check(); onPauseOrDispose { } }
    val openSettings = {
        context.tryStart(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName), Intent(Settings.ACTION_SETTINGS))
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = check()
        // Si Android ya no vuelve a preguntar, el único camino es la pantalla de permisos.
        if (!granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            (context as? Activity)?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == false
        ) openSettings()
    }
    return NoticePermission(allowed) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) request.launch(Manifest.permission.POST_NOTIFICATIONS) else openSettings()
    }
}

/** «Papá» o «Ana y Luis», con el verbo que le toca a cada caso. */
private fun List<ReminderDebt>.names() = Reminders.names(map { it.name })

/** Cuándo recordar una compra. Si alguien debe su parte, es para recordárselo a esa persona. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReminderSheet(
    card: CreditCard, current: Reminder?, debts: List<ReminderDebt>, remaining: Double, installments: Boolean,
    onSave: (Reminder?) -> Unit, onDismiss: () -> Unit, allowed: Boolean = true, now: Long = System.currentTimeMillis(),
) {
    val days = remember(card, now) { Reminders.days(card, now) }
    var date by rememberSaveable { mutableStateOf(current?.next?.toLocalDate() ?: days.first().date) }
    var time by rememberSaveable { mutableStateOf(current?.at?.toLocalTime() ?: Reminder.DEFAULT_TIME) }
    var weekly by rememberSaveable { mutableStateOf(current?.weekly == true) }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    val until = Reminders.until(weekly, debts, remaining)

    SolSheet("Recordármelo", onDismiss) {
        Text(reason(debts, installments), Modifier.padding(bottom = 18.dp), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            days.forEach { day -> SolChip(day.label, date == day.date, { date = day.date }) }
            SolChip("Otra fecha", days.none { it.date == date }, { pickingDate = true })
        }
        Column(Modifier.padding(top = 10.dp)) {
            Setting("Hora", Reminders.dayName(date), Modifier.springTap(onClickLabel = "Cambiar hora") { pickingTime = true }) {
                Text("%02d:%02d".format(FormatUtils.mexicanLocale, time.hour, time.minute), color = SolanceDesign.text, style = MaterialTheme.typography.headlineLarge)
            }
            Setting("Repetir cada semana", when (Reminders.until(true, debts, remaining)) {
                Reminder.Until.PEOPLE -> when {
                    installments -> if (debts.size > 1) "Mientras deban el mes" else "Mientras ${debts.names()} deba el mes"
                    debts.size > 1 -> "Hasta que todos paguen"
                    else -> "Hasta que ${debts.names()} pague"
                }
                Reminder.Until.PAID -> "Hasta que la pagues"
                Reminder.Until.REMOVED -> "Hasta que lo quites"
            }, Modifier.toggleable(weekly, role = Role.Switch) { weekly = it }) { SolToggle(weekly) }
        }
        val at = date.atTime(time)
        // Se revisa otra vez al guardar: con la hoja abierta la hora pudo pasar.
        var checks by remember { mutableIntStateOf(0) }
        val passed = remember(at, checks) { !at.isAfter(localNow()) }
        if (passed) Text("Esa hora ya pasó. Elige una más tarde.", Modifier.padding(top = 4.dp), color = SolanceDesign.warning, style = MaterialTheme.typography.titleSmall)
        if (!allowed) Text("Los avisos de Solance están apagados. Al tocar «Listo» podrás permitirlos.", Modifier.padding(top = 4.dp), color = SolanceDesign.warning, style = MaterialTheme.typography.titleSmall)
        BigButton("Listo", { if (at.isAfter(localNow())) onSave(Reminder(at, weekly, until)) else checks++ }, Modifier.fillMaxWidth().padding(top = 14.dp), enabled = !passed)
        if (current != null) TextLink("Quitar recordatorio", { onSave(null) }, Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp, end = 12.dp), color = SolanceDesign.text)
    }
    if (pickingDate) PickDateDialog(date, { date = it }, { pickingDate = false }, from = LocalDate.now())
    if (pickingTime) PickTimeDialog(time, { time = it }) { pickingTime = false }
}

@Composable
private fun reason(debts: List<ReminderDebt>, installments: Boolean): String {
    if (debts.isEmpty()) return "Te aviso para que no se te olvide."
    val several = debts.size > 1
    val amount = money(MoneyMath.sumMajor(debts.map { it.amount }))
    return "Te aviso para que se lo recuerdes a ${debts.names()}. " + when {
        installments && debts.all { it.upToDate } -> if (several) "Van al corriente." else "Va al corriente; lo próximo son $amount."
        installments -> if (several) "Este mes les tocan $amount." else "Este mes le tocan $amount."
        several -> "Les faltan $amount."
        else -> "Le faltan $amount."
    }
}

@Composable
private fun Setting(label: String, detail: String, modifier: Modifier, value: @Composable RowScope.() -> Unit) = Row(
    Modifier.fillMaxWidth().then(modifier).heightIn(min = 68.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        Text(label, color = SolanceDesign.text, style = MaterialTheme.typography.titleMedium)
        Text(detail, Modifier.padding(top = 2.dp), color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
    }
    value()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickTimeDialog(value: LocalTime, onPick: (LocalTime) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(value.hour, value.minute, is24Hour = true)
    // El reloj mide 256 dp: con los márgenes normales de un diálogo se cortaría en un teléfono angosto.
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.padding(12.dp).clip(RoundedCornerShape(40.dp)).background(if (SolanceDesign.isDark) SolanceDesign.surface else SolanceDesign.bg)
                .verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Las cifras gigantes de la app no caben en sus casillas.
            val type = MaterialTheme.typography
            MaterialTheme(typography = type.copy(displayLarge = type.displayLarge.copy(fontSize = 54.sp, lineHeight = 60.sp))) {
                TimePicker(state, colors = TimePickerDefaults.colors(
                    timeSelectorSelectedContainerColor = actionFill, timeSelectorSelectedContentColor = onAction,
                    timeSelectorUnselectedContainerColor = MaterialTheme.colorScheme.surfaceVariant, timeSelectorUnselectedContentColor = SolanceDesign.text,
                ))
            }
            Row(Modifier.align(Alignment.End)) {
                TextButton(onDismiss) { Text("Cancelar") }
                TextButton({ onPick(LocalTime.of(state.hour, state.minute)); onDismiss() }) { Text("Aceptar") }
            }
        }
    }
}

/** El recordatorio de esta compra. Al tocarlo se cambia o se quita. */
@Composable
internal fun ReminderRow(reminder: Reminder, debts: List<ReminderDebt>, tone: CardTone, allowed: Boolean, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().springTap(onClickLabel = "Cambiar recordatorio", onClick = onEdit)
            .clip(RoundedCornerShape(30.dp)).background(tone.ink).heightIn(min = 68.dp).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(SolIcons.BellRinging, null, Modifier.size(26.dp), tint = tone.fill)
        Column(Modifier.weight(1f)) {
            Text(if (debts.isEmpty()) "Recordármelo" else "Recordar${if (debts.size > 1) "les" else "le"} a ${debts.names()}", color = tone.fill, style = MaterialTheme.typography.titleMedium)
            Text(if (allowed) Reminders.describe(reminder, LocalDate.now()) else "Los avisos de Solance están apagados",
                Modifier.padding(top = 1.dp), color = tone.fill, style = MaterialTheme.typography.bodyMedium)
        }
        Icon(SolIcons.Next, null, Modifier.size(16.dp), tint = tone.fill)
    }
}
