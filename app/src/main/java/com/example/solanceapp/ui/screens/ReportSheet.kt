package com.example.solanceapp.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.ActivityNotFoundException
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.ui.components.MessageDialog
import com.example.solanceapp.ui.components.SelectSheet
import com.example.solanceapp.viewmodel.ReportFormat
import com.example.solanceapp.viewmodel.ReportViewModel
import java.time.YearMonth

/** Elige formato y lugar para guardar el resumen de [month]. */
@Composable
fun ReportSheet(viewModel: ReportViewModel, month: YearMonth?, onDismiss: () -> Unit) {
    val message by viewModel.message.collectAsStateWithLifecycle()
    // Se recuerda aparte: al volver del selector de archivos la hoja ya se cerró.
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    var noPicker by rememberSaveable { mutableStateOf(false) }
    val pickers = ReportFormat.entries.associateWith { format ->
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(format.mime)) { uri ->
            if (uri != null) pending?.let { viewModel.export(uri, YearMonth.parse(it), format) }
            pending = null
        }
    }
    if (month != null) SelectSheet(
        title = "Descargar ${monthTitle(month).lowercase()}", items = ReportFormat.entries, selectedItem = null,
        onItemSelected = { format ->
            pending = month.toString()
            try {
                pickers.getValue(format).launch("Solance-$month.${format.extension}")
            } catch (_: ActivityNotFoundException) {
                pending = null; noPicker = true
            }
        },
        onDismiss = onDismiss, itemLabel = { it.label }, itemDetail = { it.detail },
    )
    message?.let { MessageDialog("Resumen del mes", it, viewModel::clearMessage) }
    if (noPicker) MessageDialog("Resumen del mes", "Tu teléfono no tiene una app para guardar archivos.") { noPicker = false }
}
