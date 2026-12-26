package com.example.solanceapp.viewmodel

import android.util.Log
import com.example.solanceapp.data.export.AutoBackup
import com.example.solanceapp.data.preferences.UserPreferencesRepository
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    /** Carpeta elegida para el respaldo automático, hasta que se le pone contraseña. */
    val autoFolder: Uri? = null,
    val isSettingUpAuto: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: FinanceRepository,
    @ApplicationContext private val context: Context,
    private val notificationHelper: NotificationHelper,
    private val purchaseNotifier: PurchaseNotifier? = null,
    private val planning: PlanningRepository? = null,
    private val preferences: UserPreferencesRepository? = null,
    private val autoBackup: AutoBackup? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState(isLoading = true))
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val dataExporter = DataExporter(context, repository, preferences)
    private val dataImporter = DataImporter(context, repository, preferences)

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
                        preferences?.setLastBackup(System.currentTimeMillis())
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

    fun chooseAutoFolder(uri: Uri) = _uiState.update { it.copy(autoFolder = uri) }

    fun cancelAuto() = _uiState.update { it.copy(autoFolder = null) }

    fun enableAuto(password: String) {
        val folder = _uiState.value.autoFolder ?: return
        val backup = autoBackup ?: return
        if (_uiState.value.isSettingUpAuto) return
        _uiState.update { it.copy(autoFolder = null, isSettingUpAuto = true, error = null, successMessage = null) }
        viewModelScope.launch {
            try {
                backup.enable(folder, password)
                _uiState.update { it.copy(isSettingUpAuto = false, successMessage = "Listo: ya guardamos la primera copia") }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _uiState.update { it.copy(isSettingUpAuto = false, error = "No se pudo guardar en esa carpeta. Prueba con otra. (${e.message})") }
            }
        }
    }

    fun disableAuto() {
        viewModelScope.launch {
            try {
                autoBackup?.disable()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "No se pudo apagar: ${e.message}") }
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
            try {
                val card = repository.getAllCards().first().firstOrNull()
                // Dibujar el aviso carga las letras y sus imágenes: no debe detener la pantalla.
                withContext(Dispatchers.Default) { notifier.showSample(card) }
                _uiState.update { it.copy(successMessage = "Listo: baja la barra de avisos para verlo") }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { it.copy(error = "No se pudo mostrar el aviso de ejemplo") }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(error = null, successMessage = null) }
    }

    fun consumeExportedFile() = _uiState.update { it.copy(exportedFileUri = null) }

}
