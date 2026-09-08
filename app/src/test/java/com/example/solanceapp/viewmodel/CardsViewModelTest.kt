package com.example.solanceapp.viewmodel

import app.cash.turbine.test
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.preferences.CardSortOption
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.notification.NotificationHelper
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CardsViewModelTest {

    private lateinit var viewModel: CardsViewModel
    private lateinit var repository: FinanceRepository
    private lateinit var preferencesRepository: UserPreferencesRepository
    private lateinit var notificationHelper: NotificationHelper

    private val testDispatcher = StandardTestDispatcher()

    private fun card(
        id: Long = 1L,
        nickname: String = "Test",
        creditLimit: Double = 10_000.0,
    ) = CreditCard(
        id = id,
        cardNickname = nickname,
        cardType = CardType.VISA,
        bankType = BankType.BBVA,
        lastFourDigits = "1234",
        creditLimit = creditLimit,
        cutoffDay = 15,
        paymentDueDay = 20,
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        repository = mockk(relaxed = true)
        preferencesRepository = mockk(relaxed = true)
        notificationHelper = mockk(relaxed = true)

        every { preferencesRepository.cardSortOptionFlow } returns flowOf(CardSortOption.ADDED)
        every { repository.getAllTransactions() } returns flowOf(emptyList())
        every { repository.getAllPayments() } returns flowOf(emptyList())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun buildVm() = CardsViewModel(repository, preferencesRepository, notificationHelper)

    @Test
    fun `initial state is loading`() = runTest {
        every { repository.getAllCards() } returns flowOf(emptyList())

        viewModel = buildVm()

        viewModel.uiState.test {
            val state = awaitItem()
            assertTrue(state.isLoading)
            assertEquals(emptyList<CardWithStats>(), state.cards)
        }
    }

    @Test
    fun `loads cards with outstanding balance`() = runTest {
        val mockCard = card(id = 1L, nickname = "Test", creditLimit = 10_000.0)
        every { repository.getAllCards() } returns flowOf(listOf(mockCard))
        every { repository.getAllTransactions() } returns flowOf(
            listOf(Transaction(cardId = 1L, description = "Compra", amount = 3_000.0))
        )

        viewModel = buildVm()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.test {
            val state = awaitItem()
            assertFalse(state.isLoading)
            assertEquals(1, state.cards.size)
            val stats = state.cards.first()
            assertEquals(3_000.0, stats.outstandingBalance, 0.01)
            assertEquals(7_000.0, stats.availableCredit, 0.01)
            assertEquals(30f, stats.usagePercentage, 0.1f)
        }
    }

    @Test
    fun `handles empty card list`() = runTest {
        every { repository.getAllCards() } returns flowOf(emptyList())

        viewModel = buildVm()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.test {
            val state = awaitItem()
            assertFalse(state.isLoading)
            assertTrue(state.cards.isEmpty())
            assertNull(state.error)
        }
    }

    @Test
    fun `deleteCard cancels notifications and calls repository`() = runTest {
        val mockCard = card()
        every { repository.getAllCards() } returns flowOf(listOf(mockCard))
        coEvery { repository.deleteCard(any()) } returns Unit

        viewModel = buildVm()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.deleteCard(mockCard)
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify(timeout = 1000) { repository.deleteCard(mockCard) }
        coVerify(timeout = 1000) { notificationHelper.cancelNotifications(mockCard.id) }
    }

    @Test
    fun `sorts cards alphabetically when option changes`() = runTest {
        val cards = listOf(
            card(id = 1L, nickname = "Zulu"),
            card(id = 2L, nickname = "Alpha"),
        )
        every { repository.getAllCards() } returns flowOf(cards)
        coEvery { preferencesRepository.setCardSortOption(any()) } returns Unit

        viewModel = buildVm()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.setSortOption(CardSortOption.ALPHABETICAL)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.test {
            val state = awaitItem()
            assertEquals(CardSortOption.ALPHABETICAL, state.sortOption)
            assertEquals("Alpha", state.cards[0].card.cardNickname)
            assertEquals("Zulu", state.cards[1].card.cardNickname)
        }
    }

    @Test
    fun `usage percentage reflects outstanding balance`() = runTest {
        val mockCard = card(id = 1L, creditLimit = 10_000.0)
        every { repository.getAllCards() } returns flowOf(listOf(mockCard))
        every { repository.getAllTransactions() } returns flowOf(
            listOf(Transaction(cardId = 1L, description = "Compra", amount = 7_500.0))
        )

        viewModel = buildVm()
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiState.test {
            val state = awaitItem()
            val stats = state.cards.first()
            assertEquals(75f, stats.usagePercentage, 0.1f)
            assertEquals(2_500.0, stats.availableCredit, 0.01)
        }
    }
}
