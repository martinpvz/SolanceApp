package com.example.solanceapp.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.solanceapp.utils.FormatUtils
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(
    value: Long,
    onValueChange: (Long) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Fecha",
    enabled: Boolean = true,
) {
    var showPicker by remember { mutableStateOf(false) }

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

    if (showPicker) {
        val localDate = Instant.ofEpochMilli(value)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        val pickerMillis = localDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = pickerMillis)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { selectedUtcMillis ->
                            val selectedDate = Instant.ofEpochMilli(selectedUtcMillis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            onValueChange(pickedMillis(selectedDate))
                        }
                        showPicker = false
                    }
                ) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text("Cancelar") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

/** Mediodía del día elegido. Si es hoy, nunca después de este momento: una compra "en el futuro" no contaría todavía. */
internal fun pickedMillis(date: LocalDate, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Long {
    val noon = date.atTime(LocalTime.NOON).atZone(zone).toInstant().toEpochMilli()
    return if (date == Instant.ofEpochMilli(now).atZone(zone).toLocalDate()) noon.coerceAtMost(now) else noon
}
