package com.example.solanceapp.navigation

import androidx.compose.runtime.key
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.DisposableEffect
import androidx.navigation.NavController
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.solanceapp.ui.components.LocalHolderName
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import com.example.solanceapp.ui.theme.fieldColor
import com.example.solanceapp.ui.components.cardFills
import com.example.solanceapp.ui.components.LocalCardFills
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import com.example.solanceapp.utils.tryStart
import com.example.solanceapp.utils.NotificationAccess
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.solanceapp.ui.components.ExpenseActionsHost
import com.example.solanceapp.ui.components.ExpenseUndoBar
import com.example.solanceapp.ui.screens.AnalysisActions
import com.example.solanceapp.ui.screens.FutureScreen
import com.example.solanceapp.ui.screens.PersonScreen
import com.example.solanceapp.viewmodel.PersonViewModel
import com.example.solanceapp.ui.screens.HomePlanActions
import com.example.solanceapp.ui.screens.BudgetsScreen
import com.example.solanceapp.ui.screens.MerchantsScreen
import com.example.solanceapp.ui.screens.ReportSheet
import com.example.solanceapp.ui.screens.StatementScreen
import com.example.solanceapp.ui.screens.SubscriptionFormScreen
import com.example.solanceapp.ui.screens.SubscriptionsScreen
import com.example.solanceapp.ui.screens.InboxScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.solanceapp.viewmodel.ExpenseActionsViewModel
import com.example.solanceapp.viewmodel.FutureViewModel
import com.example.solanceapp.viewmodel.HomeAlert
import com.example.solanceapp.viewmodel.MerchantsViewModel
import com.example.solanceapp.viewmodel.ReportViewModel
import com.example.solanceapp.viewmodel.StatementViewModel
import com.example.solanceapp.viewmodel.SubscriptionViewModel
import com.example.solanceapp.viewmodel.PlanningViewModel
import com.example.solanceapp.ui.components.AddAction
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import android.os.Bundle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.ui.components.MainScaffold
import com.example.solanceapp.ui.components.MainTab
import com.example.solanceapp.ui.screens.*
import com.example.solanceapp.ui.theme.SolMotion
import com.example.solanceapp.viewmodel.*
import android.net.Uri
import java.time.YearMonth

private typealias NavScope = AnimatedContentTransitionScope<NavBackStackEntry>

private val tabRoutes = mapOf(
    Screen.Home.route to MainTab.HOME,
    Screen.AllTransactions.route to MainTab.MOVEMENTS,
    Screen.Analysis.route to MainTab.ANALYSIS,
    Screen.Settings.route to MainTab.SETTINGS,
)

/** Movimientos abierto para buscar es una pantalla aparte: tiene Volver en lugar de la barra de pestañas. */
private val NavBackStackEntry.isTab get() = destination.route in tabRoutes && arguments?.getBoolean("autoFocus") != true && arguments?.getString("query").isNullOrEmpty()

/** Navega solo desde una pantalla activa: un doble toque no abre dos veces el destino. */
private fun NavHostController.go(route: String) {
    if (currentBackStackEntry?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.RESUMED) != false) {
        navigate(route) { launchSingleTop = true }
    }
}

/** Un doble toque en "Volver" no puede sacar la pantalla de inicio de la pila. */
private fun NavHostController.back() {
    if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED &&
        previousBackStackEntry != null
    ) popBackStack()
}

private fun NavHostController.switchTab(tab: MainTab) {
    val route = when (tab) {
        MainTab.HOME -> Screen.Home.route
        MainTab.MOVEMENTS -> Screen.AllTransactions.createRoute()
        MainTab.ANALYSIS -> Screen.Analysis.route
        MainTab.SETTINGS -> Screen.Settings.route
    }
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** Pantallas para consultar: abrir otra igual desde un aviso o el widget reemplaza a la que ya está al frente. */
private val replaceable = setOf(Screen.CardDetail.route, Screen.TransactionDetail.route, Screen.Inbox.route, Screen.Budgets.route, Screen.Subscriptions.route)

/** La ruta de esta pantalla con sus datos puestos, como "card_detail/5". */
private fun NavBackStackEntry.filledRoute(): String = destination.route.orEmpty().replace(Regex("\\{(\\w+)\\}")) { match ->
    @Suppress("DEPRECATION") arguments?.get(match.groupValues[1])?.toString().orEmpty()
}

/** Abre el destino de un aviso o del widget sin apilar pantallas repetidas. */
fun NavHostController.openLink(route: String) {
    val top = currentBackStackEntry
    when {
        route == Screen.Settings.route -> switchTab(MainTab.SETTINGS)
        // Los datos de la pantalla ya vienen sin codificar. Mandar el mensaje se puede pedir otra vez desde la misma compra.
        top?.filledRoute() == Uri.decode(route) && "send=true" !in route -> Unit
        else -> navigate(route) {
            // Un formulario a medias nunca se cierra solo: encima de él sí se apila.
            val pattern = top?.destination?.route
            if (pattern in replaceable && pattern?.substringBefore('/') == route.substringBefore('/')) popUpTo(top!!.destination.id) { inclusive = true }
        }
    }
}

private fun longArgs(vararg names: String): List<NamedNavArgument> =
    names.map { navArgument(it) { type = NavType.LongType } }

/** Quién paga; vacío eres tú. */
/** Un nombre tal cual: el tipo de texto de siempre toma «null» como vacío y cierra la app. */
private val NameType = object : NavType<String>(isNullableAllowed = false) {
    override fun put(bundle: Bundle, key: String, value: String) = bundle.putString(key, value)
    override fun get(bundle: Bundle, key: String): String? = bundle.getString(key)
    override fun parseValue(value: String): String = value
}
private val personArg = navArgument("person") { type = NameType; defaultValue = "" }
private val refundArg = navArgument("refund") { type = NavType.BoolType; defaultValue = false }

/** Entre pestañas, un fundido sin movimiento: primero se va una y luego llega la otra, sin verse encimadas. Hacia un detalle, avanza; al volver, retrocede. */
private fun NavScope.enter(forward: Boolean): EnterTransition =
    if (initialState.isTab && targetState.isTab) {
        fadeIn(tween(200, delayMillis = 70))
    } else {
        fadeIn(tween(SolMotion.MEDIUM, delayMillis = 60)) + slideIntoContainer(
            if (forward) AnimatedContentTransitionScope.SlideDirection.Start
            else AnimatedContentTransitionScope.SlideDirection.End,
            tween(SolMotion.LONG, easing = SolMotion.Emphasized),
        ) { it / 6 }
    }

private fun NavScope.exit(forward: Boolean): ExitTransition =
    if (initialState.isTab && targetState.isTab) {
        fadeOut(tween(90))
    } else {
        fadeOut(tween(SolMotion.MEDIUM)) +
            if (forward) scaleOut(tween(SolMotion.LONG, easing = SolMotion.Emphasized), .96f)
            else slideOutOfContainer(
                AnimatedContentTransitionScope.SlideDirection.End,
                tween(SolMotion.LONG, easing = SolMotion.Emphasized),
            ) { it / 6 }
    }

private fun NavGraphBuilder.screen(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable (NavBackStackEntry) -> Unit,
) = composable(route, arguments) { entry ->
    // Otra visita a la pestaña es otra pantalla para lo que se recuerda: por eso empieza desde arriba.
    key(LocalTabVisits.current[entry.destination.route]) { content(entry) }
}

/**
 * Cuántas veces se ha llegado a cada pestaña desde otra. Volver de un detalle no cuenta: ahí se
 * regresa al punto exacto donde estaba la lista.
 */
private val LocalTabVisits = compositionLocalOf<Map<String?, Int>> { emptyMap() }

@Composable
private fun rememberTabVisits(nav: NavHostController): Map<String?, Int> {
    var visits by rememberSaveable { mutableStateOf<Map<String?, Int>>(emptyMap()) }
    var last by rememberSaveable { mutableStateOf<String?>(null) }
    DisposableEffect(nav) {
        val listener = NavController.OnDestinationChangedListener { controller, destination, _ ->
            if (controller.currentBackStackEntry?.isTab != true) return@OnDestinationChangedListener
            val route = destination.route
            if (last != null && last != route) visits = visits + (route to (visits[route] ?: 0) + 1)
            last = route
        }
        nav.addOnDestinationChangedListener(listener)
        onDispose { nav.removeOnDestinationChangedListener(listener) }
    }
    return visits
}

/** La pantalla de una tarjeta sube desde abajo, como la placa que se tocó en Inicio, y se va por donde vino. */
private fun NavGraphBuilder.slab(route: String, arguments: List<NamedNavArgument>, content: @Composable (NavBackStackEntry) -> Unit) = composable(
    route, arguments,
    enterTransition = { slideInVertically(spring(.86f, 340f)) { it } },
    popExitTransition = { slideOutVertically(tween(SolMotion.LONG, easing = SolMotion.Emphasized)) { it } },
) { entry -> content(entry) }

@Composable
fun SolanceNavGraph(
    navController: NavHostController,
    preferencesRepository: UserPreferencesRepository,
) {
    val nav = navController
    val entry by nav.currentBackStackEntryAsState()
    val currentTab = entry?.takeIf { it.isTab }?.destination?.route?.let(tabRoutes::get)

    // Varias pantallas comparten destino para pagar: sin tarjeta elegida, se escoge en el formulario.
    fun pay(cardId: Long) = nav.go(if (cardId > 0) Screen.AddPayment.createRoute(cardId) else Screen.AddPaymentFromHome.createRoute())

    // Inicio, Análisis, Por revisar, Suscripciones y Presupuestos muestran los mismos datos: se calculan una sola vez.
    val planning = hiltViewModel<PlanningViewModel>()
    val context = LocalContext.current
    // También al cambiar de pantalla: la app puede seguir abierta pasada la medianoche.
    LifecycleResumeEffect(planning, entry?.id) { planning.onResume(); onPauseOrDispose { } }

    // Un tono por tarjeta para toda la app, aunque dos se hayan guardado del mismo color.
    val allCards by remember(planning) { planning.uiState.map { it.cards }.distinctUntilChanged() }.collectAsStateWithLifecycle(emptyList())
    val holder by remember(planning) { planning.holderName }.collectAsStateWithLifecycle("")
    val field = fieldColor
    val fills = remember(allCards, field) { cardFills(allCards, field) }

    ExpenseActionsHost(hiltViewModel<ExpenseActionsViewModel>()) { Box {
    MainScaffold(
        currentTab = currentTab,
        onTabChange = { if (it != currentTab) nav.switchTab(it) },
        onAdd = { action ->
            nav.go(when (action) {
                AddAction.PURCHASE -> Screen.AddTransactionFromHome.createRoute()
                AddAction.PAYMENT -> Screen.AddPaymentFromHome.createRoute()
                AddAction.REFUND -> Screen.AddPaymentFromHome.createRoute(refund = true)
                AddAction.SUBSCRIPTION -> Screen.EditSubscription.createRoute()
                AddAction.CARD -> Screen.AddCard.route
            })
        },
    ) {
        CompositionLocalProvider(LocalCardFills provides fills, LocalHolderName provides holder, LocalTabVisits provides rememberTabVisits(nav)) {
                NavHost(
                    navController = nav,
                    startDestination = Screen.Home.route,
                    enterTransition = { enter(forward = true) },
                    exitTransition = { exit(forward = true) },
                    popEnterTransition = { enter(forward = false) },
                    popExitTransition = { exit(forward = false) },
                ) {
                    screen(Screen.Home.route) {
                        val plan by planning.uiState.collectAsStateWithLifecycle()
                        HomeScreen(
                            viewModel = hiltViewModel<CardsViewModel>(),
                            onCardClick = { nav.go(Screen.CardDetail.createRoute(it)) },
                            onAddCardClick = { nav.go(Screen.AddCard.route) },
                            onAddTransactionClick = { nav.go(Screen.AddTransactionFromHome.createRoute()) },
                            onAddPaymentClick = ::pay,
                            onNavigateToSettings = { nav.switchTab(MainTab.SETTINGS) },
                            onNavigateToAllTransactions = { focus ->
                                if (focus) nav.go(Screen.AllTransactions.createRoute(true))
                                else nav.switchTab(MainTab.MOVEMENTS)
                            },
                            onViewTransactionDetail = { cardId, txId ->
                                nav.go(Screen.TransactionDetail.createRoute(cardId, txId))
                            },
                            onOpenAnalysis = { nav.switchTab(MainTab.ANALYSIS) },
                            plan = plan,
                            planActions = HomePlanActions(
                                onOpenInbox = { nav.go(Screen.Inbox.route) },
                                onReview = { nav.go(Screen.AddTransactionFromHome.createRoute(it.purchase.id)) },
                                onSave = planning::save,
                                onUndo = planning::undo,
                                onUndoTimeout = planning::clearUndo,
                                onOpenSubscriptions = { nav.go(Screen.Subscriptions.route) },
                                onOpenBudgets = { nav.go(Screen.Budgets.route) },
                                onOpenFuture = { nav.go(Screen.Future.route) },
                                onOpenActiveExpenses = { nav.go(Screen.ActiveExpenses.route) },
                                onBuyWith = { nav.go(Screen.AddTransaction.createRoute(it)) },
                                onAlert = { alert ->
                                    when (alert) {
                                        is HomeAlert.Price -> planning.acceptPrice(alert)
                                        is HomeAlert.Duplicate -> nav.go(Screen.TransactionDetail.createRoute(alert.card.id, alert.purchase.id))
                                        is HomeAlert.Fee -> nav.go(Screen.CardDetail.createRoute(alert.card.id))
                                        is HomeAlert.Backup -> nav.switchTab(MainTab.SETTINGS)
                                        // En Ajustes está el permiso y la ayuda por si Android lo restringe.
                                        HomeAlert.Detection -> {
                                            nav.switchTab(MainTab.SETTINGS)
                                            context.tryStart(*NotificationAccess(context.applicationContext).settings())
                                        }
                                    }
                                },
                                onDismissAlert = planning::dismissAlert,
                            ),
                        )
                    }

                    screen(Screen.Analysis.route) {
                        var exporting by rememberSaveable { mutableStateOf<YearMonth?>(null) }
                        val plan by planning.uiState.collectAsStateWithLifecycle()
                        AnalysisScreen(
                            viewModel = hiltViewModel<CardsViewModel>(),
                            onMovements = { nav.switchTab(MainTab.MOVEMENTS) },
                            onCardClick = { nav.go(Screen.CardDetail.createRoute(it)) },
                            onPay = ::pay,
                            budgets = plan.budgets,
                            onOpenBudgets = { nav.go(Screen.Budgets.route) },
                            projection = plan.projection,
                            actions = AnalysisActions(
                                onOpenFuture = { nav.go(Screen.Future.route) },
                                onSearch = { nav.go(Screen.AllTransactions.createRoute(query = it)) },
                                onExport = { month -> exporting = month },
                                onOpenPerson = { nav.go(Screen.Person.createRoute(it)) },
                            ),
                        )
                        ReportSheet(hiltViewModel<ReportViewModel>(), exporting) { exporting = null }
                    }
                    screen(Screen.ActiveExpenses.route) { entry ->
                        // Con los datos que Inicio ya calculó, abre al instante.
                        val home = remember(entry) { nav.getBackStackEntry(Screen.Home.route) }
                        ActiveExpensesScreen(hiltViewModel<CardsViewModel>(home), nav::back) { cardId, txId ->
                            nav.go(Screen.TransactionDetail.createRoute(cardId, txId))
                        }
                    }
                    screen(Screen.Future.route) {
                        FutureScreen(hiltViewModel<FutureViewModel>(), nav::back,
                            onCardClick = { nav.go(Screen.CardDetail.createRoute(it)) },
                            onPurchaseClick = { cardId, txId -> nav.go(Screen.TransactionDetail.createRoute(cardId, txId)) })
                    }
                    screen(Screen.Merchants.route) { MerchantsScreen(hiltViewModel<MerchantsViewModel>(), nav::back) }
                    screen(Screen.Statement.route, longArgs("cardId")) {
                        StatementScreen(hiltViewModel<StatementViewModel>(), nav::back, onAddPurchase = { nav.go(Screen.AddTransaction.createRoute(it)) })
                    }

                    screen(Screen.Inbox.route) {
                        InboxScreen(planning, nav::back,
                            onReview = { nav.go(Screen.AddTransactionFromHome.createRoute(it)) },
                            // Si se llegó desde Ajustes, basta con volver: cambiar de pestaña restauraría esta misma pantalla.
                            onOpenSettings = { if (!nav.popBackStack(Screen.Settings.route, false)) nav.switchTab(MainTab.SETTINGS) })
                    }
                    screen(Screen.Subscriptions.route) {
                        SubscriptionsScreen(planning, nav::back,
                            onAdd = { nav.go(Screen.EditSubscription.createRoute()) },
                            onEdit = { nav.go(Screen.EditSubscription.createRoute(it)) })
                    }
                    screen(Screen.EditSubscription.route, listOf(navArgument("id") { type = NavType.LongType; defaultValue = 0L })) {
                        SubscriptionFormScreen(hiltViewModel<SubscriptionViewModel>(), nav::back)
                    }
                    screen(Screen.Budgets.route) { BudgetsScreen(planning, nav::back) }

                    screen(
                        Screen.AllTransactions.route,
                        listOf(
                            navArgument("autoFocus") { type = NavType.BoolType; defaultValue = false },
                            navArgument("query") { type = NavType.StringType; defaultValue = "" },
                        ),
                    ) { backStackEntry ->
                        AllTransactionsScreen(
                            viewModel = hiltViewModel<AllTransactionsViewModel>(),
                            autoFocusSearch = backStackEntry.arguments?.getBoolean("autoFocus") ?: false,
                            showBack = !backStackEntry.isTab,
                            onNavigateBack = nav::back,
                            onViewTransactionDetail = { cardId, txId ->
                                nav.go(Screen.TransactionDetail.createRoute(cardId, txId))
                            },
                            onEditPayment = { cardId, paymentId -> nav.go(Screen.EditPayment.createRoute(cardId, paymentId)) },
                            onAddPurchase = { nav.go(Screen.AddTransactionFromHome.createRoute()) },
                        )
                    }

                    screen(Screen.AddCard.route) {
                        AddEditCardScreen(hiltViewModel<AddEditCardViewModel>(), nav::back, isEdit = false)
                    }
                    screen(Screen.EditCard.route, longArgs("cardId")) {
                        AddEditCardScreen(hiltViewModel<AddEditCardViewModel>(), nav::back, isEdit = true)
                    }

                    screen(
                        Screen.AddTransactionFromHome.route,
                        listOf(navArgument("detectedId") { type = NavType.LongType; defaultValue = 0L }),
                    ) {
                        AddTransactionScreen(hiltViewModel<AddTransactionViewModel>(), nav::back, isEdit = false)
                    }
                    screen(Screen.AddTransaction.route, longArgs("cardId")) {
                        AddTransactionScreen(hiltViewModel<AddTransactionViewModel>(), nav::back, isEdit = false)
                    }
                    screen(Screen.EditTransaction.route, longArgs("cardId", "transactionId")) {
                        AddTransactionScreen(hiltViewModel<AddTransactionViewModel>(), nav::back, isEdit = true)
                    }

                    slab(Screen.CardDetail.route, longArgs("cardId")) {
                        CardDetailScreen(
                            viewModel = hiltViewModel<CardDetailViewModel>(),
                            onNavigateBack = nav::back,
                            onAddTransaction = { nav.go(Screen.AddTransaction.createRoute(it)) },
                            onAddPayment = { cardId, person -> nav.go(Screen.AddPayment.createRoute(cardId, person)) },
                            onViewPayments = { cardId, start, end ->
                                nav.go(Screen.PaymentHistory.createRoute(cardId, start, end))
                            },
                            onEditCard = { nav.go(Screen.EditCard.createRoute(it)) },
                            onReviewStatement = { nav.go(Screen.Statement.createRoute(it)) },
                            onOpenPerson = { nav.go(Screen.Person.createRoute(it)) },
                            onViewTransactionDetail = { cardId, txId ->
                                nav.go(Screen.TransactionDetail.createRoute(cardId, txId))
                            },
                        )
                    }

                    screen(Screen.Person.route, listOf(navArgument("name") { type = NameType })) {
                        PersonScreen(
                            viewModel = hiltViewModel<PersonViewModel>(),
                            onNavigateBack = nav::back,
                            onPurchaseClick = { cardId, txId -> nav.go(Screen.TransactionDetail.createRoute(cardId, txId)) },
                            onAddPayment = { cardId, person -> nav.go(Screen.AddPayment.createRoute(cardId, person)) },
                        )
                    }

                    screen(Screen.AddPaymentFromHome.route, listOf(refundArg)) {
                        AddPaymentScreen(hiltViewModel<AddPaymentViewModel>(), nav::back)
                    }
                    screen(Screen.AddPayment.route, longArgs("cardId") + personArg) {
                        AddPaymentScreen(hiltViewModel<AddPaymentViewModel>(), nav::back)
                    }
                    screen(Screen.AddPaymentForTransaction.route, longArgs("cardId", "transactionId") + refundArg + personArg) {
                        AddPaymentScreen(hiltViewModel<AddPaymentViewModel>(), nav::back)
                    }
                    screen(Screen.EditPayment.route, longArgs("cardId", "paymentId")) {
                        AddPaymentScreen(hiltViewModel<AddPaymentViewModel>(), nav::back)
                    }
                    screen(Screen.PaymentHistory.route, longArgs("cardId", "start", "end")) {
                        PaymentHistoryScreen(
                            viewModel = hiltViewModel<PaymentHistoryViewModel>(),
                            onNavigateBack = nav::back,
                            onEditPayment = { cardId, paymentId ->
                                nav.go(Screen.EditPayment.createRoute(cardId, paymentId))
                            },
                        )
                    }

                    screen(Screen.TransactionDetail.route, longArgs("cardId", "transactionId") + navArgument("send") { type = NavType.BoolType; defaultValue = false }) { backStackEntry ->
                        TransactionDetailScreen(
                            viewModel = hiltViewModel<TransactionDetailViewModel>(),
                            onNavigateBack = nav::back,
                            onEditTransaction = { cardId, txId ->
                                nav.go(Screen.EditTransaction.createRoute(cardId, txId))
                            },
                            onAddPayment = { cardId, txId, person ->
                                nav.go(Screen.AddPaymentForTransaction.createRoute(cardId, txId, person = person))
                            },
                            onEditPayment = { cardId, paymentId ->
                                nav.go(Screen.EditPayment.createRoute(cardId, paymentId))
                            },
                            onRefund = { cardId, txId -> nav.go(Screen.AddPaymentForTransaction.createRoute(cardId, txId, refund = true)) },
                            onOpenTag = { nav.go(Screen.AllTransactions.createRoute(query = "#$it")) },
                            sendReminder = backStackEntry.arguments?.getBoolean("send") == true,
                        )
                    }

                    screen(Screen.Settings.route) {
                        SettingsScreen(
                            viewModel = hiltViewModel<SettingsViewModel>(),
                            onNavigateBack = nav::back,
                            onNavigateToProfile = { nav.go(Screen.ProfileSettings.route) },
                            onNavigateToTheme = { nav.go(Screen.ThemeSettings.route) },
                            onNavigateToNotifications = { nav.go(Screen.NotificationSettings.route) },
                            preferencesRepository = preferencesRepository,
                            onNavigateToInbox = { nav.go(Screen.Inbox.route) },
                            onNavigateToSubscriptions = { nav.go(Screen.Subscriptions.route) },
                            onNavigateToBudgets = { nav.go(Screen.Budgets.route) },
                            onNavigateToFuture = { nav.go(Screen.Future.route) },
                            onNavigateToMerchants = { nav.go(Screen.Merchants.route) },
                        )
                    }
                    screen(Screen.ProfileSettings.route) {
                        ProfileSettingsScreen(hiltViewModel<SettingsViewModel>(), nav::back)
                    }
                    screen(Screen.ThemeSettings.route) {
                        ThemeSettingsScreen(preferencesRepository, nav::back)
                    }
                    screen(Screen.NotificationSettings.route) {
                        NotificationSettingsScreen(hiltViewModel<CardViewModel>(), nav::back)
                    }
                }
        }
    }
        ExpenseUndoBar(Modifier.align(Alignment.BottomCenter).padding(bottom = if (currentTab != null) 80.dp else 0.dp))
    } }
}
