package com.example.solanceapp.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.solanceapp.data.model.UserProfile
import com.example.solanceapp.ui.components.SolancePrimaryButton
import com.example.solanceapp.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToNotifications: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val profile = uiState.userProfile ?: UserProfile()
    
    var nombre by remember(profile) { mutableStateOf(profile.nombre) }
    var apellidos by remember(profile) { mutableStateOf(profile.apellidos) }
    var email by remember(profile) { mutableStateOf(profile.email) }
    var telefono by remember(profile) { mutableStateOf(profile.telefono) }
    
    // Validation states
    var nombreError by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var telefonoError by remember { mutableStateOf<String?>(null) }
    
    // Validate fields in real-time
    LaunchedEffect(nombre) {
        nombreError = when {
            nombre.isBlank() -> "El nombre es obligatorio"
            nombre.length < 2 -> "El nombre debe tener al menos 2 caracteres"
            else -> null
        }
    }
    
    LaunchedEffect(email) {
        emailError = when {
            email.isNotBlank() && !email.contains("@") -> "Email inválido"
            email.isNotBlank() && !email.contains(".") -> "Email inválido"
            else -> null
        }
    }
    
    LaunchedEffect(telefono) {
        telefonoError = when {
            telefono.isNotBlank() && telefono.length < 10 -> "El teléfono debe tener al menos 10 dígitos"
            else -> null
        }
    }
    
    val hasChanges = nombre != profile.nombre ||
            apellidos != profile.apellidos ||
            email != profile.email ||
            telefono != profile.telefono
    
    val isValid = nombreError == null && emailError == null && telefonoError == null
    
    // Show snackbar for messages
    val snackbarHostState = remember { SnackbarHostState() }
    
    LaunchedEffect(uiState.successMessage) {
        uiState.successMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.clearMessages()
        }
    }
    
    LaunchedEffect(uiState.error) {
        uiState.error?.let { error ->
            snackbarHostState.showSnackbar(
                message = error,
                duration = SnackbarDuration.Long
            )
            viewModel.clearMessages()
        }
    }
    
    Scaffold(
        containerColor = com.example.solanceapp.ui.theme.SolanceDesign.bg,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                com.example.solanceapp.ui.components.IconBtn(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver",
                    onClick = onNavigateBack,
                )
                Spacer(modifier = Modifier.padding(start = 12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    com.example.solanceapp.ui.components.Eyebrow(text = "PERFIL")
                    Spacer(modifier = Modifier.padding(top = 2.dp))
                    Text(
                        text = "Mis datos",
                        color = com.example.solanceapp.ui.theme.SolanceDesign.text,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.4).sp,
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Información Personal Section
            item {
                Text(
                    text = "INFORMACIÓN PERSONAL",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            
            item {
                Column {
                    OutlinedTextField(
                        value = nombre,
                        onValueChange = { nombre = it },
                        label = { Text("Nombre *") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        isError = nombreError != null && nombre.isNotBlank()
                    )
                    if (nombreError != null && nombre.isNotBlank()) {
                        Text(
                            text = nombreError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(start = 16.dp, top = 4.dp)
                        )
                    }
                }
            }
            
            item {
                OutlinedTextField(
                    value = apellidos,
                    onValueChange = { apellidos = it },
                    label = { Text("Apellidos") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
            
            item {
                Column {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        isError = emailError != null && email.isNotBlank()
                    )
                    if (emailError != null && email.isNotBlank()) {
                        Text(
                            text = emailError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(start = 16.dp, top = 4.dp)
                        )
                    }
                }
            }
            
            item {
                Column {
                    OutlinedTextField(
                        value = telefono,
                        onValueChange = { telefono = it },
                        label = { Text("Teléfono") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        isError = telefonoError != null && telefono.isNotBlank()
                    )
                    if (telefonoError != null && telefono.isNotBlank()) {
                        Text(
                            text = telefonoError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(start = 16.dp, top = 4.dp)
                        )
                    }
                }
            }
            
            // Preferencias Section
            item {
                Text(
                    text = "PREFERENCIAS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            
            item {
                Column {
                    OutlinedTextField(
                        value = "MXN",
                        onValueChange = { },
                        label = { Text("Moneda") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        enabled = false,
                        colors = OutlinedTextFieldDefaults.colors(
                            disabledTextColor = MaterialTheme.colorScheme.onSurface,
                            disabledBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    )
                    Text(
                        text = "Actualmente solo disponible para México",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, top = 4.dp)
                    )
                }
            }
            
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateToNotifications() },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Notificaciones",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Configurar recordatorios de fechas de pago",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = "Ir a configuración",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            
            // Save Button
            item {
                Spacer(modifier = Modifier.height(8.dp))
                SolancePrimaryButton(
                    text = "Guardar cambios",
                    onClick = {
                        if (isValid && nombre.isNotBlank()) {
                            viewModel.updateProfile(
                                profile.copy(
                                    nombre = nombre.trim(),
                                    apellidos = apellidos.trim(),
                                    email = email.trim(),
                                    telefono = telefono.trim(),
                                    monedaPreferida = "MXN",
                                )
                            )
                        }
                    },
                    enabled = hasChanges && isValid && nombre.isNotBlank() && !uiState.isSaving,
                    isLoading = uiState.isSaving,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
