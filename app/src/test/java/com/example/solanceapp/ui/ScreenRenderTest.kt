package com.example.solanceapp.ui

import com.example.solanceapp.data.repository.FinanceRepository
import java.time.LocalDate
import com.example.solanceapp.data.rates.DollarTable
import com.example.solanceapp.data.rates.DollarRates
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
import com.example.solanceapp.ui.components.ReminderRow
import com.example.solanceapp.ui.components.ReminderSheet
import com.example.solanceapp.ui.components.cardFill
import com.example.solanceapp.ui.components.SplitSheet
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.performScrollTo
import com.example.solanceapp.ui.screens.FilterBottomSheet
import com.example.solanceapp.viewmodel.AllTransactionFilters
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import com.example.solanceapp.ui.components.cardColor
import com.example.solanceapp.ui.components.CardTone
import com.example.solanceapp.ui.components.Celebration
import com.example.solanceapp.viewmodel.HomeAlert
import com.example.solanceapp.ui.theme.LocalHideAmounts
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.example.solanceapp.data.model.Reminder
import com.example.solanceapp.data.model.MerchantRule
import com.example.solanceapp.ui.components.ExpenseActionsHost
import com.example.solanceapp.ui.screens.AdviceCard
import com.example.solanceapp.ui.screens.AnalysisActions
import com.example.solanceapp.ui.screens.FutureScreen
import com.example.solanceapp.ui.screens.MerchantsContent
import com.example.solanceapp.ui.screens.StatementScreen
import com.example.solanceapp.viewmodel.FutureViewModel
import com.example.solanceapp.viewmodel.StatementViewModel
import com.example.solanceapp.viewmodel.UndoAction
import com.example.solanceapp.viewmodel.SubscriptionViewModel
import com.example.solanceapp.viewmodel.PlanningUiState
import com.example.solanceapp.ui.screens.BudgetsContent
import com.example.solanceapp.ui.screens.SubscriptionFormScreen
import com.example.solanceapp.ui.screens.SubscriptionsContent
import com.example.solanceapp.ui.screens.InboxContent
import androidx.compose.ui.test.onNodeWithContentDescription
import com.example.solanceapp.ui.components.MainScaffold
import com.example.solanceapp.ui.components.MainTab
import io.mockk.coEvery
import io.mockk.every
import kotlinx.coroutines.flow.flowOf
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import com.example.solanceapp.ui.screens.*
import com.example.solanceapp.ui.theme.LocalAccent
import com.example.solanceapp.ui.theme.accentColorFromName
import com.example.solanceapp.ui.theme.SolanceAppTheme
import com.example.solanceapp.viewmodel.*
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

private const val PHONE = "w411dp-h891dp-xhdpi"
private const val TALL = "w411dp-h2100dp-xhdpi"

/**
 * Dibuja las pantallas completas en la JVM, sin emulador. Falla si una pantalla no
 * puede componerse o sale vacía, y deja una captura en app/build/renders.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = android.app.Application::class, sdk = [35], qualifiers = PHONE)
abstract class ScreenRenderer {
    @get:Rule val compose = createComposeRule()

    protected val repository = SampleData.repository()
    protected val preferences = SampleData.preferences()

    protected fun handle(vararg args: Pair<String, Any?>) = SavedStateHandle(mapOf(*args))

    protected fun show(dark: Boolean = true, accent: Color = accentColorFromName("LIME"), content: @Composable () -> Unit) {
        compose.setContent {
            CompositionLocalProvider(LocalAccent provides accent) {
                SolanceAppTheme(darkTheme = dark) { content() }
            }
        }
        settle()
    }

    /** Los ViewModel calculan fuera del hilo principal; espera a que publiquen su estado. */
    protected fun settle() {
        repeat(6) {
            compose.waitForIdle()
            Thread.sleep(40)
        }
        compose.mainClock.advanceTimeBy(2_500)
        compose.waitForIdle()
    }

    protected fun capture(name: String) {
        // Diálogos y hojas viven en su propia raíz: se captura la que está al frente.
        val root = compose.onAllNodes(isRoot()).fetchSemanticsNodes().last().root as ViewRootForTest
        val image = compose.runOnIdle {
            Bitmap.createBitmap(root.view.width, root.view.height, Bitmap.Config.ARGB_8888)
                .also { root.view.draw(Canvas(it)) }
        }
        val colors = buildSet {
            for (x in 0 until image.width step 7) for (y in 0 until image.height step 7) add(image.getPixel(x, y))
        }
        assertTrue("$name salió vacía", colors.size > 8)
        val dir = File(System.getenv("RENDER_DIR") ?: "build/renders").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

class HomeRenderTest : ScreenRenderer() {
    private fun viewModel() = CardsViewModel(repository, preferences, mockk(relaxed = true))

    @Test fun home() {
        val vm = viewModel(); show { HomeScreen(vm, {}, {}) }; capture("home")
    }

    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi", fontScale = 1.3f) fun homeNarrowLargeText() {
        val vm = viewModel()
        show { MainScaffold(MainTab.HOME, {}) { HomeScreen(vm, {}, {}, plan = SampleData.plan) } }; capture("home_narrow")
    }

    @Test fun homeWithTabs() {
        val vm = viewModel()
        show(accent = accentColorFromName("CYAN")) { MainScaffold(MainTab.HOME, {}) { HomeScreen(vm, {}, {}) } }; capture("home_tabs")
    }

    @Test @Config(qualifiers = TALL) fun homeWithoutPermission() {
        val vm = viewModel()
        show { HomeScreen(vm, {}, {}, plan = SampleData.plan.copy(alerts = listOf(HomeAlert.Detection))) }
        capture("home_no_access")
        compose.onNodeWithText("Ya no se detectan tus compras").assertExists()
    }

    @Test fun activeExpenses() {
        val vm = viewModel(); show { ActiveExpensesScreen(vm, {}, { _, _ -> }) }; capture("active_expenses")
    }

    @Test fun homeHiddenAmounts() {
        // La raíz decide si se ocultan: el inicio no lo cambia por su cuenta mientras carga.
        val vm = viewModel(); show { CompositionLocalProvider(LocalHideAmounts provides true) { HomeScreen(vm, {}, {}) } }; capture("home_hidden")
        compose.onAllNodesWithText("$1", substring = true).assertCountEquals(0)
        compose.onNodeWithContentDescription("Mostrar montos").assertExists()
    }

    @Test @Config(qualifiers = TALL) fun homeFull() {
        val vm = viewModel(); show { HomeScreen(vm, {}, {}) }; capture("home_full")
    }

    @Test @Config(qualifiers = TALL) fun homeLight() {
        val vm = viewModel(); show(dark = false) { HomeScreen(vm, {}, {}) }; capture("home_light")
    }

    @Test @Config(qualifiers = "w411dp-h3100dp-xhdpi") fun homeWithPlan() {
        val vm = viewModel()
        show(accent = accentColorFromName("VIOLET")) { MainScaffold(MainTab.HOME, {}) { HomeScreen(vm, {}, {}, plan = SampleData.plan) } }; capture("home_plan")
    }

    @Test @Config(qualifiers = TALL) fun homeWeekDay() {
        val vm = viewModel(); show { HomeScreen(vm, {}, {}) }
        compose.mainClock.autoAdvance = false
        compose.onNode(hasContentDescription("${'$'}94.00", substring = true) or hasContentDescription("${'$'}1,378.35", substring = true)).performClick()
        repeat(12) { compose.mainClock.advanceTimeByFrame() }
        capture("home_week_roll")
        compose.mainClock.autoAdvance = true
        settle(); capture("home_week_day")
    }

    @Test fun addMenu() {
        val vm = viewModel(); show { MainScaffold(MainTab.HOME, {}) { HomeScreen(vm, {}, {}) } }
        compose.onNodeWithContentDescription("Agregar").performClick(); settle(); capture("add_menu")
        compose.onNodeWithText("Suscripción").assertIsDisplayed()
    }

    @Test @Config(qualifiers = TALL) fun analysisPastMonth() {
        val vm = viewModel(); show { AnalysisScreen(vm, {}, {}) }
        compose.onNodeWithContentDescription("Elegir mes").performClick(); settle(); capture("month_sheet")
        compose.onAllNodes(hasClickAction() and SemanticsMatcher.expectValue(SemanticsProperties.Selected, false) and hasAnyAncestor(isRoot())).onLast().performClick(); settle(); capture("analysis_past")
        compose.onNodeWithText("Tu posición actual").assertDoesNotExist()
    }

    /** Cada compra lleva la red de su tarjeta, también para un lector de pantalla. */
    @Test @Config(qualifiers = TALL) fun purchasesShowTheirNetwork() {
        val vm = viewModel(); show { HomeScreen(vm, {}, {}) }
        compose.onNodeWithTag("active-preview-3").assert(hasContentDescription("American Express", substring = true))
        compose.onNodeWithTag("active-preview-5").assert(hasContentDescription("Mastercard", substring = true))
    }

    /** Al bajar rápido, lo que entra en pantalla se ve desde el primer cuadro. */
    @Test fun homeScrolledShowsRowsAtOnce() {
        val vm = viewModel(); show { HomeScreen(vm, {}, {}) }
        compose.mainClock.autoAdvance = false
        val list = compose.onNode(hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 1_700f) }
        repeat(30) { compose.mainClock.advanceTimeByFrame() }
        capture("home_scrolled")
    }

    /** Con muchas tarjetas, bajar rápido no deja huecos entre las placas ni al abrir ni al descubrirlas. */
    @Test fun manyCardsNeverShowGaps() {
        val cards = (1L..13L).map { SampleData.cards[(it % SampleData.cards.size).toInt()].copy(id = it, cardNickname = "Tarjeta $it") }
        every { repository.getAllCards() } returns flowOf(cards)
        val vm = viewModel()
        compose.mainClock.autoAdvance = false
        compose.setContent { SolanceAppTheme(darkTheme = true) { HomeScreen(vm, {}, {}) } }
        repeat(8) { Thread.sleep(40); compose.mainClock.advanceTimeByFrame() }
        repeat(6) { compose.mainClock.advanceTimeBy(64); capture("frames_open_$it") }
        repeat(60) { compose.mainClock.advanceTimeByFrame() }
        val list = compose.onNode(hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        repeat(5) { step ->
            list.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 520f) }
            repeat(8) { compose.mainClock.advanceTimeByFrame() }
            capture("frames_scroll_$step")
            // En la orilla solo puede haber color de tarjeta; el fondo de Inicio ahí es un hueco.
            if (step in 1..2) {
                val image = android.graphics.BitmapFactory.decodeFile(File(File(System.getenv("RENDER_DIR") ?: "build/renders"), "frames_scroll_$step.png").path)
                val field = com.example.solanceapp.ui.theme.SolDarkPalette.bg.toArgb()
                assertEquals("Hueco al bajar, paso $step", 0, (120 until image.height).count { image.getPixel(3, it) == field })
            }
        }
    }

    @Test fun homeSwipe() {
        val vm = viewModel(); val actions = ExpenseActionsViewModel(repository, preferences)
        show { ExpenseActionsHost(actions) { HomeScreen(vm, {}, {}) } }
        val list = compose.onNode(hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        list.performScrollToNode(hasText("Tu semana"))
        val rows = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
        rows[0].performTouchInput { down(center); moveBy(Offset(60f, 0f)); moveBy(Offset(300f, 0f)) }
        settle(); capture("home_swipe_pay"); rows[0].performTouchInput { moveBy(Offset(-190f, 0f)) }; settle(); capture("home_swipe_half"); rows[0].performTouchInput { cancel() }
        rows[1].performTouchInput { down(center); moveBy(Offset(-60f, 0f)); moveBy(Offset(-90f, 0f)) }
        settle(); capture("home_swipe_delete"); rows[1].performTouchInput { cancel() }
    }

    @Test fun homeEmpty() {
        val vm = CardsViewModel(SampleData.repository(empty = true), preferences, mockk(relaxed = true))
        show { HomeScreen(vm, {}, {}) }; capture("home_empty")
    }

    @Test @Config(qualifiers = "w411dp-h3900dp-xhdpi") fun analysis() {
        val vm = viewModel(); show { AnalysisScreen(vm, {}, {}, budgets = SampleData.plan.budgets, onOpenBudgets = {},
            projection = SampleData.plan.projection, actions = AnalysisActions({}, {}, {})) }; capture("analysis")
    }
}

class LightRenderTest : ScreenRenderer() {
    @Test @Config(qualifiers = "w411dp-h3900dp-xhdpi") fun analysis() {
        val vm = CardsViewModel(repository, preferences, mockk(relaxed = true))
        show(dark = false, accent = accentColorFromName("CYAN")) { AnalysisScreen(vm, {}, {}) }; capture("analysis_light")
    }

    @Test @Config(qualifiers = TALL) fun cardDetail() {
        val vm = CardDetailViewModel(repository, mockk(relaxed = true), handle("cardId" to 1L))
        show(dark = false) { CardDetailScreen(vm, {}, {}, { _, _ -> }, { _, _, _ -> }) }; capture("card_detail_light")
    }

    @Test fun movements() {
        val vm = AllTransactionsViewModel(repository)
        show(dark = false, accent = accentColorFromName("MAGENTA")) { AllTransactionsScreen(vm, {}) }; capture("movements_light")
    }

    @Test fun addTransaction() {
        val vm = AddTransactionViewModel(repository, handle())
        show(dark = false) { AddTransactionScreen(vm, {}) }; capture("add_transaction_light")
    }
}

class DetailRenderTest : ScreenRenderer() {
    @Test @Config(qualifiers = TALL) fun cardDetail() {
        val vm = CardDetailViewModel(repository, mockk(relaxed = true), handle("cardId" to 1L))
        show { CardDetailScreen(vm, {}, {}, { _, _ -> }, { _, _, _ -> }) }; capture("card_detail")
    }

    @Test @Config(qualifiers = TALL) fun transactionDetail() {
        val vm = TransactionDetailViewModel(repository, handle("cardId" to 2L, "transactionId" to 3L))
        show { TransactionDetailScreen(vm, {}, { _, _ -> }, { _, _, _ -> }, { _, _ -> }) }; capture("transaction_detail")
    }

    @Test fun movements() {
        val vm = AllTransactionsViewModel(repository)
        show { AllTransactionsScreen(vm, {}) }; capture("movements")
    }

    @Test fun paymentHistory() {
        val vm = PaymentHistoryViewModel(repository, handle("cardId" to 2L, "start" to 0L, "end" to 0L))
        show { PaymentHistoryScreen(vm, {}, { _, _ -> }) }; capture("payment_history")
    }
}

class RewardsRenderTest : ScreenRenderer() {
    private val dollar = DollarRates().apply { set(DollarTable(mapOf(LocalDate.now().minusDays(200).toEpochDay() to 19.85))) }
    private val cards = SampleData.cards.map {
        when (it.id) { 2L -> it.copy(rewards = "MILES|Aeroméxico Rewards|0|1|250|0|*=1.6;Viajes=2.4"); 3L -> it.copy(rewards = "POINTS|Recompensa Total Banorte|10|0|0|0|*=1.7"); else -> it }
    }
    private val rewarding = SampleData.repository(cards = cards)
    /** En pesos y con millas: sin tipo de cambio no se puede calcular. */
    private val inPesos = SampleData.repository(cards = cards, transactions = SampleData.transactions.map { if (it.id == 4L) it.copy(originalAmount = null, originalCurrency = null) else it })
    private fun detail(rates: DollarRates = dollar, repository: FinanceRepository = rewarding) = CardDetailViewModel(repository, mockk(relaxed = true), handle("cardId" to 2L), rates = rates)

    @Test @Config(qualifiers = "w411dp-h2700dp-xhdpi") fun form() {
        val vm = AddEditCardViewModel(rewarding, mockk(relaxed = true), handle("cardId" to 2L), dollar)
        show { AddEditCardScreen(vm, {}, isEdit = true) }; capture("rewards_form")
        compose.onNodeWithText("Hoy está en", substring = true).assertExists()
        compose.onNodeWithText("Por pesos").performClick(); settle()
        compose.onNodeWithText("Hoy está en", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Cashback").performClick(); settle(); capture("rewards_form_cashback")
    }

    @Test @Config(qualifiers = "w360dp-h3600dp-xhdpi", fontScale = 1.6f) fun formLarge() {
        val vm = AddEditCardViewModel(rewarding, mockk(relaxed = true), handle("cardId" to 3L), dollar)
        show(dark = false) { AddEditCardScreen(vm, {}, isEdit = true) }; capture("rewards_form_large")
    }

    @Test @Config(qualifiers = TALL) fun card() {
        val vm = detail(); show { CardDetailScreen(vm, {}, {}, { _, _ -> }, { _, _, _ -> }) }; capture("rewards_card")
        compose.onNodeWithText("millas Aeroméxico Rewards").assertExists()
    }

    @Test @Config(qualifiers = TALL) fun cardWithoutRate() {
        val vm = detail(DollarRates(), inPesos); show(dark = false) { CardDetailScreen(vm, {}, {}, { _, _ -> }, { _, _, _ -> }) }; capture("rewards_card_offline")
        compose.onNodeWithText("Falta saber a cuánto está el dólar", substring = true).assertExists()
    }

    @Test @Config(qualifiers = "w411dp-h3900dp-xhdpi") fun analysisWithoutRate() {
        val vm = CardsViewModel(inPesos, preferences, mockk(relaxed = true))
        show { AnalysisScreen(vm, {}, {}) }; capture("rewards_analysis_offline")
        compose.onNodeWithText("Faltan compras por contar", substring = true).assertExists()
    }

    @Test @Config(qualifiers = "w360dp-h3900dp-xhdpi", fontScale = 1.6f) fun formLargeDollar() {
        val vm = AddEditCardViewModel(rewarding, mockk(relaxed = true), handle("cardId" to 2L), dollar)
        show { AddEditCardScreen(vm, {}, isEdit = true) }; capture("rewards_form_large_dollar")
    }

    @Test @Config(qualifiers = "w360dp-h2600dp-xhdpi", fontScale = 1.6f) fun purchaseLongNames() {
        val long = SampleData.repository(cards = cards.map { it.copy(cardNickname = "La tarjeta de los viajes largos") })
        val vm = TransactionDetailViewModel(long, handle("cardId" to 2L, "transactionId" to 4L), rates = dollar)
        show { TransactionDetailScreen(vm, {}, { _, _ -> }, { _, _, _ -> }, { _, _ -> }) }; capture("rewards_purchase_large")
        compose.onNodeWithText("Tarjeta").assertExists()
    }

    @Test @Config(qualifiers = TALL) fun purchase() {
        val vm = TransactionDetailViewModel(rewarding, handle("cardId" to 2L, "transactionId" to 4L), rates = dollar)
        show { TransactionDetailScreen(vm, {}, { _, _ -> }, { _, _, _ -> }, { _, _ -> }) }; capture("rewards_purchase")
        // Se pagaron 249.99 dólares: 2.4 por cada uno.
        compose.onNodeWithText("599 millas").assertExists()
    }

    @Test @Config(qualifiers = "w411dp-h3900dp-xhdpi") fun analysis() {
        val vm = CardsViewModel(rewarding, preferences, mockk(relaxed = true), rates = dollar)
        show(dark = false) { AnalysisScreen(vm, {}, {}) }; capture("rewards_analysis")
        compose.onNodeWithText("Lo que ganaste").assertExists()
    }

    @Test @Config(qualifiers = TALL) fun hidden() {
        val vm = detail(); show { CompositionLocalProvider(LocalHideAmounts provides true) { CardDetailScreen(vm, {}, {}, { _, _ -> }, { _, _, _ -> }) } }; capture("rewards_hidden")
        compose.onNodeWithContentDescription("••••", substring = true).assertDoesNotExist()
    }
}

class FormsRenderTest : ScreenRenderer() {
    @Test fun addTransaction() {
        val vm = AddTransactionViewModel(repository, handle())
        show { AddTransactionScreen(vm, {}) }
        compose.onAllNodesWithText("BBVA", substring = true).onFirst().performClick(); settle()
        capture("add_transaction")
    }

    @Test fun addPayment() {
        val vm = AddPaymentViewModel(repository, handle("cardId" to 1L))
        show { AddPaymentScreen(vm, {}) }; capture("add_payment")
    }

    @Test @Config(qualifiers = TALL) fun addCard() {
        val vm = AddEditCardViewModel(repository, mockk(relaxed = true), handle())
        show { AddEditCardScreen(vm, {}) }; capture("add_card")
    }

    @Test @Config(qualifiers = TALL) fun settings() {
        val vm = SettingsViewModel(repository, RuntimeEnvironment.getApplication(), mockk(relaxed = true))
        show { SettingsScreen(vm, {}, {}, {}, {}, preferences) }; capture("settings")
    }

    @Test fun theme() {
        show { ThemeSettingsScreen(preferences, {}) }; capture("theme")
    }

    @Test fun notifications() {
        val vm = CardViewModel(repository, mockk(relaxed = true))
        show { NotificationSettingsScreen(vm, {}) }; capture("notifications")
    }

    @Test fun profile() {
        val vm = SettingsViewModel(repository, RuntimeEnvironment.getApplication(), mockk(relaxed = true))
        show { ProfileSettingsScreen(vm, {}) }; capture("profile")
    }

    @Test fun onboarding() { show { OnboardingScreen {} }; capture("onboarding") }

    @Test fun onboardingPages() {
        show { OnboardingScreen {} }
        (2..4).forEach { compose.onNodeWithText("Siguiente").performClick(); settle(); capture("onboarding_$it") }
    }

    @Test fun filters() {
        val vm = AllTransactionsViewModel(repository); show { AllTransactionsScreen(vm, {}) }
        compose.onNodeWithContentDescription("Filtros").performClick(); settle(); capture("filters")
    }

    @Test fun lock() { show { BiometricLockScreen({}) }; capture("lock") }
}

class PlanningRenderTest : ScreenRenderer() {
    private val plan = SampleData.plan

    private fun inbox(dark: Boolean) = show(dark) { InboxContent(plan.copy(undo = UndoAction(9, "Oxxo guardada")), {}, {}, {}, {}, {}, {}, {}) }

    @Test fun inbox() { inbox(true); capture("inbox") }

    @Test fun inboxLight() { inbox(false); capture("inbox_light") }

    @Test fun inboxEmpty() {
        show { InboxContent(PlanningUiState(isLoading = false), {}, {}, {}, {}, {}, {}, {}) }; capture("inbox_empty")
    }

    @Test @Config(qualifiers = "w411dp-h1300dp-xhdpi") fun subscriptions() {
        show(accent = accentColorFromName("VIOLET")) { SubscriptionsContent(plan, {}, {}, {}, {}, {}) }; capture("subscriptions")
    }

    @Test @Config(qualifiers = "w411dp-h1300dp-xhdpi") fun subscriptionsLight() {
        show(dark = false) { SubscriptionsContent(plan, {}, {}, {}, {}, {}) }; capture("subscriptions_light")
    }

    @Test fun subscriptionForm() {
        val vm = SubscriptionViewModel(mockk(relaxed = true), repository, handle())
        show { SubscriptionFormScreen(vm, {}) }; capture("subscription_form")
    }

    @Test fun budgets() { show { BudgetsContent(plan, {}, { _, _ -> }, {}) }; capture("budgets") }

    @Test fun budgetsLight() { show(dark = false) { BudgetsContent(plan, {}, { _, _ -> }, {}) }; capture("budgets_light") }

    @Test fun budgetSheet() {
        show { BudgetsContent(plan, {}, { _, _ -> }, {}) }
        compose.onNodeWithText("Transporte").performClick(); settle(); capture("budget_sheet")
    }

    @Test fun payments() {
        val vm = AllTransactionsViewModel(repository); show { AllTransactionsScreen(vm, {}) }
        compose.onNodeWithText("Pagos").performClick(); settle(); capture("payments")
    }

    @Test fun categoryGrid() {
        val vm = AddTransactionViewModel(repository, handle()); show { AddTransactionScreen(vm, {}) }
        compose.onNodeWithText("Categoría").performClick(); settle(); capture("category_grid")
    }

    @Test fun paymentPicksCard() {
        val vm = AddPaymentViewModel(repository, handle()); show { AddPaymentScreen(vm, {}) }
        compose.onNodeWithText("Elige la tarjeta que pagaste").assertIsDisplayed()
        compose.onNodeWithText("BBVA México · 4821").performClick(); settle(); capture("payment_card")
        compose.onNodeWithText("Debes", substring = true).assertIsDisplayed()
    }

    @Test fun cardBack() {
        val vm = CardDetailViewModel(repository, mockk(relaxed = true), handle("cardId" to 1L))
        show { CardDetailScreen(vm, {}, {}, { _, _ -> }, { _, _, _ -> }) }
        compose.onNode(SemanticsMatcher("Ver fechas y límite") { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Ver fechas y límite" }).performClick(); settle(); capture("card_back")
        compose.onNodeWithText("Día 12").assertIsDisplayed()
    }
}

/** Lo que llegó con la versión 2.3. */
class FeatureRenderTest : ScreenRenderer() {
    private fun withExtras() = repository.also { repo ->
        val purchases = SampleData.transactions + SampleData.doubled
        val payments = SampleData.payments + SampleData.refund
        every { repo.getAllTransactions() } returns flowOf(purchases)
        every { repo.getAllPayments() } returns flowOf(payments)
        every { repo.getTransactionById(any()) } answers { flowOf(purchases.find { it.id == firstArg() }) }
        every { repo.getTransactionsByCard(any()) } answers { flowOf(purchases.filter { it.cardId == firstArg() }) }
        every { repo.getPaymentsByCard(any()) } answers { flowOf(payments.filter { it.cardId == firstArg() }) }
    }

    private fun future(dark: Boolean) {
        val vm = FutureViewModel(repository, SampleData.planning())
        show(dark) { FutureScreen(vm, {}, {}, { _, _ -> }) }
        compose.onNodeWithContentDescription("Precio").performTextInput("18000"); settle()
        compose.onNodeWithText("${'$'}1,500.00 al mes").assertExists()
    }

    @Test @Config(qualifiers = "w411dp-h2000dp-xhdpi") fun future() { future(true); capture("future") }

    @Test @Config(qualifiers = "w411dp-h2000dp-xhdpi") fun futureLight() { future(false); capture("future_light") }

    @Test fun adviceSheet() {
        show { AdviceCard(SampleData.plan.advice, Modifier) {} }
        compose.onNodeWithText("Hoy te conviene pagar con").performClick(); settle(); capture("advice_sheet")
    }

    @Test @Config(qualifiers = "w411dp-h1500dp-xhdpi") fun statement() {
        val vm = StatementViewModel(withExtras(), SampleData.planning(), handle("cardId" to 1L))
        show { StatementScreen(vm, {}, {}) }
        compose.onNodeWithContentDescription("«Pago para no generar intereses» de tu banco").performTextInput("100"); settle(); capture("statement")
        compose.onNodeWithText("de diferencia", substring = true).assertExists()
    }

    @Test @Config(qualifiers = TALL) fun duplicateDetail() {
        val vm = TransactionDetailViewModel(withExtras(), handle("cardId" to 2L, "transactionId" to 14L))
        show { TransactionDetailScreen(vm, {}, { _, _ -> }, { _, _, _ -> }, { _, _ -> }) }; capture("duplicate_detail")
        compose.onNodeWithText("¿Te cobraron dos veces?").assertExists()
    }

    @Test @Config(qualifiers = TALL) fun refundedDetail() {
        val vm = TransactionDetailViewModel(withExtras(), handle("cardId" to 2L, "transactionId" to 4L))
        show(dark = false) { TransactionDetailScreen(vm, {}, { _, _ -> }, { _, _, _ -> }, { _, _ -> }) }; capture("refunded_detail")
        compose.onNodeWithText("Te devolvieron").assertExists()
    }

    @Test fun refundForm() {
        val vm = AddPaymentViewModel(withExtras(), handle("cardId" to 2L, "transactionId" to 4L, "refund" to true))
        show { AddPaymentScreen(vm, {}) }; capture("refund_form")
        compose.onNodeWithText("Te pueden devolver hasta ${'$'}4,000.00").assertExists()
    }

    @Test fun cashbackForm() {
        val vm = AddPaymentViewModel(withExtras(), handle("refund" to true)); show { AddPaymentScreen(vm, {}) }
        compose.onNodeWithText("Bonificación").performClick(); settle(); capture("cashback_form")
        compose.onNodeWithContentDescription("Registrar bonificación").assertExists()
    }

    @Test @Config(qualifiers = "w411dp-h1500dp-xhdpi") fun purchaseExtras() {
        val vm = AddTransactionViewModel(repository, handle()); show { AddTransactionScreen(vm, {}) }
        compose.onNodeWithText("Te conviene", substring = true).performClick(); settle()
        compose.onNodeWithText("Buena elección").assertExists()
        compose.onNodeWithText("Etiquetas u otra divisa").performClick()
        compose.onNodeWithContentDescription("Etiquetas").performTextInput("Viaje "); compose.onNodeWithText("Pagué en otra divisa").performClick()
        compose.onNodeWithContentDescription("Importe en USD").performTextInput("10"); settle(); capture("purchase_extras")
        // El último tipo de cambio usado propone los pesos.
        assertEquals("184.83", vm.uiState.value.amount)
        assertEquals(listOf("viaje"), vm.uiState.value.tags)
    }

    @Test @Config(qualifiers = "w411dp-h1900dp-xhdpi") fun cardForm() {
        val vm = AddEditCardViewModel(repository, mockk(relaxed = true), handle("cardId" to 1L)); show { AddEditCardScreen(vm, {}, isEdit = true) }; capture("card_form")
    }

    @Test fun merchants() {
        show { MerchantsContent(listOf(MerchantRule("merpago fonda lupita", "Doña Lupita", "Comida y Bebidas"), MerchantRule("upr", "Uber", "Transporte")), {}, {}) }
        capture("merchants")
    }

    @Test fun movementsWithTag() {
        val vm = AllTransactionsViewModel(withExtras(), handle("query" to "#viaje"))
        show { AllTransactionsScreen(vm, {}, showBack = true) }; capture("movements_tag")
        compose.onNodeWithText("Total de 1 compra").assertExists()
    }

    @Test @Config(qualifiers = TALL) fun settingsWithoutPermission() {
        every { preferences.bankNotificationsEnabled } returns flowOf(true)
        val vm = SettingsViewModel(repository, RuntimeEnvironment.getApplication(), mockk(relaxed = true))
        show { SettingsScreen(vm, {}, {}, {}, {}, preferences) }; capture("settings_no_access")
        compose.onNodeWithText("Falta el permiso de Android. Tócalo para darlo.").assertExists().performClick()
        compose.onNodeWithText("Abrir permisos").performClick()
        // La decisión no espera a volver: con el permiso dado ya queda encendida.
        io.mockk.coVerify { preferences.setBankNotificationsEnabled(true) }
    }
}

/** Lo que trajo el diseño de la versión 2.4. */
class BrandRenderTest : ScreenRenderer() {
    private fun celebrate(dark: Boolean) = show(dark) {
        Celebration("¡En ceros!", "Pagaste ${'$'}2,867.25 y Oro diario quedó sin deuda.", CardTone.of(cardColor("blue_electric")), {}, {})
    }

    @Test fun celebration() { celebrate(true); capture("celebration"); compose.onNodeWithText("Deshacer").assertIsDisplayed() }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 1.3f) fun celebrationSmall() {
        celebrate(false); capture("celebration_small")
        compose.onNodeWithText("Qué paz").assertIsDisplayed()
    }

    @Test fun payLight() {
        val vm = AddPaymentViewModel(repository, handle("cardId" to 3L)); show(dark = false) { AddPaymentScreen(vm, {}) }
        compose.onNodeWithText("Todo").performClick(); settle(); capture("pay_light")
    }

    @Test @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 1.3f) fun paySmall() {
        val vm = AddPaymentViewModel(repository, handle("cardId" to 1L)); show(dark = false) { AddPaymentScreen(vm, {}) }
        capture("pay_small"); compose.onNodeWithContentDescription("Registrar pago").assertIsDisplayed()
    }

    @Test fun nothingYet() {
        val vm = AllTransactionsViewModel(SampleData.repository(empty = true).also {
            every { it.getAllTransactions() } returns flowOf(emptyList()); every { it.getAllPayments() } returns flowOf(emptyList())
        })
        show(dark = false) { AllTransactionsScreen(vm, {}, onAddPurchase = {}) }; capture("movements_empty")
        compose.onNodeWithContentDescription("Nada por aquí").assertIsDisplayed()
    }

    @Test fun homeEmptyLight() {
        val vm = CardsViewModel(SampleData.repository(empty = true), preferences, mockk(relaxed = true))
        show(dark = false) { MainScaffold(MainTab.HOME, {}) { HomeScreen(vm, {}, {}) } }; capture("home_empty_light")
    }

    @Test fun lockLight() { show(dark = false) { BiometricLockScreen({}) }; capture("lock_light") }

    @Test fun onboardingLight() { show(dark = false) { OnboardingScreen {} }; capture("onboarding_light") }

    @Test fun themeLight() { show(dark = false, accent = accentColorFromName("VIOLET")) { ThemeSettingsScreen(preferences, {}) }; capture("theme_light") }

    /** Cuatro tarjetas del mismo color y montos largos: cada una se distingue y todo cabe. */
    @Test @Config(qualifiers = "w360dp-h1100dp-xhdpi") fun repeatedColorsAndLongAmounts() {
        val cards = (1L..4L).map { SampleData.cards[0].copy(id = it, cardNickname = "Azul número $it", creditLimit = 9_000_000.0) }
        every { repository.getAllCards() } returns flowOf(cards)
        every { repository.getAllTransactions() } returns flowOf(cards.map {
            SampleData.transactions[0].copy(id = it.id, cardId = it.id, amount = 1_234_567.89 * it.id, isInstallment = false, installmentMonths = 0)
        })
        every { repository.getAllPayments() } returns flowOf(emptyList())
        val vm = CardsViewModel(repository, preferences, mockk(relaxed = true))
        show(dark = false) { HomeScreen(vm, {}, {}) }; capture("home_repeated")
    }
}

/** Teléfono acostado y letra al doble: nada truena, y lo que hace falta para terminar sigue a la vista. */
class TightRenderTest : ScreenRenderer() {
    private fun home() = CardsViewModel(repository, preferences, mockk(relaxed = true))
    private fun pay() = AddPaymentViewModel(repository, handle("cardId" to 1L))

    @Test @Config(qualifiers = LANDSCAPE) fun landscapeHome() {
        val vm = home(); show(dark = false) { MainScaffold(MainTab.HOME, {}) { HomeScreen(vm, {}, {}) } }; capture("land_home")
    }

    @Test @Config(qualifiers = LANDSCAPE) fun landscapeAnalysis() {
        val vm = home(); show(dark = false) { AnalysisScreen(vm, {}, {}) }; capture("land_analysis")
    }

    /** Dentro de una ventana queda todavía menos alto. */
    @Test @Config(qualifiers = "w640dp-h260dp-land-xhdpi") fun landscapeOverview() {
        val vm = home(); show(dark = false) { HomeScreen(vm, {}, {}) }
        compose.onNodeWithText("Debes en total", substring = true).performClick(); settle(); capture("land_overview")
        compose.onNodeWithText("Panorama financiero").assertIsDisplayed()
    }

    @Test @Config(qualifiers = LANDSCAPE) fun landscapePay() {
        val vm = pay(); show(dark = false) { AddPaymentScreen(vm, {}) }; capture("land_pay")
        compose.onNodeWithContentDescription("Registrar pago").assertIsDisplayed()
        compose.onNodeWithContentDescription("Tecla 1").assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription("Monto: ${'$'}1 pesos").assertIsDisplayed()
    }

    @Test @Config(qualifiers = LANDSCAPE) fun landscapeCelebration() {
        show { Celebration("¡En ceros!", "Pagaste ${'$'}2,867.25.", CardTone.of(cardColor("blue_electric")), {}, {}) }; capture("land_celebration")
        compose.onNodeWithText("Qué paz").assertIsDisplayed()
    }

    @Test @Config(fontScale = 2f) fun hugeTextPay() {
        val vm = pay(); show(dark = false) { AddPaymentScreen(vm, {}) }; capture("huge_pay")
        compose.onNodeWithContentDescription("Registrar pago").assertIsDisplayed()
        compose.onNodeWithText("Debes", substring = true).assertIsDisplayed()
    }

    @Test @Config(fontScale = 2f) fun hugeTextHome() {
        val vm = home(); show(dark = false) { MainScaffold(MainTab.HOME, {}) { HomeScreen(vm, {}, {}) } }; capture("huge_home")
    }

    @Test fun lockProblem() {
        show(dark = false) { BiometricLockScreen({}, "Este teléfono no tiene PIN, patrón ni huella. Ponle uno para volver a entrar.", "Abrir ajustes del teléfono", canUnlock = false) }
        capture("lock_problem")
    }

    /** Girar el teléfono con los filtros a medio elegir no los borra. */
    @Test fun filtersSurviveRotation() {
        val tester = StateRestorationTester(compose)
        tester.setContent { SolanceAppTheme(darkTheme = true) { FilterBottomSheet(AllTransactionFilters(), SampleData.cards, listOf("Transporte", "Salud"), {}) } }
        settle()
        compose.onNodeWithText("Transporte").performScrollTo().performClick()
        tester.emulateSavedInstanceStateRestore()
        settle()
        compose.onNodeWithText("Transporte").assertIsSelected()
    }

    /** Un peso no es lo mismo que la mitad de un centavo. */
    @Test fun oneCentHasNoHalf() {
        every { repository.getAllTransactions() } returns flowOf(emptyList())
        every { repository.getTransactionsByCard(1) } returns flowOf(listOf(SampleData.transactions[0].copy(id = 1, cardId = 1, amount = 0.01, isInstallment = false, installmentMonths = 0)))
        every { repository.getPaymentsByCard(1) } returns flowOf(emptyList())
        io.mockk.coEvery { repository.calculateCardFinancialSnapshot(any(), any()) } returns
            com.example.solanceapp.utils.FinanceCalculator.calculate(SampleData.cards[0], listOf(SampleData.transactions[0].copy(id = 1, cardId = 1, amount = 0.01, isInstallment = false, installmentMonths = 0)), emptyList())
        val vm = pay(); show { AddPaymentScreen(vm, {}) }
        compose.onNodeWithText("La mitad").assertDoesNotExist()
    }
}

private const val LANDSCAPE = "w891dp-h411dp-land-xhdpi"

/** Compras repartidas, tarjetas adicionales y pagos de otras personas. */
class PeopleRenderTest : ScreenRenderer() {
    private fun shared() = SampleData.repository(cards = SampleData.sharedCards, transactions = SampleData.sharedPurchases, payments = SampleData.sharedPayments)

    @Test @Config(qualifiers = TALL) fun card() {
        val vm = CardDetailViewModel(shared(), mockk(relaxed = true), handle("cardId" to 2L))
        show { CardDetailScreen(vm, {}, {}, { _, _ -> }, { _, _, _ -> }) }; capture("people_card")
        compose.onNodeWithText("Tarjetas adicionales").performClick(); settle(); capture("people_additionals")
    }

    @Test @Config(qualifiers = TALL) fun cardLight() {
        val vm = CardDetailViewModel(shared(), mockk(relaxed = true), handle("cardId" to 2L))
        show(dark = false) { CardDetailScreen(vm, {}, {}, { _, _ -> }, { _, _, _ -> }) }; capture("people_card_light")
    }

    @Test @Config(qualifiers = TALL) fun installments() {
        val vm = TransactionDetailViewModel(shared(), handle("cardId" to 2L, "transactionId" to 3L))
        var paid: String? = null
        show { TransactionDetailScreen(vm, {}, { _, _ -> }, { _, _, person -> paid = person }, { _, _ -> }) }; capture("people_msi")
        compose.onAllNodesWithText("Papá").onFirst().performClick()
        assertEquals("Papá", paid)
        compose.onNodeWithText("Cambiar").performClick(); settle(); capture("people_sheet")
        // Ya puso dinero: no se puede quitar.
        compose.onAllNodesWithText("Papá").onLast().assertExists()
    }

    @Test fun reminder() {
        val repository = shared()
        val vm = TransactionDetailViewModel(repository, handle("cardId" to 3L, "transactionId" to 6L))
        val saved = mutableListOf<Reminder?>()
        coEvery { repository.setReminder(6L, captureNullable(saved)) } returns Unit
        show { TransactionDetailScreen(vm, {}, { _, _ -> }, { _, _, _ -> }, { _, _ -> }) }
        compose.onNodeWithContentDescription("Recordármelo").performClick(); settle(); capture("reminder_sheet")
        compose.onNodeWithText("Hora").performClick(); settle(); capture("reminder_time")
        compose.onNodeWithText("Aceptar").performClick(); settle()
        compose.onNodeWithText("Otra fecha").performClick(); settle(); capture("reminder_date")
        compose.onNodeWithText("Cancelar").performClick(); settle()
        compose.onNodeWithText("Repetir cada semana").performClick()
        compose.onNodeWithText("Listo").performClick(); settle()
        val tomorrow = java.time.LocalDate.now().plusDays(1).atTime(10, 0)
        assertEquals(listOf<Reminder?>(Reminder(tomorrow, weekly = true, until = Reminder.Until.PEOPLE)), saved)
    }

    /** Con los avisos apagados se puede cambiar o quitar el que ya estaba. */
    @Test fun reminderWithoutPermission() {
        val saved = mutableListOf<Reminder?>(null)
        show {
            val card = SampleData.sharedCards[1]
            Column {
                ReminderRow(Reminder(java.time.LocalDateTime.of(2026, 12, 28, 10, 0)), emptyList(), CardTone.of(cardFill(card)), allowed = false, onEdit = {})
                ReminderSheet(card, Reminder(java.time.LocalDate.now().plusDays(1).atTime(10, 0)), emptyList(), 10.0, false, { saved += it }, {}, allowed = false)
            }
        }
        capture("reminder_off")
        compose.onNodeWithText("Los avisos de Solance están apagados").assertExists()
        compose.onNodeWithText("Quitar recordatorio").performClick()
        assertEquals(2, saved.size)
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi") fun narrowPhone() {
        val card = SampleData.sharedCards[1]
        show { ReminderSheet(card, null, emptyList(), 10.0, false, {}, {}) }
        compose.onNodeWithText("Hora").performClick(); settle(); capture("narrow_time")
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi") fun narrowSplit() {
        show { SplitSheet("|50;Papá|30;Ana Sofía|20", 12_345.67, listOf("Papá", "Ana Sofía"), emptySet(), {}, {}) }; capture("narrow_split")
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi", fontScale = 1.2f) fun narrowSplitBigAmount() {
        var stored: String? = null
        show { SplitSheet("|50;Papá|50", 1_234_567.89, emptyList(), emptySet(), { stored = it }, {}) }; capture("narrow_split_amount")
        // Un nombre que no sirve se avisa; no se cierra como si nada.
        compose.onNodeWithText("Persona").performScrollTo().performClick(); settle()
        compose.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("yo"); settle()
        compose.onNodeWithText("Listo").performScrollTo().performClick(); settle()
        assertEquals(null, stored)
        compose.onNodeWithText("Escribe el nombre de la otra persona.").assertExists()
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi", fontScale = 1.6f) fun largeSplit() {
        show { SplitSheet("|50;Papá|30;Ana Sofía|20", 12_345.67, listOf("Papá", "Ana Sofía"), emptySet(), {}, {}) }; capture("narrow_split_large")
    }

    @Test fun wholePurchaseIsSomeoneElses() {
        var stored = ""
        show { SplitSheet("", 2_000.0, emptyList(), emptySet(), { stored = it }, {}) }
        compose.onNodeWithText("Mamá").performClick(); settle()
        compose.onNodeWithText("Listo").performClick(); settle()
        assertEquals("Mamá|1", stored)
        // Con los botones también se llega al 100%, y de vuelta.
        compose.onNodeWithText("Tú").performClick(); settle()
        repeat(10) { compose.onNodeWithContentDescription("Subir Mamá").performClick() }; settle(); capture("split_whole_steps")
        compose.onNodeWithContentDescription("Subir Mamá").assertIsNotEnabled()
        compose.onNodeWithText("Listo").performClick(); settle()
        assertEquals("Mamá|100", stored)
        compose.onNodeWithContentDescription("Bajar Mamá").performClick(); settle()
        compose.onNodeWithText("Listo").performClick(); settle()
        assertEquals("|5;Mamá|95", stored)
    }

    /** Quien se escribe una vez se queda como opción, y se puede quitar. */
    @Test fun frequentPeople() {
        var people by androidx.compose.runtime.mutableStateOf(com.example.solanceapp.data.model.FrequentPeople())
        var stored = ""
        show {
            androidx.compose.runtime.CompositionLocalProvider(com.example.solanceapp.ui.components.LocalPeopleBook provides com.example.solanceapp.ui.components.PeopleBook(people) { people = it(people) }) {
                SplitSheet("", 2_000.0, emptyList(), emptySet(), { stored = it }, {})
            }
        }
        capture("split_presets")
        compose.onNodeWithText("Persona").performClick(); settle()
        compose.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("Tía Lupita"); settle()
        compose.onNodeWithText("Listo").performScrollTo().performClick(); settle()
        assertEquals("Tía Lupita|1", stored)
        assertEquals(listOf("Tía Lupita"), people.saved)
        compose.onNodeWithContentDescription("Editar la lista").performScrollTo().performClick(); settle(); capture("split_edit")
        compose.onNodeWithContentDescription("Quitar a Pareja de la lista").performClick(); settle()
        compose.onNodeWithText("Terminar").performClick(); settle()
        assertEquals(0, compose.onAllNodesWithText("Pareja").fetchSemanticsNodes().size)
    }

    @Test fun fullSplit() {
        val names = List(com.example.solanceapp.data.model.Split.MAX_PEOPLE) { "P$it" }
        var stored: String? = null
        show { SplitSheet(com.example.solanceapp.data.model.Split.equal(names), 100.0, emptyList(), emptySet(), { stored = it }, {}) }
        compose.onNodeWithText("Persona").performScrollTo().performClick(); settle()
        compose.onNode(androidx.compose.ui.test.hasSetTextAction()).performTextInput("Papá"); settle()
        compose.onNodeWithText("Listo").performScrollTo().performClick(); settle()
        assertEquals("La hoja sigue abierta con lo escrito", null, stored)
        compose.onNode(androidx.compose.ui.test.hasSetTextAction() and hasText("Papá")).assertExists()
    }

    @Test @Config(qualifiers = TALL) fun reminderSet() {
        val monday = java.time.LocalDate.now().plusDays(1).atTime(10, 0)
        fun marked(id: Long, reminder: Reminder) = SampleData.repository(cards = SampleData.sharedCards, payments = SampleData.sharedPayments,
            transactions = SampleData.sharedPurchases.map { if (it.id == id) it.copy(reminder = reminder.format()) else it })
        val vm = TransactionDetailViewModel(marked(3L, Reminder(monday, true, Reminder.Until.PEOPLE)), handle("cardId" to 2L, "transactionId" to 3L))
        show { TransactionDetailScreen(vm, {}, { _, _ -> }, { _, _, _ -> }, { _, _ -> }) }; capture("reminder_set")
        compose.onNodeWithContentDescription("Recordármelo").assertDoesNotExist()
        compose.onNodeWithText("Recordarle a Papá").performClick(); settle(); capture("reminder_edit")
        compose.onNodeWithText("Quitar recordatorio").assertExists()
    }

    @Test @Config(qualifiers = TALL) fun reminderOwn() {
        val purchases = SampleData.transactions.map { if (it.id == 5L) it.copy(reminder = Reminder(java.time.LocalDate.now().plusDays(20).atTime(18, 30)).format()) else it }
        val vm = TransactionDetailViewModel(SampleData.repository(transactions = purchases), handle("cardId" to 3L, "transactionId" to 5L))
        show(dark = false) { TransactionDetailScreen(vm, {}, { _, _ -> }, { _, _, _ -> }, { _, _ -> }) }; capture("reminder_own_set")
        compose.onNodeWithText("Recordármelo").performClick(); settle(); capture("reminder_own_sheet")
    }

    @Test @Config(qualifiers = TALL) fun four() {
        val vm = TransactionDetailViewModel(shared(), handle("cardId" to 3L, "transactionId" to 6L))
        show(dark = false) { TransactionDetailScreen(vm, {}, { _, _ -> }, { _, _, _ -> }, { _, _ -> }) }; capture("people_four")
    }

    @Test fun payment() {
        val vm = AddPaymentViewModel(shared(), handle("cardId" to 2L, "transactionId" to 3L, "person" to "Papá"))
        show { AddPaymentScreen(vm, {}) }; capture("people_payment")
        compose.onNodeWithText("Pago de Papá").assertExists()
        compose.onNodeWithText("Me lo dio a mí").performClick(); settle()
        assertEquals(true, vm.uiState.value.toMe)
    }

    @Test fun form() {
        val vm = AddTransactionViewModel(shared(), handle("cardId" to 2L))
        show { AddTransactionScreen(vm, {}) }
        vm.updateAmount("1200"); vm.updateDescription("Restaurante"); settle()
        compose.onNodeWithText("¿De quién es?").performScrollTo().performClick(); settle()
        // Un toque y es toda de Papá; para compartirla se agrega «Tú».
        compose.onNodeWithText("Papá").performClick(); settle(); capture("people_form_whole")
        compose.onNodeWithText("Toda es de Papá. Si tú pones una parte, toca «Tú».").assertExists()
        compose.onNodeWithText("Tú").performClick(); compose.onNodeWithText("Luis").performClick(); settle(); capture("people_form")
        compose.onNodeWithContentDescription("Subir Papá").performClick(); settle()
        compose.onNodeWithText("Listo").performClick(); settle(); capture("people_form_done")
        assertEquals("|33;Papá|35;Luis|32", vm.uiState.value.split)
    }

    @Test @Config(qualifiers = TALL) fun person() {
        val vm = com.example.solanceapp.viewmodel.PersonViewModel(household(), handle("name" to "Papá"))
        var paid: Pair<Long, String>? = null
        show { com.example.solanceapp.ui.screens.PersonScreen(vm, {}, { _, _ -> }, { card, name -> paid = card to name }) }; capture("person")
        compose.onAllNodesWithText("Registrar un pago").onFirst().performClick()
        assertEquals(1L to "Papá", paid)
        compose.onNodeWithText("Mandar resumen").performClick(); settle()
        @Suppress("DEPRECATION") val sent = org.robolectric.Shadows.shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity
            ?.getParcelableExtra<android.content.Intent>(android.content.Intent.EXTRA_INTENT)?.getStringExtra(android.content.Intent.EXTRA_TEXT)
        println("RESUMEN $sent"); assertEquals(true, sent!!.startsWith("Hola, Papá."))
    }

    @Test @Config(qualifiers = "w411dp-h3900dp-xhdpi") fun manyPeopleOweYou() {
        val base = SampleData.sharedPurchases.first()
        val repository = SampleData.repository(cards = SampleData.sharedCards,
            transactions = List(7) { base.copy(id = 100L + it, amount = 100.0 * (it + 1), split = "Persona $it|1", date = System.currentTimeMillis()) })
        val vm = CardsViewModel(repository, preferences, mockk(relaxed = true))
        show { AnalysisScreen(vm, {}, {}, budgets = emptyList(), onOpenBudgets = {}, projection = SampleData.plan.projection, actions = AnalysisActions({}, {}, {})) }
        compose.onNodeWithText("Persona 0").assertDoesNotExist(); capture("analysis_many_people")
        compose.onNodeWithText("Ver a las 7 personas").performClick(); settle()
        compose.onNodeWithText("Persona 0").assertExists()
    }

    @Test fun personLight() {
        val vm = com.example.solanceapp.viewmodel.PersonViewModel(household(), handle("name" to "Papá"))
        show(dark = false) { com.example.solanceapp.ui.screens.PersonScreen(vm, {}, { _, _ -> }, { _, _ -> }) }; capture("person_light")
    }

    @Test @Config(qualifiers = "w360dp-h740dp-xhdpi", fontScale = 1.6f) fun personLarge() {
        val vm = com.example.solanceapp.viewmodel.PersonViewModel(household(), handle("name" to "Papá"))
        show { com.example.solanceapp.ui.screens.PersonScreen(vm, {}, { _, _ -> }, { _, _ -> }) }; capture("person_large")
    }

    @Test fun personSettled() {
        val vm = com.example.solanceapp.viewmodel.PersonViewModel(household(), handle("name" to "Hermana"))
        show { com.example.solanceapp.ui.screens.PersonScreen(vm, {}, { _, _ -> }, { _, _ -> }) }; capture("person_settled")
        compose.onNodeWithText("Están a mano").assertExists()
    }

    private fun household() = SampleData.repository(cards = SampleData.sharedCards, payments = SampleData.sharedPayments,
        transactions = SampleData.sharedPurchases.map { when (it.id) { 1L -> it.copy(split = "Papá|1"); 2L -> it.copy(split = "|1;Papá|1"); else -> it } })

    @Test fun lists() {
        val vm = AllTransactionsViewModel(shared())
        show { AllTransactionsScreen(vm, {}) }; capture("people_movements")
        vm.updateFilters(vm.uiState.value.filters.copy(searchQuery = "papá")); settle()
        assertEquals(setOf(3L, 4L), vm.uiState.value.filteredTransactions.map { it.transaction.id }.toSet())
    }
}
