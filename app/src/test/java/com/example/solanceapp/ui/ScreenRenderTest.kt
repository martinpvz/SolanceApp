package com.example.solanceapp.ui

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
import androidx.compose.ui.test.performTouchInput
import com.example.solanceapp.ui.components.ExpenseActionsHost
import com.example.solanceapp.ui.theme.SolViolet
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
import com.example.solanceapp.ui.theme.SolCyan
import com.example.solanceapp.ui.theme.SolLime
import com.example.solanceapp.ui.theme.SolMagenta
import com.example.solanceapp.ui.theme.SolanceAppTheme
import com.example.solanceapp.viewmodel.*
import io.mockk.mockk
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

    protected fun show(dark: Boolean = true, accent: Color = SolLime, content: @Composable () -> Unit) {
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
        show(accent = SolCyan) { MainScaffold(MainTab.HOME, {}) { HomeScreen(vm, {}, {}) } }; capture("home_tabs")
    }

    @Test fun homeHiddenAmounts() {
        every { preferences.hideAmountsFlow } returns flowOf(true)
        val vm = viewModel(); show { HomeScreen(vm, {}, {}) }; capture("home_hidden")
    }

    @Test @Config(qualifiers = TALL) fun homeFull() {
        val vm = viewModel(); show { HomeScreen(vm, {}, {}) }; capture("home_full")
    }

    @Test @Config(qualifiers = TALL) fun homeLight() {
        val vm = viewModel(); show(dark = false) { HomeScreen(vm, {}, {}) }; capture("home_light")
    }

    @Test @Config(qualifiers = "w411dp-h2600dp-xhdpi") fun homeWithPlan() {
        val vm = viewModel()
        show(accent = SolViolet) { MainScaffold(MainTab.HOME, {}) { HomeScreen(vm, {}, {}, plan = SampleData.plan) } }; capture("home_plan")
    }

    @Test @Config(qualifiers = TALL) fun homeWeekDay() {
        val vm = viewModel(); show { HomeScreen(vm, {}, {}) }
        compose.onNode(hasContentDescription("${'$'}94.00", substring = true) or hasContentDescription("${'$'}1,378.35", substring = true)).performClick()
        settle(); capture("home_week_day")
    }

    @Test fun addMenu() {
        val vm = viewModel(); show { MainScaffold(MainTab.HOME, {}) { HomeScreen(vm, {}, {}) } }
        compose.onNodeWithContentDescription("Agregar").performClick(); settle(); capture("add_menu")
        compose.onNodeWithText("Suscripción").assertIsDisplayed()
    }

    @Test @Config(qualifiers = TALL) fun analysisPastMonth() {
        val vm = viewModel(); show { AnalysisScreen(vm, {}, {}) }
        compose.onNodeWithContentDescription("Mes anterior").performClick(); settle(); capture("analysis_past")
        compose.onNodeWithText("Tu posición actual").assertDoesNotExist()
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

    @Test fun homeSwipe() {
        val vm = viewModel(); val actions = ExpenseActionsViewModel(repository, preferences)
        show { ExpenseActionsHost(actions) { HomeScreen(vm, {}, {}) } }
        val list = compose.onNode(hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
        list.performScrollToNode(hasText("Tu semana"))
        val rows = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
        rows[0].performTouchInput { down(center); moveBy(Offset(60f, 0f)); moveBy(Offset(300f, 0f)) }
        settle(); capture("home_swipe_pay"); rows[0].performTouchInput { cancel() }
        rows[1].performTouchInput { down(center); moveBy(Offset(-60f, 0f)); moveBy(Offset(-90f, 0f)) }
        settle(); capture("home_swipe_delete"); rows[1].performTouchInput { cancel() }
    }

    @Test fun homeEmpty() {
        val vm = CardsViewModel(SampleData.repository(empty = true), preferences, mockk(relaxed = true))
        show { HomeScreen(vm, {}, {}) }; capture("home_empty")
    }

    @Test @Config(qualifiers = "w411dp-h3900dp-xhdpi") fun analysis() {
        val vm = viewModel(); show { AnalysisScreen(vm, {}, {}, budgets = SampleData.plan.budgets, onOpenBudgets = {}) }; capture("analysis")
    }
}

class LightRenderTest : ScreenRenderer() {
    @Test @Config(qualifiers = "w411dp-h3900dp-xhdpi") fun analysis() {
        val vm = CardsViewModel(repository, preferences, mockk(relaxed = true))
        show(dark = false, accent = SolCyan) { AnalysisScreen(vm, {}, {}) }; capture("analysis_light")
    }

    @Test @Config(qualifiers = TALL) fun cardDetail() {
        val vm = CardDetailViewModel(repository, mockk(relaxed = true), handle("cardId" to 1L))
        show(dark = false) { CardDetailScreen(vm, {}, {}, {}, { _, _, _ -> }) }; capture("card_detail_light")
    }

    @Test fun movements() {
        val vm = AllTransactionsViewModel(repository)
        show(dark = false, accent = SolMagenta) { AllTransactionsScreen(vm, {}) }; capture("movements_light")
    }

    @Test fun addTransaction() {
        val vm = AddTransactionViewModel(repository, handle())
        show(dark = false) { AddTransactionScreen(vm, {}) }; capture("add_transaction_light")
    }
}

class DetailRenderTest : ScreenRenderer() {
    @Test @Config(qualifiers = TALL) fun cardDetail() {
        val vm = CardDetailViewModel(repository, mockk(relaxed = true), handle("cardId" to 1L))
        show { CardDetailScreen(vm, {}, {}, {}, { _, _, _ -> }) }; capture("card_detail")
    }

    @Test @Config(qualifiers = TALL) fun transactionDetail() {
        val vm = TransactionDetailViewModel(repository, handle("cardId" to 2L, "transactionId" to 3L))
        show { TransactionDetailScreen(vm, {}, { _, _ -> }, { _, _ -> }, { _, _ -> }) }; capture("transaction_detail")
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
        show(accent = SolViolet) { SubscriptionsContent(plan, {}, {}, {}, {}, {}) }; capture("subscriptions")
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
        show { CardDetailScreen(vm, {}, {}, {}, { _, _, _ -> }) }
        compose.onAllNodesWithText("Oro diario").onLast().performClick(); settle(); capture("card_back")
        compose.onNodeWithText("Día 12").assertIsDisplayed()
    }
}
