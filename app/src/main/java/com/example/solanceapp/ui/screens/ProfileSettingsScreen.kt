package com.example.solanceapp.ui.screens

import com.example.solanceapp.ui.components.BigTitle
import com.example.solanceapp.ui.components.ColorScreen
import com.example.solanceapp.ui.components.SolIcons
import com.example.solanceapp.ui.components.screenTone
import com.example.solanceapp.ui.components.toneInk
import com.example.solanceapp.ui.theme.SolPink
import com.example.solanceapp.ui.theme.navigationBarInset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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

    Box(Modifier.fillMaxSize()) {
        ColorScreen("Tus datos", onNavigateBack, screenTone(SolPink), Modifier.imePadding()) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp + navigationBarInset()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BigTitle("Hola,", name.trim().ifEmpty { "¿quién eres?" }, modifier = Modifier.padding(horizontal = 8.dp), size = 128)
                Text("Tus datos se guardan solo en este teléfono.", Modifier.padding(horizontal = 8.dp).padding(top = 6.dp, bottom = 18.dp), color = toneInk, style = MaterialTheme.typography.titleMedium)
                SolField(name, { name = it }, "Nombre", icon = SolIcons.User, error = nameError)
                SolField(lastName, { lastName = it }, "Apellidos", icon = SolIcons.User)
                SolField(email, { email = it }, "Correo", icon = SolIcons.Inbox, keyboardType = KeyboardType.Email, error = emailError)
                SolField(phone, { phone = it }, "Teléfono", icon = SolIcons.TestMessage, keyboardType = KeyboardType.Phone, error = phoneError, imeAction = ImeAction.Done)
                BigButton("Guardar cambios", { viewModel.updateProfile(edited.copy(monedaPreferida = "MXN")) },
                    Modifier.fillMaxWidth().padding(top = 12.dp), enabled = canSave)
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }
}
