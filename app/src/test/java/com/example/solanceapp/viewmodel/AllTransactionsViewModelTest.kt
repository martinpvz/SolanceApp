package com.example.solanceapp.viewmodel

import app.cash.turbine.test
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.repository.FinanceRepository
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
class AllTransactionsViewModelTest {

    private lateinit var viewModel: AllTransactionsViewModel
    private lateinit var repository: FinanceRepository
    
    private val testDispatcher = StandardTestDispatcher()

    private val mockCard1 = CreditCard(
        id = 1L,
        cardNickname = "Card 1",
        cardType = CardType.VISA,
        bankType = BankType.BBVA,
        lastFourDigits = "1111",
        creditLimit = 10000.0,
        cutoffDay = 15,
        paymentDueDay = 20
    )

    private val mockCard2 = CreditCard(
        id = 2L,
        cardNickname = "Card 2",
        cardType = CardType.MASTERCARD,
        bankType = BankType.SANTANDER,
        lastFourDigits = "2222",
        creditLimit = 15000.0,
        cutoffDay = 10,
        paymentDueDay = 25
    )

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        repository = mockk(relaxed = true)
        every { repository.getAllPayments() } returns flowOf(emptyList())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state is loading`() = runTest {
        // Given
        every { repository.getAllTransactions() } returns flowOf(emptyList())
        every { repository.getAllCards() } returns flowOf(emptyList())
        
        // When
        viewModel = AllTransactionsViewModel(repository)
        
        // Then
        viewModel.uiState.test {
            val state = awaitItem()
            assertTrue(state.isLoading)
        }
    }

    @Test
    fun `loads transactions with cards successfully`() = runTest {
        // Given
        val mockTransactions = listOf(
            Transaction(
                id = 1L,
                cardId = 1L,
                description = "Purchase 1",
                amount = 500.0,
                category = "Food",
                date = System.currentTimeMillis()
            ),
            Transaction(
                id = 2L,
                cardId = 2L,
                description = "Purchase 2",
                amount = 1000.0,
                category = "Shopping",
                date = System.currentTimeMillis()
            )
        )
        
        every { repository.getAllTransactions() } returns flowOf(mockTransactions)
        every { repository.getAllCards() } returns flowOf(listOf(mockCard1, mockCard2))
        
        // When
        viewModel = AllTransactionsViewModel(repository)
        testDispatcher.scheduler.advanceUntilIdle()
        
        // Then
        viewModel.uiState.test {
            val state = awaitItem()
            assertFalse(state.isLoading)
            assertEquals(2, state.allTransactions.size)
            assertEquals(2, state.filteredTransactions.size)
            assertEquals(1500.0, state.totalAmount, 0.01)
        }
    }

    @Test
    fun `filters transactions by card`() = runTest {
        // Given
        val mockTransactions = listOf(
            Transaction(
                id = 1L,
                cardId = 1L,
                description = "Card 1 Purchase",
                amount = 500.0,
                category = "Food",
                date = System.currentTimeMillis()
            ),
            Transaction(
                id = 2L,
                cardId = 2L,
                description = "Card 2 Purchase",
                amount = 1000.0,
                category = "Shopping",
                date = System.currentTimeMillis()
            )
        )
        
        every { repository.getAllTransactions() } returns flowOf(mockTransactions)
        every { repository.getAllCards() } returns flowOf(listOf(mockCard1, mockCard2))
        
        viewModel = AllTransactionsViewModel(repository)
        testDispatcher.scheduler.advanceUntilIdle()
        
        // When - Filter by card 1
        val filters = AllTransactionFilters(selectedCardId = 1L)
        viewModel.updateFilters(filters)
        testDispatcher.scheduler.advanceUntilIdle()
        
        // Then
        viewModel.uiState.test {
            val state = awaitItem()
            assertEquals(1, state.filteredTransactions.size)
            assertEquals("Card 1 Purchase", state.filteredTransactions[0].transaction.description)
            assertEquals(500.0, state.totalAmount, 0.01)
            assertTrue(state.hasActiveFilters)
        }
    }

    @Test
    fun `filters transactions by category`() = runTest {
        // Given
        val mockTransactions = listOf(
            Transaction(
                id = 1L,
                cardId = 1L,
                description = "Food Purchase",
                amount = 300.0,
                category = "Food",
                date = System.currentTimeMillis()
            ),
            Transaction(
                id = 2L,
                cardId = 1L,
                description = "Shopping Purchase",
                amount = 700.0,
                category = "Shopping",
                date = System.currentTimeMillis()
            )
        )
        
        every { repository.getAllTransactions() } returns flowOf(mockTransactions)
        every { repository.getAllCards() } returns flowOf(listOf(mockCard1))
        
        viewModel = AllTransactionsViewModel(repository)
        testDispatcher.scheduler.advanceUntilIdle()
        
        // When - Filter by Food category
        val filters = AllTransactionFilters(selectedCategory = "Food")
        viewModel.updateFilters(filters)
        testDispatcher.scheduler.advanceUntilIdle()
        
        // Then
        viewModel.uiState.test {
            val state = awaitItem()
            assertEquals(1, state.filteredTransactions.size)
            assertEquals("Food", state.filteredTransactions[0].transaction.category)
            assertEquals(300.0, state.totalAmount, 0.01)
        }
    }

    @Test
    fun `sorts transactions by amount descending`() = runTest {
        // Given
        val mockTransactions = listOf(
            Transaction(
                id = 1L,
                cardId = 1L,
                description = "Small Purchase",
                amount = 100.0,
                category = "Food",
                date = System.currentTimeMillis()
            ),
            Transaction(
                id = 2L,
                cardId = 1L,
                description = "Large Purchase",
                amount = 1000.0,
                category = "Shopping",
                date = System.currentTimeMillis()
            )
        )
        
        every { repository.getAllTransactions() } returns flowOf(mockTransactions)
        every { repository.getAllCards() } returns flowOf(listOf(mockCard1))
        
        viewModel = AllTransactionsViewModel(repository)
        testDispatcher.scheduler.advanceUntilIdle()
        
        // When - Sort by amount descending
        val filters = AllTransactionFilters(sortBy = SortOption.AMOUNT_DESC)
        viewModel.updateFilters(filters)
        testDispatcher.scheduler.advanceUntilIdle()
        
        // Then
        viewModel.uiState.test {
            val state = awaitItem()
            assertEquals(1000.0, state.filteredTransactions[0].transaction.amount, 0.01)
            assertEquals(100.0, state.filteredTransactions[1].transaction.amount, 0.01)
        }
    }

    @Test
    fun `clear filters resets to default`() = runTest {
        // Given
        val mockTransactions = listOf(
            Transaction(
                id = 1L,
                cardId = 1L,
                description = "Purchase",
                amount = 500.0,
                category = "Food",
                date = System.currentTimeMillis()
            )
        )
        
        every { repository.getAllTransactions() } returns flowOf(mockTransactions)
        every { repository.getAllCards() } returns flowOf(listOf(mockCard1))
        
        viewModel = AllTransactionsViewModel(repository)
        testDispatcher.scheduler.advanceUntilIdle()
        
        // Apply filter
        viewModel.updateFilters(AllTransactionFilters(selectedCardId = 1L))
        testDispatcher.scheduler.advanceUntilIdle()
        
        // When - Clear filters
        viewModel.clearFilters()
        testDispatcher.scheduler.advanceUntilIdle()
        
        // Then
        viewModel.uiState.test {
            val state = awaitItem()
            assertFalse(state.hasActiveFilters)
            assertEquals(AllTransactionFilters(), state.filters)
        }
    }

    @Test
    fun `handles empty transaction list`() = runTest {
        // Given
        every { repository.getAllTransactions() } returns flowOf(emptyList())
        every { repository.getAllCards() } returns flowOf(listOf(mockCard1))
        
        // When
        viewModel = AllTransactionsViewModel(repository)
        testDispatcher.scheduler.advanceUntilIdle()
        
        // Then
        viewModel.uiState.test {
            val state = awaitItem()
            assertTrue(state.allTransactions.isEmpty())
            assertEquals(0.0, state.totalAmount, 0.01)
        }
    }
}
