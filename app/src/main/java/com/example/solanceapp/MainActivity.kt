package com.example.solanceapp

import android.os.Bundle
import android.util.Log
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import com.example.solanceapp.ui.screens.OnboardingScreen
import com.example.solanceapp.biometric.BiometricAuthManager
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.navigation.Screen
import com.example.solanceapp.ui.components.LoadingIndicator
import com.example.solanceapp.ui.screens.*
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.SolanceAppTheme
import com.example.solanceapp.ui.theme.accentColorFromName
import com.example.solanceapp.viewmodel.*
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    
    @Inject
    lateinit var preferencesRepository: UserPreferencesRepository
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val themeMode by preferencesRepository.themeModeFlow.collectAsState(
                initial = com.example.solanceapp.data.preferences.ThemeMode.SYSTEM
            )
            val accentName by preferencesRepository.accentColorFlow.collectAsState(initial = "LIME")
            val accentColor = accentColorFromName(accentName)

            CompositionLocalProvider(LocalAccent provides accentColor) {
                SolanceAppTheme(
                    darkTheme = when (themeMode) {
                        com.example.solanceapp.data.preferences.ThemeMode.LIGHT -> false
                        com.example.solanceapp.data.preferences.ThemeMode.DARK -> true
                        com.example.solanceapp.data.preferences.ThemeMode.SYSTEM ->
                            isSystemInDarkTheme()
                    }
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        SolanceApp(
                            preferencesRepository = preferencesRepository,
                            activity = this@MainActivity
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SolanceApp(
    preferencesRepository: UserPreferencesRepository,
    activity: FragmentActivity
) {
    val navController = rememberNavController()
    
    // Manejar intent de transacción detectada
    var detectedTransaction by remember {
        mutableStateOf(
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                activity.intent?.getParcelableExtra("DETECTED_TRANSACTION", com.example.solanceapp.data.model.DetectedTransaction::class.java)
            } else {
                @Suppress("DEPRECATION")
                activity.intent?.getParcelableExtra<com.example.solanceapp.data.model.DetectedTransaction>("DETECTED_TRANSACTION")
            }
        } catch (e: Exception) {
            Log.e("MainActivity", "Error getting detected transaction", e)
            null
        }
        )
    }
    
    // Biometric authentication state
    var isAuthenticated by remember { mutableStateOf(false) }
    var authenticationError by remember { mutableStateOf<String?>(null) }
    val isBiometricEnabled by produceState<Boolean?>(
        initialValue = null,
        key1 = preferencesRepository,
    ) {
        preferencesRepository.biometricEnabledFlow.collect { value = it }
    }
    
    val biometricManager = remember { BiometricAuthManager(activity) }
    val scope = rememberCoroutineScope()
    
    // Function to authenticate (defined first so it can be used in lifecycle callbacks)
    val authenticate = remember {
        {
            biometricManager.authenticate(
                activity = activity,
                title = "Autenticación requerida",
                subtitle = "Verifica tu identidad para acceder a SolanceApp",
                negativeButtonText = "Cancelar",
                onSuccess = {
                    isAuthenticated = true
                    authenticationError = null
                },
                onError = { errorCode, errorMessage ->
                    if (errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        errorCode == BiometricPrompt.ERROR_CANCELED) {
                        authenticationError = "Autenticación cancelada"
                    } else {
                        authenticationError = errorMessage
                    }
                },
                onFailed = {
                    authenticationError = "Autenticación fallida. Intenta de nuevo"
                }
            )
        }
    }
    
    // Lifecycle observer to detect when app comes from background
    DisposableEffect(isBiometricEnabled) {
        val observer = object : DefaultLifecycleObserver {
            override fun onPause(owner: LifecycleOwner) {
                super.onPause(owner)
                // When app goes to background and biometric is enabled, require auth next time
                if (isBiometricEnabled == true) {
                    isAuthenticated = false
                    authenticationError = null
                }
            }
            
            override fun onResume(owner: LifecycleOwner) {
                super.onResume(owner)
                // When app comes to foreground and biometric is enabled, trigger authentication
                if (isBiometricEnabled == true && !isAuthenticated) {
                    scope.launch {
                        delay(100)
                        authenticate()
                    }
                }
            }
        }
        
        activity.lifecycle.addObserver(observer)
        
        onDispose {
            activity.lifecycle.removeObserver(observer)
        }
    }
    
    // Initial authentication when biometric is first enabled
    LaunchedEffect(isBiometricEnabled) {
        if (isBiometricEnabled == true && !isAuthenticated) {
            delay(100) // Pequeño delay para la UI
            authenticate()
        } else if (isBiometricEnabled == false) {
            isAuthenticated = true
        }
    }
    
    // Onboarding gate — show first time only
    val onboardingSeen by produceState<Boolean?>(
        initialValue = null,
        key1 = preferencesRepository,
    ) {
        preferencesRepository.onboardingSeenFlow.collect { value = it }
    }

    // Navegar solo cuando la pantalla de destino ya puede mostrarse. Sin biometría
    // habilitada no se exige que isAuthenticated cambie a true.
    LaunchedEffect(detectedTransaction, isAuthenticated, isBiometricEnabled, onboardingSeen) {
        if (detectedTransaction != null && onboardingSeen == true &&
            (isBiometricEnabled == false || isAuthenticated)
        ) {
            navController.navigate(Screen.AddTransactionFromHome.route)
        }
    }

    // No se muestra información financiera hasta cargar los controles de acceso.
    if (isBiometricEnabled == null || onboardingSeen == null) {
        LoadingIndicator()
    } else if (isBiometricEnabled == true && !isAuthenticated) {
        BiometricLockScreen(
            onAuthenticate = authenticate,
            errorMessage = authenticationError
        )
    } else if (onboardingSeen == false) {
        OnboardingScreen(
            onFinish = {
                scope.launch { preferencesRepository.setOnboardingSeen(true) }
            }
        )
    } else {
        NavigationGraph(
            navController = navController,
            preferencesRepository = preferencesRepository,
            detectedTransaction = detectedTransaction,
            onDetectedTransactionConsumed = {
                activity.intent?.removeExtra("DETECTED_TRANSACTION")
                detectedTransaction = null
            },
        )
    }
}

@Composable
private fun NavigationGraph(
    navController: NavHostController,
    preferencesRepository: UserPreferencesRepository,
    detectedTransaction: com.example.solanceapp.data.model.DetectedTransaction?,
    onDetectedTransactionConsumed: () -> Unit,
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Home.route
    ) {
        composable(Screen.Home.route) {
            val viewModel: CardsViewModel = hiltViewModel()
            HomeScreen(
                viewModel = viewModel,
                onCardClick = { cardId ->
                    navController.navigate(Screen.CardDetail.createRoute(cardId))
                },
                onAddCardClick = {
                    navController.navigate(Screen.AddCard.route)
                },
                onAddTransactionClick = {
                    navController.navigate(Screen.AddTransactionFromHome.route)
                },
                onAddPaymentClick = { cardId ->
                    navController.navigate(Screen.AddPayment.createRoute(cardId))
                },
                onNavigateToSettings = {
                    navController.navigate(Screen.Settings.route)
                },
                onNavigateToAllTransactions = { autoFocus ->
                    navController.navigate(Screen.AllTransactions.createRoute(autoFocus))
                },
                onViewTransactionDetail = { cardId, txId ->
                    navController.navigate(Screen.TransactionDetail.createRoute(cardId, txId))
                }
            )
        }

        composable(
            route = Screen.AllTransactions.route,
            arguments = listOf(navArgument("autoFocus") {
                type = NavType.BoolType
                defaultValue = false
            })
        ) { backStackEntry ->
            val autoFocus = backStackEntry.arguments?.getBoolean("autoFocus") ?: false
            val viewModel: AllTransactionsViewModel = hiltViewModel()
            AllTransactionsScreen(
                viewModel = viewModel,
                autoFocusSearch = autoFocus,
                onNavigateBack = { navController.popBackStack() },
                onViewTransactionDetail = { cardId, transactionId ->
                    navController.navigate(Screen.TransactionDetail.createRoute(cardId, transactionId))
                }
            )
        }
        
        composable(Screen.AddCard.route) {
            val viewModel: AddEditCardViewModel = hiltViewModel()
            AddEditCardScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                isEdit = false
            )
        }
        
        composable(Screen.AddTransactionFromHome.route) {
            val viewModel: AddTransactionViewModel = hiltViewModel()
            
            // Pre-llenar datos si hay una transacción detectada
            LaunchedEffect(detectedTransaction) {
                detectedTransaction?.let { detected ->
                    viewModel.prefillFromDetectedTransaction(
                        amount = detected.amount,
                        description = detected.description,
                        cardLastDigits = detected.cardLastDigits,
                        bankName = detected.bankName,
                        timestamp = detected.timestamp,
                        currencyCode = detected.currencyCode,
                    )
                    onDetectedTransactionConsumed()
                }
            }
            
            AddTransactionScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                isEdit = false
            )
        }
        
        composable(
            route = Screen.EditCard.route,
            arguments = listOf(navArgument("cardId") { type = NavType.LongType })
        ) {
            val viewModel: AddEditCardViewModel = hiltViewModel()
            AddEditCardScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                isEdit = true
            )
        }
        
        composable(
            route = Screen.CardDetail.route,
            arguments = listOf(navArgument("cardId") { type = NavType.LongType })
        ) {
            val viewModel: CardDetailViewModel = hiltViewModel()
            CardDetailScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onAddTransaction = { cardId ->
                    navController.navigate(Screen.AddTransaction.createRoute(cardId))
                },
                onAddPayment = { cardId ->
                    navController.navigate(Screen.AddPayment.createRoute(cardId))
                },
                onViewPayments = { cardId, start, end ->
                    navController.navigate(Screen.PaymentHistory.createRoute(cardId, start, end))
                },
                onEditCard = { cardId ->
                    navController.navigate(Screen.EditCard.createRoute(cardId))
                },
                onViewTransactionDetail = { cardId, transactionId ->
                    navController.navigate(Screen.TransactionDetail.createRoute(cardId, transactionId))
                }
            )
        }
        
        composable(
            route = Screen.AddTransaction.route,
            arguments = listOf(navArgument("cardId") { type = NavType.LongType })
        ) {
            val viewModel: AddTransactionViewModel = hiltViewModel()
            AddTransactionScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                isEdit = false
            )
        }
        
        composable(
            route = Screen.EditTransaction.route,
            arguments = listOf(
                navArgument("cardId") { type = NavType.LongType },
                navArgument("transactionId") { type = NavType.LongType }
            )
        ) {
            val viewModel: AddTransactionViewModel = hiltViewModel()
            AddTransactionScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                isEdit = true
            )
        }

        composable(
            route = Screen.AddPayment.route,
            arguments = listOf(navArgument("cardId") { type = NavType.LongType })
        ) {
            val viewModel: AddPaymentViewModel = hiltViewModel()
            AddPaymentScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.AddPaymentForTransaction.route,
            arguments = listOf(
                navArgument("cardId") { type = NavType.LongType },
                navArgument("transactionId") { type = NavType.LongType }
            )
        ) {
            val viewModel: AddPaymentViewModel = hiltViewModel()
            AddPaymentScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.EditPayment.route,
            arguments = listOf(
                navArgument("cardId") { type = NavType.LongType },
                navArgument("paymentId") { type = NavType.LongType }
            )
        ) {
            val viewModel: AddPaymentViewModel = hiltViewModel()
            AddPaymentScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Screen.PaymentHistory.route,
            arguments = listOf(
                navArgument("cardId") { type = NavType.LongType },
                navArgument("start") { type = NavType.LongType },
                navArgument("end") { type = NavType.LongType }
            )
        ) {
            val viewModel: PaymentHistoryViewModel = hiltViewModel()
            PaymentHistoryScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onEditPayment = { cardIdParam, paymentId ->
                    navController.navigate(Screen.EditPayment.createRoute(cardIdParam, paymentId))
                }
            )
        }

        composable(
            route = Screen.TransactionDetail.route,
            arguments = listOf(
                navArgument("cardId") { type = NavType.LongType },
                navArgument("transactionId") { type = NavType.LongType }
            )
        ) {
            val viewModel: com.example.solanceapp.viewmodel.TransactionDetailViewModel = hiltViewModel()
            com.example.solanceapp.ui.screens.TransactionDetailScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onEditTransaction = { cardId, transactionId ->
                    navController.navigate(Screen.EditTransaction.createRoute(cardId, transactionId))
                },
                onAddPayment = { cardId, transactionId ->
                    navController.navigate(Screen.AddPaymentForTransaction.createRoute(cardId, transactionId))
                },
                onEditPayment = { cardId, paymentId ->
                    navController.navigate(Screen.EditPayment.createRoute(cardId, paymentId))
                }
            )
        }

        composable(Screen.Settings.route) {
            val viewModel: SettingsViewModel = hiltViewModel()
            SettingsScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToProfile = { navController.navigate(Screen.ProfileSettings.route) },
                onNavigateToTheme = { navController.navigate(Screen.ThemeSettings.route) },
                onNavigateToNotifications = { navController.navigate(Screen.NotificationSettings.route) },
                preferencesRepository = preferencesRepository
            )
        }

        composable(Screen.ProfileSettings.route) {
            val viewModel: SettingsViewModel = hiltViewModel()
            ProfileSettingsScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToNotifications = { navController.navigate(Screen.NotificationSettings.route) }
            )
        }

        composable(Screen.ThemeSettings.route) {
            ThemeSettingsScreen(
                preferencesRepository = preferencesRepository,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(Screen.NotificationSettings.route) {
            val cardViewModel: CardViewModel = hiltViewModel()
            NotificationSettingsScreen(
                viewModel = cardViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
