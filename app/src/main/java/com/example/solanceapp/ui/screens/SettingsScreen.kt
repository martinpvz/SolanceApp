package com.example.solanceapp.ui.screens

import com.example.solanceapp.ui.components.TileTitle
import com.example.solanceapp.ui.components.CardTone
import com.example.solanceapp.ui.components.SectionTitle
import com.example.solanceapp.ui.components.SolField
import com.example.solanceapp.ui.components.SolToggle
import com.example.solanceapp.ui.components.SunFace
import com.example.solanceapp.ui.components.SunMood
import com.example.solanceapp.ui.components.Tile
import com.example.solanceapp.ui.components.TileRow
import com.example.solanceapp.ui.components.TileShape
import com.example.solanceapp.ui.components.ToneTile
import com.example.solanceapp.ui.components.litTone
import com.example.solanceapp.ui.components.screenTone
import com.example.solanceapp.ui.components.toneInk
import com.example.solanceapp.ui.theme.SolLilac
import com.example.solanceapp.ui.theme.SolMint
import com.example.solanceapp.ui.theme.SolMotion
import com.example.solanceapp.ui.theme.SolOrange
import com.example.solanceapp.ui.theme.SolPink
import com.example.solanceapp.ui.theme.SolSky
import com.example.solanceapp.ui.theme.SolSun
import com.example.solanceapp.ui.theme.solBrand
import com.example.solanceapp.ui.theme.SolLime
import com.example.solanceapp.ui.components.tick
import com.example.solanceapp.ui.components.TextLink
import com.example.solanceapp.ui.theme.springTap
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import android.os.Build
import android.content.ActivityNotFoundException
import androidx.biometric.BiometricPrompt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.solanceapp.data.export.AutoBackup
import com.example.solanceapp.data.preferences.AutoBackupSettings
import com.example.solanceapp.ui.components.SolIcons
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.example.solanceapp.ui.components.SolSheet
import com.example.solanceapp.ui.components.SolTopBar
import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.ui.theme.screenInsets
import com.example.solanceapp.utils.BankPurchaseParser
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.NotificationAccess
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
            if (themeMode != null && hideAmounts != null && biometricEnabled != null && detection.ready) Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val half = Modifier.fillMaxHeight()
                val profile = state.userProfile
                ProfileTile(
                    listOfNotNull(profile?.nombre, profile?.apellidos).filter { it.isNotBlank() }.joinToString(" "),
                    profile?.email.orEmpty(), onNavigateToProfile,
                )
                TileRow {
                    NavTile(SolIcons.Subscription, "Suscripciones", "Cargos que se repiten", SolLilac, half.weight(1f), onNavigateToSubscriptions)
                    NavTile(SolIcons.Budget, "Presupuestos", "Topes por categoría", SolMint, half.weight(1f), onNavigateToBudgets)
                }
                NavTile(SolIcons.Calendar, "Próximos meses", "Lo que ya debes y un simulador a meses", SolSky, Modifier.fillMaxWidth(), onNavigateToFuture)
                TileRow {
                    NavTile(SolIcons.Palette, "Tema y color", when (themeMode) {
                        ThemeMode.LIGHT -> "Claro"
                        ThemeMode.DARK -> "Oscuro"
                        else -> "Automático"
                    }, SolPink, half.weight(1f), onNavigateToTheme)
                    NavTile(SolIcons.Bell, "Recordatorios", "Avisos de corte y de pago", SolSun, half.weight(1f), onNavigateToNotifications)
                }

                GroupTitle("Seguridad y privacidad")
                TileRow {
                    SwitchTile(SolIcons.Fingerprint, "Bloqueo de la app", "Pide huella, rostro o PIN al abrir", biometricEnabled == true, SolLime, half.weight(1f)) { enable ->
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
                    }
                    SwitchTile(SolIcons.EyeOff, "Ocultar montos", "Muestra puntos en vez de cifras", hideAmounts == true, SolLime, half.weight(1f)) {
                        scope.launch { preferencesRepository.setHideAmounts(it) }
                    }
                }

                GroupTitle("Detección de compras")
                SwitchTile(SolIcons.BellRinging, "Leer avisos de compras",
                    if (detection.lost) "Falta el permiso de Android. Tócalo para darlo." else "Banco, Google Wallet y SMS. Tú confirmas cada compra.",
                    detection.enabled, SolLime, Modifier.fillMaxWidth(), alert = detection.lost) { enable ->
                    when {
                        !enable -> detection.set(false)
                        detection.hasAccess -> detection.set(true)
                        else -> dialog = SettingsDialog.DETECTION_ACCESS
                    }
                }
                if (detection.lost && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) NavTile(SolIcons.Info, "¿Android no te deja activarlo?",
                    "Si dice «Ajuste restringido», toca aquí, abre el menú ⋮ y elige «Permitir ajustes restringidos». Luego da el permiso.", null, Modifier.fillMaxWidth()) {
                    if (!context.tryStart(detection.access.appInfo())) scope.launch { snackbar.showSnackbar("No se pudieron abrir los ajustes del teléfono") }
                }
                TileRow {
                    NavTile(SolIcons.Inbox, "Por revisar", "Compras detectadas sin confirmar", SolSun, half.weight(1f), onNavigateToInbox)
                    NavTile(SolIcons.Store, "Comercios aprendidos", "Los nombres que corregiste", SolMint, half.weight(1f), onNavigateToMerchants)
                }
                TileRow {
                    NavTile(SolIcons.Bell, "Ver un aviso de ejemplo", "No guarda nada", null, half.weight(1f), viewModel::sendSampleNotice)
                    NavTile(SolIcons.TestMessage, "Probar con un texto", "Pega un aviso y mira qué se entiende", null, half.weight(1f)) { dialog = SettingsDialog.DETECTION_TEST }
                }

                GroupTitle("Respaldo")
                SwitchTile(SolIcons.Folder, "Respaldo automático",
                    when {
                        state.isSettingUpAuto -> "Guardando la primera copia…"
                        auto.folder == null -> "Una copia cifrada cada semana, en la carpeta que elijas"
                        auto.failed -> "No se pudo guardar. Apágalo y elige la carpeta otra vez."
                        else -> "Cada semana en ${AutoBackup.folderName(auto.folder.orEmpty())}. Se conservan ${AutoBackup.KEEP}."
                    },
                    auto.folder != null || state.isSettingUpAuto, SolLime, Modifier.fillMaxWidth(), enabled = !state.isSettingUpAuto, alert = auto.failed && auto.folder != null) { enable ->
                    if (!enable) viewModel.disableAuto()
                    else try {
                        pickFolder.launch(null)
                    } catch (_: ActivityNotFoundException) {
                        scope.launch { snackbar.showSnackbar("Tu teléfono no tiene una app para elegir carpetas") }
                    }
                }
                TileRow {
                    NavTile(SolIcons.Export, if (state.isExporting) "Exportando…" else "Exportar datos",
                        if (lastBackup > 0) "Último respaldo: ${FormatUtils.formatDayMonthYear(lastBackup)}" else "Archivo cifrado con tu contraseña", SolSky, half.weight(1f)) {
                        if (!state.isExporting) dialog = SettingsDialog.EXPORT
                    }
                    NavTile(SolIcons.Import, if (state.isImporting) "Importando…" else "Importar datos", "Reemplaza lo que hay en la app", SolOrange, half.weight(1f)) {
                        if (!state.isImporting) try {
                            pickBackup.launch("*/*")
                        } catch (_: ActivityNotFoundException) {
                            scope.launch { snackbar.showSnackbar("Tu teléfono no tiene una app para elegir archivos") }
                        }
                    }
                }

                TextLink("Política de privacidad", {
                    if (!context.tryStart(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL)))) scope.launch { snackbar.showSnackbar("No hay un navegador disponible") }
                }, Modifier.padding(top = 14.dp).align(Alignment.CenterHorizontally))
                Text("Solance ${BuildConfig.VERSION_NAME}", Modifier.align(Alignment.CenterHorizontally).padding(bottom = 16.dp), color = SolanceDesign.textDim, style = MaterialTheme.typography.titleSmall)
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
private fun GroupTitle(text: String) = SectionTitle(text, Modifier.padding(horizontal = 10.dp).padding(top = 20.dp))

/** El nombre en grande sobre el color de la marca, con el sol asomado. */
@Composable
private fun ProfileTile(name: String, email: String, onClick: () -> Unit) {
    val field = if (SolanceDesign.isDark) SolanceDesign.surface else solBrand.field
    Box(Modifier.fillMaxWidth().springTap(onClickLabel = "Editar perfil", onClick = onClick).clip(TileShape).background(field).height(184.dp)) {
        SunFace(SunMood.UP, Modifier.align(Alignment.BottomEnd).requiredSize(176.dp).graphicsLayer { translationX = 34.dp.toPx(); translationY = 38.dp.toPx(); rotationZ = -10f })
        Column(Modifier.fillMaxHeight().padding(22.dp).fillMaxWidth(.6f), verticalArrangement = Arrangement.SpaceBetween) {
            Text(name.ifBlank { "Agrega tu nombre" }, color = solBrand.pop, style = MaterialTheme.typography.displaySmall.copy(fontSize = 50.sp, lineHeight = 49.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(email.ifBlank { "Tus datos personales" }, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Mosaico neutro: para lo que se usa de vez en cuando. */
@Composable
private fun plainTone() = CardTone(SolanceDesign.surface, SolanceDesign.text)

/** Mosaico que lleva a otra pantalla. Sin [color] queda neutro. */
@Composable
private fun NavTile(icon: ImageVector, title: String, detail: String, color: Color?, modifier: Modifier, onClick: () -> Unit) =
    ToneTile(if (color != null) screenTone(color) else plainTone(), modifier, onClick) {
        Icon(icon, null, Modifier.size(36.dp), tint = toneInk)
        Column(Modifier.padding(top = 22.dp)) {
            TileTitle(title)
            Text(detail, Modifier.padding(top = 2.dp), color = toneInk, style = MaterialTheme.typography.bodySmall)
        }
    }

/** Interruptor grande: el mosaico completo se enciende. Con [alert] pide atención aunque esté apagado. */
@Composable
private fun SwitchTile(icon: ImageVector, title: String, detail: String, on: Boolean, color: Color, modifier: Modifier, enabled: Boolean = true, alert: Boolean = false, onChange: (Boolean) -> Unit) {
    val target = if (alert) litTone(SolOrange) else if (on) litTone(color) else plainTone()
    val fill by animateColorAsState(target.fill, tween(SolMotion.MEDIUM), label = "switchFill")
    val ink by animateColorAsState(target.ink, tween(SolMotion.MEDIUM), label = "switchInk")
    val haptics = LocalHapticFeedback.current
    ToneTile(CardTone(fill, ink), modifier.clip(TileShape).toggleable(on, enabled, Role.Switch) { haptics.tick(); onChange(it) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(36.dp), tint = toneInk)
            Box(Modifier.weight(1f))
            SolToggle(on)
        }
        Column(Modifier.padding(top = 22.dp)) {
            TileTitle(title)
            Text(detail, Modifier.padding(top = 2.dp), color = toneInk, style = MaterialTheme.typography.bodySmall)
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
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(message, Modifier.padding(bottom = 8.dp), color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall)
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
private fun PasswordField(label: String, value: String, error: String?, onChange: (String) -> Unit) =
    SolField(value, onChange, label, icon = SolIcons.Lock, error = error, keyboardType = KeyboardType.Password, visualTransformation = PasswordVisualTransformation())

@Composable
private fun DetectionTestSheet(onDismiss: () -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    var checked by rememberSaveable { mutableStateOf(false) }
    // Cambiar el texto quita el resultado, así que siempre corresponde a lo que se ve.
    val result = remember(checked) { if (checked) BankPurchaseParser.parse(title, body) ?: BankPurchaseParser.parseWallet(title, body) else null }
    SolSheet("Probar con un texto", onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Pega el texto de un aviso de tu banco para ver qué entiende Solance. No se guarda nada.",
                Modifier.padding(bottom = 8.dp), color = SolanceDesign.text, style = MaterialTheme.typography.titleSmall)
            SolField(title, { title = it; checked = false }, "Título del aviso", icon = SolIcons.Bell)
            SolField(body, { body = it; checked = false }, "Texto del aviso", icon = SolIcons.TestMessage, minLines = 3, imeAction = ImeAction.Default)
            if (checked) {
                val purchase = result
                Tile(if (purchase == null) SolOrange else SolMint, Modifier.fillMaxWidth(), lit = true) {
                    if (purchase == null) Text("No parece una compra. Revisa que el texto esté completo y que no sea un abono, rechazo o promoción.", color = toneInk, style = MaterialTheme.typography.titleMedium)
                    else {
                        Text(purchase.merchant, color = toneInk, style = MaterialTheme.typography.headlineSmall)
                        Text("${FormatUtils.formatCurrency(purchase.amount)} ${purchase.currencyCode}", color = toneInk, style = MaterialTheme.typography.displaySmall)
                        Text(purchase.cardLastDigits?.let { "Tarjeta terminada en $it" } ?: "Sin terminación: tendrás que elegir la tarjeta", color = toneInk, style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
            BigButton("Probar", { checked = true },
                Modifier.fillMaxWidth(), enabled = body.isNotBlank())
        }
    }
}

private val canceled = setOf(BiometricPrompt.ERROR_USER_CANCELED, BiometricPrompt.ERROR_NEGATIVE_BUTTON, BiometricPrompt.ERROR_CANCELED)
