package com.example.solanceapp.viewmodel

import android.util.Log
import com.example.solanceapp.data.repository.PlanningRepository
import com.example.solanceapp.notification.PurchaseNotifier
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.solanceapp.data.export.DataExporter
import com.example.solanceapp.data.export.DataImporter
import com.example.solanceapp.data.model.UserProfile
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.notification.NotificationHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val userProfile: UserProfile? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val isExporting: Boolean = false,
    val isImporting: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null,
    val exportedFileUri: Uri? = null,
    /** Respaldo elegido y su contraseña, hasta que se confirma o se cancela. */
    val importUri: Uri? = null,
    val importPassword: String? = null,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: FinanceRepository,
    @ApplicationContext private val context: Context,
    private val notificationHelper: NotificationHelper,
    private val purchaseNotifier: PurchaseNotifier? = null,
    private val planning: PlanningRepository? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState(isLoading = true))
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val dataExporter = DataExporter(context, repository)
    private val dataImporter = DataImporter(context, repository)

    init {
        loadUserProfile()
    }

    private fun loadUserProfile() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                repository.getUserProfile().collect { profile ->
                    _uiState.update {
                        it.copy(
                            userProfile = profile ?: UserProfile(),
                            isLoading = false,
                            error = null
                        )
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "Error al cargar perfil: ${e.message}"
                    )
                }
            }
        }
    }

    fun updateProfile(profile: UserProfile) {
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null, successMessage = null) }
            try {
                val updatedProfile = profile.copy(
                    ultimaActualizacion = System.currentTimeMillis()
                )
                repository.upsertUserProfile(updatedProfile)
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        successMessage = "Perfil actualizado correctamente"
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        error = "Error al guardar: ${e.message}"
                    )
                }
            }
        }
    }

    fun exportData(password: String) {
        if (_uiState.value.isExporting || _uiState.value.isImporting) return
        viewModelScope.launch {
            _uiState.update { 
                it.copy(
                    isExporting = true, 
                    error = null, 
                    successMessage = null,
                    exportedFileUri = null
                ) 
            }
            try {
                val result = dataExporter.exportData(password.toCharArray())
                result.fold(
                    onSuccess = { uri ->
                        _uiState.update {
                            it.copy(
                                isExporting = false,
                                exportedFileUri = uri,
                                successMessage = "Respaldo cifrado exportado correctamente"
                            )
                        }
                    },
                    onFailure = { error ->
                        _uiState.update {
                            it.copy(
                                isExporting = false,
                                error = "Error al exportar: ${error.message}"
                            )
                        }
                    }
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        error = "Error inesperado: ${e.message}"
                    )
                }
            }
        }
    }

    fun chooseBackup(uri: Uri) = _uiState.update { it.copy(importUri = uri, importPassword = null) }

    fun setImportPassword(password: String) = _uiState.update { it.copy(importPassword = password) }

    fun cancelImport() = _uiState.update { it.copy(importUri = null, importPassword = null) }

    fun confirmImport() {
        val state = _uiState.value
        val uri = state.importUri ?: return
        cancelImport()
        importData(uri, state.importPassword.orEmpty())
    }

    fun importData(uri: Uri, password: String) {
        if (_uiState.value.isExporting || _uiState.value.isImporting) return
        viewModelScope.launch {
            _uiState.update { 
                it.copy(
                    isImporting = true, 
                    error = null, 
                    successMessage = null
                ) 
            }
            try {
                val previousCards = repository.getAllCards().first()
                val result = dataImporter.importData(uri, password.toCharArray())
                if (result.isSuccess) {
                    // El respaldo reemplaza las tarjetas y sus ids: los recordatorios también.
                    previousCards.forEach { notificationHelper.cancelNotifications(it.id) }
                    repository.getAllCards().first().forEach(notificationHelper::scheduleNotification)
                    // Los cargos que vencieron desde que se hizo el respaldo aparecen de una vez.
                    try {
                        planning?.processDue()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Log.e("SettingsViewModel", "No se registraron los cargos pendientes", error)
                    }
                }
                result.fold(
                    onSuccess = { stats ->
                        _uiState.update {
                            it.copy(
                                isImporting = false,
                                successMessage = "Datos importados: ${stats.cardsImported} tarjetas, " +
                                        "${stats.transactionsImported} transacciones, " +
                                        "${stats.paymentsImported} pagos, " +
                                        "${stats.installmentPaymentsImported} cuotas MSI"
                            )
                        }
                    },
                    onFailure = { error ->
                        _uiState.update {
                            it.copy(
                                isImporting = false,
                                error = "Error al importar: ${error.message}"
                            )
                        }
                    }
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        error = "Error inesperado: ${e.message}"
                    )
                }
            }
        }
    }

    /** Manda un aviso inventado para ver cómo se ven los de verdad. */
    fun sendSampleNotice() {
        val notifier = purchaseNotifier ?: return
        if (!notifier.canNotify()) {
            _uiState.update { it.copy(error = "Primero permite los avisos de Solance en Recordatorios") }
            return
        }
        viewModelScope.launch {
            notifier.showSample(repository.getAllCards().first().firstOrNull())
            _uiState.update { it.copy(successMessage = "Listo: baja la barra de avisos para verlo") }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(error = null, successMessage = null) }
    }

    fun consumeExportedFile() = _uiState.update { it.copy(exportedFileUri = null) }

}
