package com.example.solanceapp.ui.screens

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import com.example.solanceapp.ui.theme.springTap
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.solanceapp.biometric.BiometricAuthManager
import com.example.solanceapp.biometric.BiometricAvailability
import com.example.solanceapp.biometric.getUserMessage
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.preferences.ThemeMode
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToTheme: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    preferencesRepository: UserPreferencesRepository
) {
    val uiState by viewModel.uiState.collectAsState()
    val themeMode by preferencesRepository.themeModeFlow.collectAsState(initial = ThemeMode.SYSTEM)
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    
    var showImportConfirmation by remember { mutableStateOf(false) }
    var showExportPassword by remember { mutableStateOf(false) }
    var showImportPassword by remember { mutableStateOf(false) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var pendingImportPassword by remember { mutableStateOf("") }
    
    // File picker para importar
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            pendingImportUri = it
            showImportPassword = true
        }
    }
    
    // Mostrar mensajes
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
    
    // Compartir archivo exportado
    LaunchedEffect(uiState.exportedFileUri) {
        uiState.exportedFileUri?.let { uri ->
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Compartir backup"))
            viewModel.consumeExportedFile()
        }
    }

    if (showExportPassword) {
        BackupPasswordDialog(
            title = "Proteger respaldo",
            supportingText = "Usa una contraseña de al menos 8 caracteres. La necesitarás para restaurar el archivo.",
            requireConfirmation = true,
            allowBlank = false,
            onConfirm = { password ->
                showExportPassword = false
                viewModel.exportData(password)
            },
            onDismiss = { showExportPassword = false },
        )
    }

    if (showImportPassword) {
        BackupPasswordDialog(
            title = "Abrir respaldo",
            supportingText = "Ingresa la contraseña. Déjala vacía solo para respaldos JSON antiguos.",
            requireConfirmation = false,
            allowBlank = true,
            onConfirm = { password ->
                pendingImportPassword = password
                showImportPassword = false
                showImportConfirmation = true
            },
            onDismiss = {
                showImportPassword = false
                pendingImportUri = null
            },
        )
    }
    
    // Diálogo de confirmación para importar
    if (showImportConfirmation) {
        AlertDialog(
            onDismissRequest = { showImportConfirmation = false },
            title = { Text("⚠️ Confirmar importación") },
            text = { 
                Text(
                    "Esta acción borrará todos los datos actuales y los reemplazará " +
                    "con los datos del archivo de respaldo.\n\n" +
                    "¿Estás seguro de continuar?"
                ) 
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingImportUri?.let { viewModel.importData(it, pendingImportPassword) }
                        showImportConfirmation = false
                        pendingImportUri = null
                        pendingImportPassword = ""
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Sí, importar")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showImportConfirmation = false
                    pendingImportUri = null
                    pendingImportPassword = ""
                }) {
                    Text("Cancelar")
                }
            }
        )
    }
    
    Scaffold(
        containerColor = com.example.solanceapp.ui.theme.SolanceDesign.bg,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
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
                    com.example.solanceapp.ui.components.Eyebrow(text = "CONFIGURACIÓN")
                    Spacer(modifier = Modifier.padding(top = 2.dp))
                    Text(
                        text = "Ajustes",
                        color = com.example.solanceapp.ui.theme.SolanceDesign.text,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.6).sp,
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
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
        ) {
            // Profile hero
            item {
                ProfileHeaderCard(
                    nombre = uiState.userProfile?.nombre ?: "Usuario",
                    apellidos = uiState.userProfile?.apellidos ?: "",
                    email = uiState.userProfile?.email ?: "Sin email",
                    onEditClick = onNavigateToProfile,
                )
            }

            // Cuenta
            item {
                com.example.solanceapp.ui.components.SolSettingsGroup(title = "CUENTA") {
                    com.example.solanceapp.ui.components.SolSettingRow(
                        icon = Icons.Default.Person,
                        iconBg = LocalAccent.current,
                        label = "Información personal",
                        onClick = onNavigateToProfile,
                    )
                    com.example.solanceapp.ui.components.SolSettingRow(
                        icon = Icons.Default.Notifications,
                        iconBg = LocalAccent.current,
                        label = "Notificaciones",
                        onClick = onNavigateToNotifications,
                        last = true,
                    )
                }
            }

            // Personalización
            item {
                com.example.solanceapp.ui.components.SolSettingsGroup(title = "PERSONALIZACIÓN") {
                    com.example.solanceapp.ui.components.SolSettingRow(
                        icon = Icons.Default.Palette,
                        iconBg = LocalAccent.current,
                        label = "Tema",
                        value = when (themeMode) {
                            ThemeMode.LIGHT -> "Claro"
                            ThemeMode.DARK -> "Oscuro"
                            ThemeMode.SYSTEM -> "Auto"
                        },
                        onClick = onNavigateToTheme,
                    )
                    com.example.solanceapp.ui.components.SolSettingRow(
                        icon = Icons.Default.AttachMoney,
                        iconBg = LocalAccent.current,
                        label = "Moneda",
                        value = uiState.userProfile?.monedaPreferida ?: "MXN",
                        onClick = onNavigateToProfile,
                        last = true,
                    )
                }
            }

            // Seguridad (delegates to existing biometric section logic)
            item {
                BiometricSettingsSection(
                    preferencesRepository = preferencesRepository,
                    snackbarHostState = snackbarHostState,
                )
            }

            // Datos
            item {
                com.example.solanceapp.ui.components.SolSettingsGroup(title = "DATOS") {
                    com.example.solanceapp.ui.components.SolSettingRow(
                        icon = Icons.Default.FileUpload,
                        iconBg = LocalAccent.current,
                        label = if (uiState.isExporting) "Exportando..." else "Exportar datos",
                        value = "Cifrado",
                        onClick = { if (!uiState.isExporting) showExportPassword = true },
                    )
                    com.example.solanceapp.ui.components.SolSettingRow(
                        icon = Icons.Default.FileDownload,
                        iconBg = LocalAccent.current,
                        label = if (uiState.isImporting) "Importando..." else "Importar datos",
                        onClick = {
                            if (!uiState.isImporting) importLauncher.launch("*/*")
                        },
                        last = true,
                    )
                }
            }

            // Acerca
            item {
                com.example.solanceapp.ui.components.SolSettingsGroup(title = "ACERCA DE") {
                    com.example.solanceapp.ui.components.SolSettingRow(
                        icon = Icons.Default.Info,
                        iconBg = LocalAccent.current,
                        label = "Política de privacidad",
                        onClick = {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW,
                                    Uri.parse("https://solance-privacidad.philustrar.chatgpt.site")))
                            } catch (_: android.content.ActivityNotFoundException) {
                                android.widget.Toast.makeText(context, "No hay un navegador disponible", android.widget.Toast.LENGTH_LONG).show()
                            }
                        },
                    )

                    com.example.solanceapp.ui.components.SolSettingRow(
                        icon = Icons.Default.Info,
                        iconBg = com.example.solanceapp.ui.theme.SolanceDesign.textFaint,
                        label = "Versión",
                        value = com.example.solanceapp.BuildConfig.VERSION_NAME,
                        last = true,
                    )
                }
            }
            
            // Version footer
            item {
                Text(
                    text = "Solance " + com.example.solanceapp.BuildConfig.VERSION_NAME,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .wrapContentWidth(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

@Composable
private fun BackupPasswordDialog(
    title: String,
    supportingText: String,
    requireConfirmation: Boolean,
    allowBlank: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(supportingText, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; error = null },
                    label = { Text("Contraseña") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                )
                if (requireConfirmation) {
                    OutlinedTextField(
                        value = confirmation,
                        onValueChange = { confirmation = it; error = null },
                        label = { Text("Confirmar contraseña") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    error = when {
                        !allowBlank && password.length < 8 -> "Usa al menos 8 caracteres"
                        password.isNotEmpty() && password.length < 8 -> "Usa al menos 8 caracteres o déjala vacía para JSON antiguo"
                        requireConfirmation && password != confirmation -> "Las contraseñas no coinciden"
                        else -> null
                    }
                    if (error == null) onConfirm(password)
                }
            ) { Text("Continuar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
private fun ProfileHeaderCard(
    nombre: String,
    apellidos: String,
    email: String,
    onEditClick: () -> Unit
) {
    val initial = (nombre.firstOrNull() ?: 'U').uppercaseChar().toString()
    val sd = com.example.solanceapp.ui.theme.SolanceDesign
    val accent = LocalAccent.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(listOf(accent.copy(alpha = 0.10f), accent.copy(alpha = 0.05f)))
            )
            .border(1.dp, sd.line, RoundedCornerShape(22.dp))
            .springTap(onClick = onEditClick)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.7f)))),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                color = sd.onAccent,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        Spacer(modifier = Modifier.padding(start = 14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (nombre.isNotEmpty()) "$nombre $apellidos".trim() else "Usuario",
                color = sd.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
                maxLines = 1,
            )
            if (email.isNotEmpty() && email != "Sin email") {
                Text(
                    text = email,
                    color = sd.textDim,
                    fontFamily = com.example.solanceapp.ui.theme.SolMono,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
        }
        Icon(
            imageVector = Icons.Default.Edit,
            contentDescription = "Editar",
            tint = sd.textFaint,
            modifier = Modifier.size(18.dp),
        )
    }
}


@Composable
private fun BiometricSettingsSection(
    preferencesRepository: UserPreferencesRepository,
    snackbarHostState: SnackbarHostState,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    val biometricManager = remember { BiometricAuthManager(context) }
    val biometricAvailability = remember { biometricManager.canAuthenticate() }
    
    val isBiometricEnabled by preferencesRepository.biometricEnabledFlow.collectAsState(initial = false)
    val isBankNotificationsEnabled by preferencesRepository.bankNotificationsEnabled.collectAsState(initial = false)
    
    val isAvailable = biometricAvailability is BiometricAvailability.Available
    
    // Necesitamos la activity para autenticación
    val activity = context as? androidx.fragment.app.FragmentActivity
    
    var showNotificationPermissionDialog by remember { mutableStateOf(false) }
    var showDetectionPreview by remember { mutableStateOf(false) }
    var pendingNotificationPermissionCheck by remember { mutableStateOf(false) }
    var hasSyncedWithSystem by remember { mutableStateOf(false) }
    var userDisabledFeature by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, isBankNotificationsEnabled, pendingNotificationPermissionCheck, userDisabledFeature) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                val checker = com.example.solanceapp.utils.NotificationListenerChecker
                val serviceEnabled = checker.isNotificationServiceEnabled(context)

                if (serviceEnabled) {
                    if (pendingNotificationPermissionCheck && !isBankNotificationsEnabled) {
                        scope.launch {
                            preferencesRepository.setBankNotificationsEnabled(true)
                        }
                        userDisabledFeature = false
                        android.widget.Toast.makeText(
                            context,
                            "Acceso a notificaciones concedido",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    } else if (!hasSyncedWithSystem && !isBankNotificationsEnabled && !userDisabledFeature) {
                        scope.launch {
                            preferencesRepository.setBankNotificationsEnabled(true)
                        }
                        userDisabledFeature = false
                    } else if (pendingNotificationPermissionCheck) {
                        android.widget.Toast.makeText(
                            context,
                            "El acceso a notificaciones ya estaba activo",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                } else {
                    if (isBankNotificationsEnabled) {
                        scope.launch {
                            preferencesRepository.setBankNotificationsEnabled(false)
                        }
                        android.widget.Toast.makeText(
                            context,
                            "Activa el acceso a notificaciones para usar la detección de compras",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                        userDisabledFeature = true
                    } else if (pendingNotificationPermissionCheck) {
                        android.widget.Toast.makeText(
                            context,
                            "No se concedió el acceso a notificaciones",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                    if (!isBankNotificationsEnabled) {
                        userDisabledFeature = true
                    }
                }

                pendingNotificationPermissionCheck = false
                hasSyncedWithSystem = true
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    
    com.example.solanceapp.ui.components.SolSettingsGroup(title = "SEGURIDAD") {
        com.example.solanceapp.ui.components.SolSettingRow(
            icon = Icons.Default.Fingerprint,
            iconBg = LocalAccent.current,
            label = "Bloqueo biométrico",
            toggle = isBiometricEnabled,
            onToggleChange = { enabled ->
                if (enabled && !isAvailable) {
                    scope.launch {
                        snackbarHostState.showSnackbar(biometricAvailability.getUserMessage())
                    }
                } else if (enabled && activity != null) {
                    biometricManager.authenticate(
                        activity = activity,
                        title = "Activar autenticación biométrica",
                        subtitle = "Verifica tu identidad para activar esta función",
                        negativeButtonText = "Cancelar",
                        onSuccess = {
                            scope.launch {
                                preferencesRepository.setBiometricEnabled(true)
                                snackbarHostState.showSnackbar("Bloqueo biométrico activado")
                            }
                        },
                        onError = { _, errorMessage ->
                            scope.launch { snackbarHostState.showSnackbar("Error: $errorMessage") }
                        },
                        onFailed = {
                            scope.launch { snackbarHostState.showSnackbar("Autenticación fallida") }
                        }
                    )
                } else if (!enabled) {
                    scope.launch {
                        preferencesRepository.setBiometricEnabled(false)
                        snackbarHostState.showSnackbar("Bloqueo biométrico desactivado")
                    }
                }
            },
        )
        com.example.solanceapp.ui.components.SolSettingRow(
            icon = Icons.Default.NotificationsActive,
            iconBg = LocalAccent.current,
            label = "Detección de compras",
            toggle = isBankNotificationsEnabled,
            onToggleChange = { enabled ->
                if (enabled) {
                    showNotificationPermissionDialog = true
                    pendingNotificationPermissionCheck = true
                    userDisabledFeature = false
                } else {
                    pendingNotificationPermissionCheck = false
                    userDisabledFeature = true
                    scope.launch {
                        preferencesRepository.setBankNotificationsEnabled(false)
                        snackbarHostState.showSnackbar("Detección desactivada")
                    }
                }
            },
            last = true,
        )
    }
    
    TextButton(onClick = { showDetectionPreview = true }) { Text("Probar una notificación de compra") }
    if (showDetectionPreview) PurchaseDetectionPreview { showDetectionPreview = false }
    if (showNotificationPermissionDialog) {
        AlertDialog(
            onDismissRequest = {
                showNotificationPermissionDialog = false
                pendingNotificationPermissionCheck = false
            },
            icon = { Icon(Icons.Default.NotificationsActive, contentDescription = null) },
            title = { Text("Detección de Compras") },
            text = {
                Text(
                    "Esta función experimental lee notificaciones bancarias para detectar compras automáticamente.\n\n" +
                    "Para activarla, debes permitir acceso a notificaciones en la siguiente pantalla.\n\n" +
                    "La compatibilidad depende del formato que use cada banco; revisa siempre monto, moneda y tarjeta antes de guardar."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNotificationPermissionDialog = false
                        // Abrir ajustes de acceso a notificaciones
                        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                        context.startActivity(intent)
                    }
                ) {
                    Text("Abrir ajustes")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showNotificationPermissionDialog = false
                        pendingNotificationPermissionCheck = false
                    }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }
}


@Composable
private fun PurchaseDetectionPreview(onDismiss: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var checked by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<com.example.solanceapp.utils.ParsedBankPurchase?>(null) }
    AlertDialog(onDismissRequest=onDismiss, title={ Text("Probar detección") }, text={
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("Copia una notificación bancaria para revisar el importe, comercio y tarjeta. Es una vista previa local.")
            OutlinedTextField(value=title,onValueChange={title=it;checked=false},label={Text("Título de la notificación")},modifier=Modifier.fillMaxWidth())
            OutlinedTextField(value=body,onValueChange={body=it;checked=false},label={Text("Texto de la notificación")},modifier=Modifier.fillMaxWidth(),minLines=3,maxLines=6)
            if (checked) {
                val purchase = result
                if (purchase == null) Text("No se identifica una compra con importe. Revisa que el texto esté completo y que no sea un abono, rechazo o promoción.")
                else Text("${com.example.solanceapp.utils.FormatUtils.formatCurrency(purchase.amount)} ${purchase.currencyCode}\n${purchase.merchant}\nTarjeta: ${purchase.cardLastDigits ?: "sin terminación; selección manual"}")
            }
        }
    }, confirmButton={ TextButton(onClick={result=com.example.solanceapp.utils.BankPurchaseParser.parse(title,body);checked=true},enabled=body.isNotBlank()) { Text("Probar") } },
        dismissButton={ TextButton(onClick=onDismiss) { Text("Cerrar") } })
}
