package com.example.solanceapp.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.solanceapp.utils.FormatUtils
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

@Composable
fun DateField(
    value: Long,
    onValueChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Fecha",
    enabled: Boolean = true,
) {
    var showPicker by rememberSaveable { mutableStateOf(false) }

    FormRow(
        label,
        when (FormatUtils.daysUntil(value)) {
            0 -> "Hoy"
            -1 -> "Ayer"
            1 -> "Mañana"
            else -> FormatUtils.formatLongDate(value)
        },
        modifier, onClickLabel = "Cambiar fecha", enabled = enabled,
        leading = { Icon(SolIcons.Calendar, null, Modifier.size(24.dp), tint = toneInk) },
    ) { showPicker = true }

    if (showPicker) PickDateDialog(Instant.ofEpochMilli(value).atZone(ZoneId.systemDefault()).toLocalDate(), { onValueChange(pickedMillis(it)) }, { showPicker = false })
}

/** Calendario para elegir un día; con [from] no deja elegir uno anterior. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickDateDialog(value: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit, from: LocalDate? = null) {
    // El calendario trabaja con días en UTC.
    fun millis(date: LocalDate) = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val state = rememberDatePickerState(
        initialSelectedDateMillis = millis(if (from != null && value < from) from else value),
        selectableDates = if (from == null) DatePickerDefaults.AllDates else remember(from) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= millis(from)
                override fun isSelectableYear(year: Int) = year >= from.year
            }
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                onDismiss()
            }) { Text("Aceptar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    ) { DatePicker(state = state) }
}

/** Mediodía del día elegido. Si es hoy, nunca después de este momento: una compra "en el futuro" no contaría todavía. */
internal fun pickedMillis(date: LocalDate, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Long {
    val noon = date.atTime(LocalTime.NOON).atZone(zone).toInstant().toEpochMilli()
    return if (date == Instant.ofEpochMilli(now).atZone(zone).toLocalDate()) noon.coerceAtMost(now) else noon
}
