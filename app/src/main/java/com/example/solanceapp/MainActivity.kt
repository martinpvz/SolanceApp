package com.example.solanceapp

import com.example.solanceapp.ui.theme.SolanceDesign
import com.example.solanceapp.biometric.getUserMessage
import com.example.solanceapp.biometric.BiometricAvailability
import com.example.solanceapp.navigation.openLink
import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.navigation.compose.rememberNavController
import com.example.solanceapp.biometric.BiometricAuthManager
import com.example.solanceapp.data.preferences.ThemeMode
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.navigation.AppLink
import com.example.solanceapp.navigation.SolanceNavGraph
import com.example.solanceapp.ui.screens.BiometricLockScreen
import com.example.solanceapp.ui.screens.OnboardingScreen
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.LocalHideAmounts
import com.example.solanceapp.ui.components.LocalPeopleBook
import com.example.solanceapp.ui.components.PeopleBook
import com.example.solanceapp.data.model.FrequentPeople
import com.example.solanceapp.ui.theme.SolanceAppTheme
import com.example.solanceapp.ui.theme.accentColorFromName
import com.example.solanceapp.data.rates.DollarUpdater
import com.example.solanceapp.utils.tryStart
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var preferencesRepository: UserPreferencesRepository

    @Inject
    lateinit var dollar: DollarUpdater

    /** Destino pendiente de una notificación; se abre al pasar el bloqueo. */
    private var linkedRoute by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Tras girar la pantalla el intent sigue siendo el mismo: solo cuenta la primera vez.
        // Si aún espera a que se quite el bloqueo, se conserva.
        linkedRoute = if (savedInstanceState == null) intent.linkedRoute() else savedInstanceState.getString(PENDING_LINK)

        setContent {
            // Hasta conocer las preferencias se ve el fondo de la ventana, sin parpadeo de tema.
            val startup = rememberStartup(preferencesRepository, isSystemInDarkTheme()) ?: return@setContent
            val dark = startup.theme.isDark(isSystemInDarkTheme())
            LaunchedEffect(startup.biometrics) { hideFromRecents(startup.biometrics) }
            CompositionLocalProvider(
                LocalAccent provides accentColorFromName(startup.accent),
                LocalHideAmounts provides startup.hideAmounts,
                LocalPeopleBook provides rememberPeopleBook(preferencesRepository),
            ) {
                SolanceAppTheme(dark) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        SolanceApp(startup, preferencesRepository, this@MainActivity, linkedRoute) { linkedRoute = null }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        dollar.check()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(PENDING_LINK, linkedRoute)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.linkedRoute()?.let { linkedRoute = it }
    }

    /** Con el bloqueo activo, la vista de apps recientes no debe mostrar saldos. */
    private fun hideFromRecents(hide: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(!hide)
        else if (hide) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    /** Al volver desde Recientes, Android reenvía el intent viejo: ese destino ya se visitó. */
    private fun Intent.linkedRoute(): String? =
        if (flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) null else AppLink.routeOf(this)

    private companion object { const val PENDING_LINK = "pending_link" }
}

data class StartupPreferences(
    val theme: ThemeMode,
    val accent: String,
    val hideAmounts: Boolean,
    val biometrics: Boolean,
    val onboardingSeen: Boolean,
)

private fun ThemeMode.isDark(systemDark: Boolean) = when (this) {
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
    ThemeMode.SYSTEM -> systemDark
}

@Composable
private fun rememberPeopleBook(preferences: UserPreferencesRepository): PeopleBook {
    val people by preferences.frequentPeopleFlow.collectAsStateWithLifecycle(FrequentPeople())
    val scope = rememberCoroutineScope()
    return remember(people) { PeopleBook(people) { edit -> scope.launch { preferences.updateFrequentPeople(edit) } } }
}

@Composable
private fun rememberStartup(preferences: UserPreferencesRepository, systemDark: Boolean): StartupPreferences? {
    val startup by produceState<StartupPreferences?>(null, preferences, systemDark) {
        val flow: Flow<StartupPreferences> = combine(
            preferences.themeModeFlow, preferences.accentColorFlow, preferences.hideAmountsFlow,
            preferences.biometricEnabledFlow, preferences.onboardingSeenFlow, ::StartupPreferences,
        )
        flow.collect {
            // Los colores cambian aquí y no mientras se dibuja: así todo cambia en el mismo cuadro.
            SolanceDesign.use(it.theme.isDark(systemDark))
            value = it
        }
    }
    return startup
}

private enum class Gate { LOCKED, ONBOARDING, OPEN }

@Composable
fun SolanceApp(
    startup: StartupPreferences,
    preferencesRepository: UserPreferencesRepository,
    activity: FragmentActivity,
    linkedRoute: String?,
    onLinkOpened: () -> Unit,
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    // Sobrevive a un giro de pantalla. Al salir de la app se guarda ya bloqueada (ver onStop).
    var unlocked by rememberSaveable { mutableStateOf(!startup.biometrics) }
    // Con el bloqueo apagado siempre se está dentro: encenderlo después no expulsa a nadie.
    LaunchedEffect(startup.biometrics) { if (!startup.biometrics) unlocked = true }
    var prompted by rememberSaveable { mutableStateOf(false) }
    var authenticating by rememberSaveable { mutableStateOf(false) }
    // La pregunta quedó abierta cuando Android cerró o recreó la pantalla: su respuesta ya no llega aquí, así que se repite.
    // Va antes que el efecto que pregunta al reanudar: los dos corren en este orden.
    DisposableEffect(Unit) {
        if (authenticating) { authenticating = false; prompted = false }
        onDispose { }
    }
    var noScreenLock by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val biometrics = remember { BiometricAuthManager(activity) }
    val locked = startup.biometrics && !unlocked

    fun authenticate() {
        prompted = true
        error = null
        val availability = biometrics.canAuthenticate()
        noScreenLock = availability is BiometricAvailability.NoneEnrolled || activity.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == false
        if (noScreenLock) {
            // Sin huella ni PIN no hay con qué comprobar quién es: se pide poner uno.
            error = "Tu teléfono ya no tiene bloqueo de pantalla. Actívalo para abrir Solance."
            return
        }
        // «Desconocido» puede funcionar: solo se sabe preguntando.
        if (availability !is BiometricAvailability.Available && availability !is BiometricAvailability.Unknown) {
            error = availability.getUserMessage()
            return
        }
        authenticating = true
        biometrics.authenticate(
            activity = activity,
            title = "Desbloquear Solance",
            subtitle = "Confirma que eres tú",
            onSuccess = { authenticating = false; unlocked = true; error = null },
            onError = { code, message ->
                authenticating = false
                // Lo canceló Android (por ejemplo, al salir de la app): se vuelve a pedir al regresar.
                if (code == BiometricPrompt.ERROR_CANCELED) prompted = false
                val canceled = code == BiometricPrompt.ERROR_USER_CANCELED ||
                    code == BiometricPrompt.ERROR_NEGATIVE_BUTTON || code == BiometricPrompt.ERROR_CANCELED
                error = if (canceled) null else message
            },
            onFailed = { error = "No te reconocimos. Intenta de nuevo." },
        )
    }

    // Se bloquea al dejar de verse, no cuando un diálogo del sistema pausa la app.
    LifecycleStartEffect(startup.biometrics) {
        onStopOrDispose {
            if (activity.isChangingConfigurations) {
                // Una pregunta abierta se repite al recrear la pantalla; una que se canceló, no.
            } else if (startup.biometrics) {
                unlocked = false
                // Pedir el PIN también detiene la app en Android 9 y 10: esa pregunta sigue abierta.
                if (!authenticating) prompted = false
            }
        }
    }
    LifecycleResumeEffect(locked) {
        // Se leen los estados del momento: el resultado del PIN llega justo antes de reanudar.
        if (startup.biometrics && !unlocked && !prompted) authenticate()
        onPauseOrDispose { }
    }

    val gate = when {
        locked -> Gate.LOCKED
        !startup.onboardingSeen -> Gate.ONBOARDING
        else -> Gate.OPEN
    }
    LaunchedEffect(linkedRoute, gate) {
        if (linkedRoute != null && gate == Gate.OPEN) {
            navController.openLink(linkedRoute)
            onLinkOpened()
        }
    }

    // Al bloquear, lo que había (con sus ventanas y diálogos) se quita del todo, pero se recuerda:
    // así vuelve igual al desbloquear y no se pierde el archivo que se estaba eligiendo.
    val saved = rememberSaveableStateHolder()
    AnimatedContent(gate, transitionSpec = {
        // Sin fundido al bloquear: durante la animación se seguirían viendo los saldos.
        if (targetState == Gate.LOCKED) EnterTransition.None togetherWith ExitTransition.None else fadeIn() togetherWith fadeOut()
    }, label = "gate") { current ->
        when (current) {
            Gate.LOCKED -> BiometricLockScreen(
                onAuthenticate = {
                    if (noScreenLock) activity.tryStart(Intent(Settings.ACTION_SECURITY_SETTINGS), Intent(Settings.ACTION_SETTINGS))
                    // Al volver de Ajustes se pregunta solo.
                    else authenticate()
                }, error, if (noScreenLock) "Abrir ajustes del teléfono" else "Desbloquear", canUnlock = !noScreenLock,
            )
            Gate.ONBOARDING -> OnboardingScreen { scope.launch { preferencesRepository.setOnboardingSeen(true) } }
            Gate.OPEN -> saved.SaveableStateProvider("app") {
                // Se deja de dibujar en cuanto se bloquea, sin esperar a la siguiente composición.
                Box(Modifier.drawWithContent { if (!startup.biometrics || unlocked) drawContent() }) {
                    SolanceNavGraph(navController, preferencesRepository)
                }
            }
        }
    }
}
