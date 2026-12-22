package com.example.solanceapp

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.navigation.compose.rememberNavController
import com.example.solanceapp.biometric.BiometricAuthManager
import com.example.solanceapp.data.model.DetectedTransaction
import com.example.solanceapp.data.preferences.ThemeMode
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.navigation.Screen
import com.example.solanceapp.navigation.SolanceNavGraph
import com.example.solanceapp.ui.screens.BiometricLockScreen
import com.example.solanceapp.ui.screens.OnboardingScreen
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.LocalHideAmounts
import com.example.solanceapp.ui.theme.SolanceAppTheme
import com.example.solanceapp.ui.theme.accentColorFromName
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var preferencesRepository: UserPreferencesRepository

    private var detectedTransaction by mutableStateOf<DetectedTransaction?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Tras girar la pantalla el intent sigue siendo el mismo: solo cuenta la primera vez.
        if (savedInstanceState == null) detectedTransaction = intent.detectedTransaction()

        setContent {
            // Hasta conocer las preferencias se ve el fondo de la ventana, sin parpadeo de tema.
            val startup = rememberStartup(preferencesRepository) ?: return@setContent
            val dark = when (startup.theme) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            LaunchedEffect(startup.biometrics) { hideFromRecents(startup.biometrics) }
            CompositionLocalProvider(
                LocalAccent provides accentColorFromName(startup.accent),
                LocalHideAmounts provides startup.hideAmounts,
            ) {
                SolanceAppTheme(dark) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        SolanceApp(startup, preferencesRepository, this@MainActivity, detectedTransaction) { detectedTransaction = null }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.detectedTransaction()?.let { detectedTransaction = it }
    }

    /** Con el bloqueo activo, la vista de apps recientes no debe mostrar saldos. */
    private fun hideFromRecents(hide: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(!hide)
        else if (hide) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    private fun Intent.detectedTransaction(): DetectedTransaction? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableExtra("DETECTED_TRANSACTION", DetectedTransaction::class.java)
        } else {
            @Suppress("DEPRECATION")
            getParcelableExtra("DETECTED_TRANSACTION")
        }
    } catch (error: RuntimeException) {
        Log.e("MainActivity", "No se pudo leer la compra detectada", error)
        null
    }
}

class StartupPreferences(
    val theme: ThemeMode,
    val accent: String,
    val hideAmounts: Boolean,
    val biometrics: Boolean,
    val onboardingSeen: Boolean,
)

@Composable
private fun rememberStartup(preferences: UserPreferencesRepository): StartupPreferences? {
    val startup by produceState<StartupPreferences?>(null, preferences) {
        val flow: Flow<StartupPreferences> = combine(
            preferences.themeModeFlow, preferences.accentColorFlow, preferences.hideAmountsFlow,
            preferences.biometricEnabledFlow, preferences.onboardingSeenFlow, ::StartupPreferences,
        )
        flow.collect { value = it }
    }
    return startup
}

private enum class Gate { LOCKED, ONBOARDING, OPEN }

@Composable
fun SolanceApp(
    startup: StartupPreferences,
    preferencesRepository: UserPreferencesRepository,
    activity: FragmentActivity,
    detectedTransaction: DetectedTransaction?,
    onDetectedTransactionConsumed: () -> Unit,
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    // Sobrevive a un giro de pantalla. Al salir de la app se guarda ya bloqueada (ver onStop).
    var unlocked by rememberSaveable { mutableStateOf(!startup.biometrics) }
    // Con el bloqueo apagado siempre se está dentro: encenderlo después no expulsa a nadie.
    LaunchedEffect(startup.biometrics) { if (!startup.biometrics) unlocked = true }
    var prompted by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val biometrics = remember { BiometricAuthManager(activity) }
    val locked = startup.biometrics && !unlocked

    val authenticate = {
        prompted = true
        error = null
        biometrics.authenticate(
            activity = activity,
            title = "Desbloquear Solance",
            subtitle = "Confirma que eres tú",
            negativeButtonText = "Cancelar",
            onSuccess = { unlocked = true; error = null },
            onError = { code, message ->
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
            if (startup.biometrics && !activity.isChangingConfigurations) { unlocked = false; prompted = false }
        }
    }
    LifecycleResumeEffect(locked) {
        if (locked && !prompted) authenticate()
        onPauseOrDispose { }
    }

    val gate = when {
        locked -> Gate.LOCKED
        !startup.onboardingSeen -> Gate.ONBOARDING
        else -> Gate.OPEN
    }
    LaunchedEffect(detectedTransaction, gate) {
        if (detectedTransaction != null && gate == Gate.OPEN) {
            navController.navigate(Screen.AddTransactionFromHome.route) { launchSingleTop = true }
        }
    }

    AnimatedContent(gate, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "gate") { current ->
        when (current) {
            Gate.LOCKED -> BiometricLockScreen(authenticate, error)
            Gate.ONBOARDING -> OnboardingScreen { scope.launch { preferencesRepository.setOnboardingSeen(true) } }
            Gate.OPEN -> SolanceNavGraph(navController, preferencesRepository, detectedTransaction, onDetectedTransactionConsumed)
        }
    }
}
