package com.example.solanceapp.viewmodel

import androidx.lifecycle.SavedStateHandle
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.DetectedPurchase
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.RecurringExpense
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.preferences.CardSortOption
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.data.repository.PlanningRepository
import com.example.solanceapp.utils.FinanceCalculator
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** Lo que cambió en las pantallas de la versión 2.1. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlanningViewModelsTest {
    private val dispatcher = StandardTestDispatcher()
    private val finance = mockk<FinanceRepository>(relaxed = true)
    private val planning = mockk<PlanningRepository>(relaxed = true)
    private val daily = CreditCard(1, "Diaria", CardType.VISA, BankType.BBVA, "1234", 10_000.0, 15, 5)
    private val travel = daily.copy(id = 2, cardNickname = "Viajes", lastFourDigits = "5678")

    private fun daysAgo(days: Long) = LocalDate.now().minusDays(days).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun handle(vararg args: Pair<String, Any?>) = SavedStateHandle(mapOf(*args))

    private fun stub(cards: List<CreditCard>, transactions: List<Transaction> = emptyList(), payments: List<Payment> = emptyList()) {
        every { finance.getAllCards() } returns flowOf(cards)
        every { finance.getAllTransactions() } returns flowOf(transactions)
        every { finance.getAllPayments() } returns flowOf(payments)
        every { finance.getCardById(any()) } answers { flowOf(cards.find { it.id == firstArg() }) }
        every { finance.getTransactionsByCard(any()) } answers { flowOf(transactions.filter { it.cardId == firstArg() }) }
        every { finance.getPaymentsByCard(any()) } answers { flowOf(payments.filter { it.cardId == firstArg() }) }
        coEvery { finance.calculateCardFinancialSnapshot(any(), any()) } answers {
            FinanceCalculator.calculate(cards.first { it.id == firstArg() }, transactions.filter { it.cardId == firstArg() }, payments.filter { it.cardId == firstArg() })
        }
    }

    @Before fun setup() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun `the week groups purchases by day and compares with the previous one`() = runTest(dispatcher) {
        stub(listOf(daily), listOf(
            Transaction(1, 1, "Café", 50.0, date = daysAgo(1)), Transaction(2, 1, "Pan", 30.0, date = daysAgo(1)),
            Transaction(3, 1, "Cine", 200.0, date = daysAgo(6)), Transaction(4, 1, "Antes", 100.0, date = daysAgo(7)),
        ))
        val preferences = mockk<UserPreferencesRepository>(relaxed = true) {
            every { cardSortOptionFlow } returns flowOf(CardSortOption.ADDED)
            every { hideAmountsFlow } returns flowOf(false)
        }
        val vm = CardsViewModel(finance, preferences, mockk(relaxed = true))
        advanceUntilIdle()
        val week = vm.uiState.value.week
        assertEquals(7, week.days.size)
        assertEquals(LocalDate.now(), week.days.last().date)
        assertEquals(80.0, week.days[5].total, 0.0)
        assertEquals(listOf("Pan", "Café"), week.days[5].items.map { it.transaction.description })
        assertEquals(280.0, week.total, 0.0)
        assertEquals(100.0, week.previousTotal, 0.0)

        vm.selectMonth(YearMonth.now().minusMonths(1))
        advanceUntilIdle()
        assertTrue(!vm.uiState.value.dashboard.isCurrentMonth)
        vm.selectMonth(YearMonth.now().plusMonths(1))
        advanceUntilIdle()
        assertTrue("No se puede avanzar más allá de hoy", vm.uiState.value.dashboard.isCurrentMonth)
    }

    @Test fun `payment history covers every card and respects filters`() = runTest(dispatcher) {
        stub(listOf(daily, travel), listOf(Transaction(9, 2, "Hotel", 900.0, date = daysAgo(3))), listOf(
            Payment(1, 1, null, 300.0, daysAgo(2)), Payment(2, 2, 9, 400.0, daysAgo(1)),
        ))
        val vm = AllTransactionsViewModel(finance)
        advanceUntilIdle()
        assertEquals(listOf(2L, 1L), vm.uiState.value.filteredPayments.map { it.payment.id })
        assertEquals(700.0, vm.uiState.value.paymentsTotal, 0.0)
        vm.updateFilters(AllTransactionFilters(selectedCardId = 1))
        advanceUntilIdle()
        assertEquals(300.0, vm.uiState.value.paymentsTotal, 0.0)
        vm.updateFilters(AllTransactionFilters(searchQuery = "hotel", selectedCategory = "Salud"))
        advanceUntilIdle()
        assertEquals("La categoría no se aplica a los pagos", listOf(2L), vm.uiState.value.filteredPayments.map { it.payment.id })
    }

    @Test fun `a payment without a card asks for one`() = runTest(dispatcher) {
        stub(listOf(daily, travel), listOf(Transaction(9, 2, "Hotel", 900.0, date = daysAgo(3))))
        val vm = AddPaymentViewModel(finance, handle())
        advanceUntilIdle()
        vm.updateAmount("900")
        vm.savePayment()
        advanceUntilIdle()
        assertEquals("Elige la tarjeta que pagaste", vm.uiState.value.error)
        vm.clearError()
        vm.selectCard(travel)
        advanceUntilIdle()
        assertEquals(900.0, vm.uiState.value.cardOutstandingBalance, 0.0)
        val saved = slot<Payment>()
        coEvery { finance.savePaymentAtomic(capture(saved)) } returns 1L
        vm.savePayment()
        advanceUntilIdle()
        assertEquals(2L, saved.captured.cardId)
        assertTrue(vm.uiState.value.isSaved)
    }

    @Test fun `reviewing a detected purchase fills the form and closes it`() = runTest(dispatcher) {
        stub(listOf(daily, travel))
        coEvery { planning.detected(5) } returns DetectedPurchase(5, 300.0, merchant = "Liverpool", category = "Ropa y Accesorios", cardId = 2,
            cardLastDigits = "5678", bankName = "BBVA", installmentMonths = 3, postedAt = daysAgo(1))
        coEvery { planning.saveReviewed(5, any()) } returns true
        val vm = AddTransactionViewModel(finance, handle("detectedId" to 5L), planning)
        advanceUntilIdle()
        vm.uiState.value.let {
            assertTrue(it.isDetected)
            assertEquals("Liverpool", it.description)
            assertEquals(2L, it.selectedCardId)
            assertEquals(3, it.installmentMonths)
            assertEquals(daysAgo(1), it.transactionDate)
        }
        vm.saveTransaction()
        advanceUntilIdle()
        assertNull(vm.uiState.value.error)
        coVerify(exactly = 1) { planning.saveReviewed(5, match { it.amount == 300.0 && it.cardId == 2L }) }
    }

    @Test fun `the category follows the merchant until it is chosen by hand`() = runTest(dispatcher) {
        stub(listOf(daily))
        val vm = AddTransactionViewModel(finance, handle("cardId" to 1L))
        advanceUntilIdle()
        vm.updateDescription("Netflix")
        assertEquals("Suscripciones", vm.uiState.value.category)
        vm.updateCategory("Regalos")
        vm.updateDescription("Uber")
        assertEquals("Regalos", vm.uiState.value.category)
    }

    @Test fun `subscription form validates before saving`() = runTest(dispatcher) {
        stub(listOf(daily, travel))
        val vm = SubscriptionViewModel(planning, finance, handle())
        advanceUntilIdle()
        vm.save()
        assertEquals("Ingresa un monto válido", vm.uiState.value.error)
        vm.updateAmount("129")
        vm.updateName("Spotify")
        vm.save()
        assertEquals("Elige la tarjeta donde se cobra", vm.uiState.value.error)
        vm.selectCard(travel)
        vm.save()
        vm.save()
        advanceUntilIdle()
        val saved = slot<RecurringExpense>()
        coVerify(exactly = 1) { planning.saveRecurring(capture(saved)) }
        assertEquals(2L, saved.captured.cardId)
        assertTrue(vm.uiState.value.isSaved)
    }

    @Test fun `a suggestion can be accepted again after deleting the subscription`() = runTest(dispatcher) {
        stub(listOf(daily), listOf(3L, 33L, 63L).mapIndexed { index, days ->
            Transaction(index + 1L, 1, "Netflix", 249.0, category = "Suscripciones", date = daysAgo(days))
        })
        val recurring = MutableStateFlow(emptyList<RecurringExpense>())
        every { planning.pending } returns flowOf(emptyList())
        every { planning.budgets } returns flowOf(emptyList())
        every { planning.savedDetections } returns flowOf(emptyList())
        every { planning.recurring } returns recurring
        coEvery { planning.saveRecurring(any()) } answers { recurring.value = recurring.value + firstArg<RecurringExpense>() }
        val preferences = mockk<UserPreferencesRepository>(relaxed = true) {
            every { dismissedSuggestionsFlow } returns flowOf(emptySet())
            every { dismissedAlertsFlow } returns flowOf(emptySet())
            every { lastBackupFlow } returns flowOf(0L)
        }
        val viewModel = PlanningViewModel(planning, finance, preferences, dispatcher)
        advanceUntilIdle()

        val suggestion = viewModel.uiState.value.suggestions.single()
        viewModel.acceptSuggestion(suggestion)
        viewModel.acceptSuggestion(suggestion)
        advanceUntilIdle()
        assertEquals("Un segundo toque no crea otra igual", 1, recurring.value.size)

        recurring.value = emptyList()
        advanceUntilIdle()
        viewModel.acceptSuggestion(viewModel.uiState.value.suggestions.single())
        advanceUntilIdle()
        assertEquals(1, recurring.value.size)
    }

    @Test fun `losing the permission to read notices is said at home until it returns or is given up`() = runTest(dispatcher) {
        stub(listOf(daily))
        every { planning.pending } returns flowOf(emptyList())
        every { planning.budgets } returns flowOf(emptyList())
        every { planning.savedDetections } returns flowOf(emptyList())
        every { planning.recurring } returns flowOf(emptyList())
        val wanted = MutableStateFlow(true)
        val preferences = mockk<UserPreferencesRepository>(relaxed = true) {
            every { dismissedSuggestionsFlow } returns flowOf(emptySet())
            every { dismissedAlertsFlow } returns flowOf(emptySet())
            every { lastBackupFlow } returns flowOf(0L)
            every { bankNotificationsEnabled } returns wanted
            coEvery { setBankNotificationsEnabled(any()) } answers { wanted.value = firstArg() }
        }
        var allowed = false
        val access = mockk<com.example.solanceapp.utils.NotificationAccess> { every { granted() } answers { allowed } }
        val vm = PlanningViewModel(planning, finance, preferences, dispatcher, access)
        fun alerts(): List<HomeAlert> { advanceUntilIdle(); return vm.uiState.value.alerts }
        assertEquals(listOf(HomeAlert.Detection), alerts())

        allowed = true; vm.onResume()
        assertEquals(emptyList<HomeAlert>(), alerts())
        allowed = false; vm.onResume()
        vm.dismissAlert(alerts().single())
        assertEquals(emptyList<HomeAlert>(), alerts())
        assertEquals(false, wanted.value)
    }
}
