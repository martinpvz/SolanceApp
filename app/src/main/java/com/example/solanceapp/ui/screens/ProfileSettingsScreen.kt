package com.example.solanceapp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.data.model.UserProfile
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.SolField
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.viewmodel.SettingsViewModel

private val emailPattern = Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")

@Composable
fun ProfileSettingsScreen(viewModel: SettingsViewModel, onNavigateBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Mientras carga se usa un perfil vacío fijo: uno nuevo en cada pasada borraría lo que se escribe.
    val empty = remember { UserProfile() }
    val profile = state.userProfile ?: empty
    var name by rememberSaveable(profile.ultimaActualizacion) { mutableStateOf(profile.nombre) }
    var lastName by rememberSaveable(profile.ultimaActualizacion) { mutableStateOf(profile.apellidos) }
    var email by rememberSaveable(profile.ultimaActualizacion) { mutableStateOf(profile.email) }
    var phone by rememberSaveable(profile.ultimaActualizacion) { mutableStateOf(profile.telefono) }
    val snackbar = remember { SnackbarHostState() }

    val nameError = if (name.isNotEmpty() && name.trim().length < 2) "Escribe al menos 2 letras" else null
    val emailError = if (email.isNotBlank() && !emailPattern.matches(email.trim())) "Revisa el correo" else null
    val phoneError = if (phone.isNotBlank() && phone.count(Char::isDigit) < 10) "Debe tener al menos 10 dígitos" else null
    val edited = profile.copy(nombre = name.trim(), apellidos = lastName.trim(), email = email.trim(), telefono = phone.trim())
    val canSave = edited != profile && name.isNotBlank() && listOf(nameError, emailError, phoneError).all { it == null } && !state.isSaving

    LaunchedEffect(state.successMessage, state.error) {
        (state.error ?: state.successMessage)?.let { snackbar.showSnackbar(it); viewModel.clearMessages() }
    }

    Box(Modifier.fillMaxSize().background(SolanceDesign.bg).safeDrawingPadding()) {
        Column {
            SolTopBar("Tus datos", onNavigateBack)
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("Se guardan solo en este teléfono.", color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
                SolField(name, { name = it }, "Nombre", error = nameError)
                SolField(lastName, { lastName = it }, "Apellidos")
                SolField(email, { email = it }, "Correo", keyboardType = KeyboardType.Email, error = emailError)
                SolField(phone, { phone = it }, "Teléfono", keyboardType = KeyboardType.Phone, error = phoneError, imeAction = ImeAction.Done)
                BigButton("Guardar cambios", { viewModel.updateProfile(edited.copy(monedaPreferida = "MXN")) },
                    Modifier.fillMaxWidth().padding(top = 8.dp), enabled = canSave)
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}
