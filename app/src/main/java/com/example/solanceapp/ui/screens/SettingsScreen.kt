package com.example.solanceapp.ui.screens

import android.os.Build
import android.content.ActivityNotFoundException
import androidx.biometric.BiometricPrompt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.data.export.AutoBackup
import com.example.solanceapp.data.preferences.AutoBackupSettings
import com.example.solanceapp.ui.components.categoryAccent
import com.example.solanceapp.ui.components.SolIcons
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.solanceapp.BuildConfig
import com.example.solanceapp.biometric.BiometricAuthManager
import com.example.solanceapp.biometric.BiometricAvailability
import com.example.solanceapp.biometric.getUserMessage
import com.example.solanceapp.data.preferences.ThemeMode
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.ui.components.BigButton
import com.example.solanceapp.ui.components.ConfirmDialog
import com.example.solanceapp.ui.components.SolSettingRow
import com.example.solanceapp.ui.components.SolSettingsGroup
import com.example.solanceapp.ui.components.SolSheet
import com.example.solanceapp.ui.components.SolSurface
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.screenInsets
import com.example.solanceapp.utils.BankPurchaseParser
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.NotificationAccess
import com.example.solanceapp.utils.ParsedBankPurchase
import com.example.solanceapp.utils.tryStart
import com.example.solanceapp.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch

private const val PRIVACY_URL = "https://solance-privacidad.philustrar.chatgpt.site"

private enum class SettingsDialog { EXPORT, DETECTION_ACCESS, DETECTION_TEST }

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToTheme: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    preferencesRepository: UserPreferencesRepository,
    showBack: Boolean = false,
    onNavigateToInbox: () -> Unit = {},
    onNavigateToSubscriptions: () -> Unit = {},
    onNavigateToBudgets: () -> Unit = {},
    onNavigateToFuture: () -> Unit = {},
    onNavigateToMerchants: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val themeMode by preferencesRepository.themeModeFlow.collectAsStateWithLifecycle(null)
    val hideAmounts by preferencesRepository.hideAmountsFlow.collectAsStateWithLifecycle(null)
    val biometricEnabled by preferencesRepository.biometricEnabledFlow.collectAsStateWithLifecycle(null)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var dialog by rememberSaveable { mutableStateOf<SettingsDialog?>(null) }
    val pickBackup = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.chooseBackup(uri)
    }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.chooseAutoFolder(uri)
    }
    val lastBackup by preferencesRepository.lastBackupFlow.collectAsStateWithLifecycle(0L)
    val auto by preferencesRepository.autoBackupFlow.collectAsStateWithLifecycle(AutoBackupSettings())
    val biometrics = remember { BiometricAuthManager(context) }

    LaunchedEffect(state.successMessage) {
        state.successMessage?.let { snackbar.showSnackbar(it); viewModel.clearMessages() }
    }
    LaunchedEffect(state.error) {
        state.error?.let { snackbar.showSnackbar(it, duration = SnackbarDuration.Long); viewModel.clearMessages() }
    }
    LaunchedEffect(state.exportedFileUri) {
        state.exportedFileUri?.let { uri ->
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (!context.tryStart(Intent.createChooser(share, "Guardar respaldo"))) snackbar.showSnackbar("No hay una app para guardar el respaldo")
            viewModel.consumeExportedFile()
        }
    }

    val detection = rememberDetection(preferencesRepository)

    Box(Modifier.fillMaxSize().background(SolanceDesign.bg)) {
        Column(Modifier.fillMaxSize().screenInsets()) {
            SolTopBar("Ajustes", onBack = if (showBack) onNavigateBack else null)
            // Los interruptores se dibujan ya en su posición, no apagados y luego encendidos.
            if (themeMode != null && hideAmounts != null && biometricEnabled != null && detection.ready) Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                val profile = state.userProfile
                ProfileCard(
                    listOfNotNull(profile?.nombre, profile?.apellidos).filter { it.isNotBlank() }.joinToString(" "),
                    profile?.email.orEmpty(), onNavigateToProfile,
                )
                SolSettingsGroup("Tu dinero") {
                    SolSettingRow(SolIcons.Subscription, categoryAccent("Suscripciones"), "Suscripciones",
                        detail = "Cargos que se repiten", onClick = onNavigateToSubscriptions)
                    SolSettingRow(SolIcons.Budget, categoryAccent("Comida y Bebidas"), "Presupuestos",
                        detail = "Topes por categoría", onClick = onNavigateToBudgets)
                    SolSettingRow(SolIcons.Calendar, categoryAccent("Viajes"), "Próximos meses",
                        detail = "Lo que ya debes y un simulador a meses", onClick = onNavigateToFuture, last = true)
                }
                SolSettingsGroup("Personalización") {
                    SolSettingRow(SolIcons.Palette, categoryAccent("Ropa y Accesorios"), "Tema y color",
                        value = when (themeMode) {
                            ThemeMode.LIGHT -> "Claro"
                            ThemeMode.DARK -> "Oscuro"
                            else -> "Automático"
                        }, onClick = onNavigateToTheme)
                    SolSettingRow(SolIcons.Bell, categoryAccent("Supermercado"), "Recordatorios",
                        detail = "Avisos de corte y de pago", onClick = onNavigateToNotifications, last = true)
                }
                SolSettingsGroup("Seguridad y privacidad") {
                    SolSettingRow(SolIcons.Fingerprint, categoryAccent("Salud"), "Bloqueo de la app",
                        detail = "Pide huella, rostro o PIN al abrir", toggle = biometricEnabled,
                        onToggleChange = { enable ->
                            val availability = biometrics.canAuthenticate()
                            val activity = context as? FragmentActivity
                            when {
                                !enable -> scope.launch { preferencesRepository.setBiometricEnabled(false) }
                                availability !is BiometricAvailability.Available ->
                                    scope.launch { snackbar.showSnackbar(availability.getUserMessage()) }
                                activity != null -> biometrics.authenticate(
                                    activity, "Activar el bloqueo", "Confirma que eres tú",
                                    onSuccess = { scope.launch { preferencesRepository.setBiometricEnabled(true) } },
                                    onError = { code, message ->
                                        // Cancelar es una decisión, no un error que haya que explicar.
                                        if (code !in canceled) scope.launch { snackbar.showSnackbar(message) }
                                    },
                                    onFailed = {},
                                )
                            }
                        })
                    SolSettingRow(SolIcons.EyeOff, categoryAccent("Viajes"), "Ocultar montos", detail = "Muestra puntos en vez de cifras",
                        toggle = hideAmounts, onToggleChange = { scope.launch { preferencesRepository.setHideAmounts(it) } }, last = true)
                }
                SolSettingsGroup("Detección de compras") {
                    SolSettingRow(SolIcons.BellRinging, categoryAccent("Transporte"), "Leer avisos de compras",
                        detail = if (detection.lost) "Falta el permiso de Android. Tócalo para darlo."
                            else "Banco, Google Wallet y SMS. Tú confirmas cada compra.",
                        detailColor = if (detection.lost) SolanceDesign.warning else SolanceDesign.textDim, toggle = detection.enabled,
                        onToggleChange = { enable ->
                            when {
                                !enable -> detection.set(false)
                                detection.hasAccess -> detection.set(true)
                                else -> dialog = SettingsDialog.DETECTION_ACCESS
                            }
                        })
                    if (detection.lost && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) SolSettingRow(SolIcons.Info, categoryAccent("Salud"),
                        "¿Android no te deja activarlo?",
                        detail = "Si dice «Ajuste restringido», toca aquí, abre el menú ⋮ y elige «Permitir ajustes restringidos». Luego da el permiso.",
                        onClick = { if (!context.tryStart(detection.access.appInfo())) scope.launch { snackbar.showSnackbar("No se pudieron abrir los ajustes del teléfono") } })
                    SolSettingRow(SolIcons.Inbox, categoryAccent("Entretenimiento"), "Por revisar",
                        detail = "Compras detectadas sin confirmar", onClick = onNavigateToInbox)
                    SolSettingRow(SolIcons.Store, categoryAccent("Hogar"), "Comercios aprendidos",
                        detail = "Los nombres y categorías que corregiste", onClick = onNavigateToMerchants)
                    SolSettingRow(SolIcons.Bell, categoryAccent("Supermercado"), "Ver un aviso de ejemplo",
                        detail = "No guarda nada", onClick = viewModel::sendSampleNotice)
                    SolSettingRow(SolIcons.TestMessage, categoryAccent("Tecnología"), "Probar con un texto",
                        detail = "Pega un aviso y mira qué se entiende",
                        onClick = { dialog = SettingsDialog.DETECTION_TEST }, last = true)
                }
                SolSettingsGroup("Respaldo") {
                    SolSettingRow(SolIcons.Export, categoryAccent("Tecnología"), if (state.isExporting) "Exportando…" else "Exportar datos",
                        detail = if (lastBackup > 0) "Último respaldo: ${FormatUtils.formatDayMonthYear(lastBackup)}" else "Archivo cifrado con tu contraseña", onClick = { if (!state.isExporting) dialog = SettingsDialog.EXPORT })
                    SolSettingRow(SolIcons.Folder, categoryAccent("Hogar"), "Respaldo automático",
                        detail = when {
                            state.isSettingUpAuto -> "Guardando la primera copia…"
                            auto.folder == null -> "Una copia cifrada cada semana, en la carpeta que elijas"
                            auto.failed -> "No se pudo guardar. Apágalo y elige la carpeta otra vez."
                            else -> "Cada semana en ${AutoBackup.folderName(auto.folder.orEmpty())}. Se conservan ${AutoBackup.KEEP}."
                        },
                        toggle = auto.folder != null || state.isSettingUpAuto, enabled = !state.isSettingUpAuto, onToggleChange = { enable ->
                            if (!enable) viewModel.disableAuto()
                            else try {
                                pickFolder.launch(null)
                            } catch (_: ActivityNotFoundException) {
                                scope.launch { snackbar.showSnackbar("Tu teléfono no tiene una app para elegir carpetas") }
                            }
                        })
                    SolSettingRow(SolIcons.Import, categoryAccent("Deporte"), if (state.isImporting) "Importando…" else "Importar datos",
                        detail = "Reemplaza lo que hay en la app", onClick = {
                            if (!state.isImporting) try {
                                pickBackup.launch("*/*")
                            } catch (_: ActivityNotFoundException) {
                                scope.launch { snackbar.showSnackbar("Tu teléfono no tiene una app para elegir archivos") }
                            }
                        }, last = true)
                }
                SolSettingsGroup("Acerca de") {
                    SolSettingRow(SolIcons.Shield, categoryAccent("Salud"), "Política de privacidad", onClick = {
                        if (!context.tryStart(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL)))) {
                            scope.launch { snackbar.showSnackbar("No hay un navegador disponible") }
                        }
                    })
                    SolSettingRow(SolIcons.Info, categoryAccent("Transporte"), "Versión", value = BuildConfig.VERSION_NAME, last = true)
                }
                Box(Modifier.navigationBarsPadding().padding(bottom = SolanceDesign.tabBarSpace))
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = SolanceDesign.tabBarSpace))
    }

    val close = { dialog = null }
    // El respaldo elegido vive en el ViewModel: sobrevive a un giro o al bloqueo de la app.
    if (state.autoFolder != null) PasswordSheet("Protege tus copias", "Se usará para todas. La necesitarás para restaurarlas y no hay forma de recuperarla.",
        isNew = true, onConfirm = viewModel::enableAuto, onDismiss = viewModel::cancelAuto, action = "Activar")
    if (state.importUri != null && state.importPassword == null) {
        PasswordSheet("Abre tu respaldo", "Escribe la contraseña del archivo. Déjala vacía solo si es un respaldo JSON antiguo.",
            isNew = false, onConfirm = viewModel::setImportPassword, onDismiss = viewModel::cancelImport)
    }
    if (state.importUri != null && state.importPassword != null) ConfirmDialog(
        title = "¿Reemplazar tus datos?",
        message = "Se borrarán las tarjetas, compras y pagos que hay en la app, y también lo que esté por revisar. Se cargará lo del respaldo.",
        confirmLabel = "Reemplazar", destructive = true,
        onConfirm = viewModel::confirmImport, onDismiss = viewModel::cancelImport,
    )
    when (dialog) {
        SettingsDialog.EXPORT -> PasswordSheet("Protege tu respaldo", "La necesitarás para restaurarlo. No hay forma de recuperarla.",
            isNew = true, onConfirm = { dialog = null; viewModel.exportData(it) }, onDismiss = close)
        SettingsDialog.DETECTION_ACCESS -> ConfirmDialog(
            title = "Permite leer notificaciones",
            message = "Android te pedirá dar acceso a Solance. Los avisos se leen en tu teléfono y no salen de él. " +
                "Cada banco los redacta distinto: revisa monto, moneda y tarjeta antes de guardar.",
            confirmLabel = "Abrir permisos",
            onConfirm = {
                dialog = null
                // La decisión se guarda ya: al volver con el permiso no queda nada por hacer.
                detection.set(true)
                if (!context.tryStart(*detection.access.settings())) {
                    scope.launch { snackbar.showSnackbar("No se pudieron abrir los ajustes del teléfono") }
                }
            },
            onDismiss = close,
        )
        SettingsDialog.DETECTION_TEST -> DetectionTestSheet(close)
        null -> Unit
    }
}

/** La detección solo está activa si la persona la encendió y Android mantiene el permiso. */
private class Detection(val ready: Boolean, val wanted: Boolean, val hasAccess: Boolean, val access: NotificationAccess, val set: (Boolean) -> Unit) {
    val enabled get() = wanted && hasAccess
    val lost get() = wanted && !hasAccess
}

@Composable
private fun rememberDetection(preferences: UserPreferencesRepository): Detection {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val access = remember { NotificationAccess(context.applicationContext) }
    val wanted by preferences.bankNotificationsEnabled.collectAsStateWithLifecycle(null)
    var hasAccess by remember { mutableStateOf(access.granted()) }
    LifecycleResumeEffect(Unit) {
        hasAccess = access.granted()
        onPauseOrDispose { }
    }
    return Detection(wanted != null, wanted == true, hasAccess, access) { scope.launch { preferences.setBankNotificationsEnabled(it) } }
}

@Composable
private fun ProfileCard(name: String, email: String, onClick: () -> Unit) {
    SolSurface(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp).fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(LocalAccent.current), contentAlignment = Alignment.Center) {
                Text((name.firstOrNull() ?: 'S').uppercase(), color = SolanceDesign.onAccent, style = MaterialTheme.typography.headlineMedium)
            }
            Column(Modifier.weight(1f)) {
                Text(name.ifBlank { "Agrega tu nombre" }, color = SolanceDesign.text, style = MaterialTheme.typography.titleLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(email.ifBlank { "Tus datos personales" }, color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(SolIcons.Edit, "Editar perfil", Modifier.size(20.dp), tint = SolanceDesign.textDim)
        }
    }
}

@Composable
private fun PasswordSheet(title: String, message: String, isNew: Boolean, onConfirm: (String) -> Unit, onDismiss: () -> Unit,
    action: String = if (isNew) "Exportar" else "Continuar") {
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    SolSheet(title, onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(message, color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
            PasswordField("Contraseña", password, error.takeIf { !isNew || password.length < 8 }) { password = it; error = null }
            if (isNew) PasswordField("Repite la contraseña", repeat, error.takeIf { password.length >= 8 }) { repeat = it; error = null }
            BigButton(action, {
                error = when {
                    (isNew || password.isNotEmpty()) && password.length < 8 -> "Usa al menos 8 caracteres"
                    isNew && password != repeat -> "Las contraseñas no coinciden"
                    else -> null
                }
                if (error == null) onConfirm(password)
            }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun PasswordField(label: String, value: String, error: String?, onChange: (String) -> Unit) = OutlinedTextField(
    value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
    isError = error != null, supportingText = error?.let { { Text(it) } },
    visualTransformation = PasswordVisualTransformation(),
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
)

@Composable
private fun DetectionTestSheet(onDismiss: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var checked by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ParsedBankPurchase?>(null) }
    SolSheet("Probar con un texto", onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Pega el texto de un aviso de tu banco para ver qué entiende Solance. No se guarda nada.",
                color = SolanceDesign.textDim, style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(title, { title = it; checked = false }, Modifier.fillMaxWidth(), label = { Text("Título del aviso") }, singleLine = true)
            OutlinedTextField(body, { body = it; checked = false }, Modifier.fillMaxWidth(), label = { Text("Texto del aviso") }, minLines = 3, maxLines = 6)
            if (checked) {
                val purchase = result
                Text(
                    if (purchase == null) "No parece una compra. Revisa que el texto esté completo y que no sea un abono, rechazo o promoción."
                    else "${FormatUtils.formatCurrency(purchase.amount)} ${purchase.currencyCode} en ${purchase.merchant}\n" +
                        (purchase.cardLastDigits?.let { "Tarjeta terminada en $it" } ?: "Sin terminación: tendrás que elegir la tarjeta"),
                    color = if (purchase == null) SolanceDesign.warning else SolanceDesign.text, style = MaterialTheme.typography.titleSmall,
                )
            }
            BigButton("Probar", { result = BankPurchaseParser.parse(title, body) ?: BankPurchaseParser.parseWallet(title, body); checked = true },
                Modifier.fillMaxWidth(), enabled = body.isNotBlank())
        }
    }
}

private val canceled = setOf(BiometricPrompt.ERROR_USER_CANCELED, BiometricPrompt.ERROR_NEGATIVE_BUTTON, BiometricPrompt.ERROR_CANCELED)
