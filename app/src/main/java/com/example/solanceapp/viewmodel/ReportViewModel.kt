package com.example.solanceapp.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.export.MonthlyReport
import com.example.solanceapp.data.repository.FinanceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth
import javax.inject.Inject

enum class ReportFormat(val label: String, val detail: String, val mime: String, val extension: String) {
    PDF("PDF", "Para leer, imprimir o mandar", "application/pdf", "pdf"),
    CSV("Hoja de cálculo (CSV)", "Se abre en Excel o Google Sheets", "text/csv", "csv"),
}

/** Escribe el resumen de un mes en el archivo que eligió la persona. */
@HiltViewModel
class ReportViewModel @Inject constructor(private val finance: FinanceRepository, @ApplicationContext private val context: Context) : ViewModel() {
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun export(uri: Uri, month: YearMonth, format: ReportFormat) {
        viewModelScope.launch {
            _message.value = try {
                withContext(Dispatchers.IO) {
                    val report = MonthlyReport.build(month, finance.getAllCards().first(), finance.getAllTransactions().first(), finance.getAllPayments().first())
                    val output = checkNotNull(context.contentResolver.openOutputStream(uri, "wt")) { "no se pudo abrir el archivo" }
                    output.use { if (format == ReportFormat.CSV) it.write(report.csv().toByteArray()) else report.pdf(it) }
                }
                "Resumen guardado"
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                "No se pudo guardar el resumen: ${error.message ?: "error desconocido"}"
            }
        }
    }

    fun clearMessage() { _message.value = null }
}
