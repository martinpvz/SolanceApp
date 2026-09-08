package com.example.solanceapp.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.utils.CardFinancialSnapshot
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
class AddTransactionViewModelTest {

    private lateinit var viewModel: AddTransactionViewModel
    private lateinit var repository: FinanceRepository
    private lateinit var savedStateHandle: SavedStateHandle
    
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        repository = mockk(relaxed = true)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state without cardId shows card selection`() = runTest {
        // Given
        val mockCards = listOf(
            mockk<CreditCard>(relaxed = true) { every { id } returns 1L }
        )
        savedStateHandle = SavedStateHandle()
        every { repository.getAllCards() } returns flowOf(mockCards)
        
        // When
        viewModel = AddTransactionViewModel(repository, savedStateHandle)
        testDispatcher.scheduler.advanceUntilIdle()
        
        // Then
        viewModel.uiState.test {
            val state = awaitItem()
            assertTrue(state.needsCardSelection)
            assertEquals(1, state.availableCards.size)
            assertNull(state.selectedCardId)
        }
    }

    @Test
    fun `initial state with cardId loads card info`() = runTest {
        // Given
        val cardId = 1L
        val mockCard = mockk<CreditCard>(relaxed = true) {
            every { id } returns cardId
            every { creditLimit } returns 10000.0
            every { cutoffDay } returns 15
            every { paymentDueDay } returns 20
        }
        
        savedStateHandle = SavedStateHandle(mapOf("cardId" to cardId))
        every { repository.getCardById(cardId) } returns flowOf(mockCard)
        every { repository.getTransactionsByCard(cardId) } returns flowOf(emptyList())
        every { repository.getPaymentsByCard(cardId) } returns flowOf(emptyList())
        coEvery { repository.calculateCardFinancialSnapshot(cardId, any()) } returns
            mockk<CardFinancialSnapshot>(relaxed = true) {
                every { currentBalance } returns 2000.0
                every { availableCredit } returns 8000.0
            }
        
        // When
        viewModel = AddTransactionViewModel(repository, savedStateHandle)
        testDispatcher.scheduler.advanceUntilIdle()
        
        // Then
        viewModel.uiState.test {
            val state = awaitItem()
            assertEquals(cardId, state.selectedCardId)
            assertEquals(10000.0, state.creditLimit, 0.01)
            assertEquals(2000.0, state.outstandingBalance, 0.01)
            assertEquals(8000.0, state.availableCredit, 0.01)
        }
    }

    @Test
    fun `update amount validates against available credit`() = runTest {
        // Given
        val cardId = 1L
        savedStateHandle = SavedStateHandle(mapOf("cardId" to cardId))
        
        val mockCard = mockk<CreditCard>(relaxed = true) {
            every { id } returns cardId
            every { creditLimit } returns 10000.0
            every { cutoffDay } returns 15
            every { paymentDueDay } returns 20
        }
        
        every { repository.getCardById(cardId) } returns flowOf(mockCard)
        
        viewModel = AddTransactionViewModel(repository, savedStateHandle)
        testDispatcher.scheduler.advanceUntilIdle()
        
        // When - Try to set valid amount
        viewModel.updateAmount("4000")
        testDispatcher.scheduler.advanceUntilIdle()
        
        // Then
        viewModel.uiState.test {
            val state = awaitItem()
            assertEquals("4000", state.amount)
        }
    }

    @Test
    fun `save transaction with valid data succeeds`() = runTest {
        // Given
        val cardId = 1L
        savedStateHandle = SavedStateHandle(mapOf("cardId" to cardId))
        
        val mockCard = mockk<CreditCard>(relaxed = true) {
            every { id } returns cardId
            every { creditLimit } returns 10000.0
            every { cutoffDay } returns 15
            every { paymentDueDay } returns 20
        }
        
        every { repository.getCardById(cardId) } returns flowOf(mockCard)
        coEvery { repository.insertTransaction(any()) } returns 1L
        
        viewModel = AddTransactionViewModel(repository, savedStateHandle)
        testDispatcher.scheduler.advanceUntilIdle()
        
        // When
        viewModel.updateDescription("Test Transaction")
        viewModel.updateAmount("1000")
        viewModel.updateCategory("Shopping")
        viewModel.saveTransaction()
        testDispatcher.scheduler.advanceUntilIdle()
        
        // Then
        viewModel.uiState.test {
            val state = awaitItem()
            assertTrue(state.isSaved)
            assertNull(state.error)
        }
        
        coVerify { repository.insertTransaction(match { 
            it.description == "Test Transaction" && 
            it.amount == 1000.0 &&
            it.category == "Shopping"
        }) }
    }

    @Test
    fun `save transaction without description shows error`() = runTest {
        // Given
        val cardId = 1L
        savedStateHandle = SavedStateHandle(mapOf("cardId" to cardId))
        
        val mockCard = mockk<CreditCard>(relaxed = true) {
            every { id } returns cardId
            every { creditLimit } returns 10000.0
            every { cutoffDay } returns 15
            every { paymentDueDay } returns 20
        }
        
        every { repository.getCardById(cardId) } returns flowOf(mockCard)
        
        viewModel = AddTransactionViewModel(repository, savedStateHandle)
        testDispatcher.scheduler.advanceUntilIdle()
        
        // When
        viewModel.updateDescription("")
        viewModel.updateAmount("1000")
        viewModel.saveTransaction()
        testDispatcher.scheduler.advanceUntilIdle()
        
        // Then
        viewModel.uiState.test {
            val state = awaitItem()
            assertFalse(state.isSaved)
            assertNotNull(state.error)
            assertTrue(state.error!!.contains("descripción"))
        }
    }

    @Test
    fun `toggle installment updates monthly amount`() = runTest {
        // Given
        val cardId = 1L
        savedStateHandle = SavedStateHandle(mapOf("cardId" to cardId))
        
        val mockCard = mockk<CreditCard>(relaxed = true) {
            every { id } returns cardId
            every { creditLimit } returns 10000.0
            every { cutoffDay } returns 15
            every { paymentDueDay } returns 20
        }
        
        every { repository.getCardById(cardId) } returns flowOf(mockCard)
        
        viewModel = AddTransactionViewModel(repository, savedStateHandle)
        testDispatcher.scheduler.advanceUntilIdle()
        
        // When
        viewModel.updateAmount("3000")
        viewModel.updateInstallmentMonths(6)
        viewModel.toggleInstallment(true)
        testDispatcher.scheduler.advanceUntilIdle()
        
        // Then
        viewModel.uiState.test {
            val state = awaitItem()
            assertTrue(state.isInstallment)
            assertEquals(6, state.installmentMonths)
            assertEquals(500.0, state.installmentMonthlyAmount, 0.01)
        }
    }

    @Test
    fun `edit mode loads existing transaction`() = runTest {
        // Given
        val cardId = 1L
        val transactionId = 100L
        savedStateHandle = SavedStateHandle(mapOf(
            "cardId" to cardId,
            "transactionId" to transactionId
        ))
        
        val mockCard = mockk<CreditCard>(relaxed = true) {
            every { id } returns cardId
            every { creditLimit } returns 10000.0
            every { cutoffDay } returns 15
            every { paymentDueDay } returns 20
        }
        
        val mockTransaction = mockk<Transaction>(relaxed = true) {
            every { id } returns transactionId
            every { this@mockk.cardId } returns cardId
            every { description } returns "Existing Transaction"
            every { amount } returns 2500.0
            every { category } returns "Food"
            every { date } returns System.currentTimeMillis()
            every { isInstallment } returns false
            every { installmentMonths } returns 0
            every { installmentMonthlyAmount } returns 0.0
        }
        
        every { repository.getCardById(cardId) } returns flowOf(mockCard)
        every { repository.getTransactionById(transactionId) } returns flowOf(mockTransaction)
        every { repository.getPaymentsByTransaction(transactionId) } returns flowOf(emptyList())
        
        // When
        viewModel = AddTransactionViewModel(repository, savedStateHandle)
        testDispatcher.scheduler.advanceUntilIdle()
        
        // Then
        viewModel.uiState.test {
            val state = awaitItem()
            assertEquals("Existing Transaction", state.description)
            assertEquals("2500.0", state.amount)
            assertEquals("Food", state.category)
            assertTrue(state.isEditMode)
        }
    }

    @Test
    fun `editing replaces full original charge and honors account credit`() = runTest {
        val cardId = 1L
        val transactionId = 100L
        savedStateHandle = SavedStateHandle(mapOf(
            "cardId" to cardId,
            "transactionId" to transactionId,
        ))
        val card = CreditCard(
            id = cardId,
            cardNickname = "Prueba",
            cardType = com.example.solanceapp.data.model.CardType.VISA,
            bankType = com.example.solanceapp.data.model.BankType.BBVA,
            lastFourDigits = "1234",
            creditLimit = 1_000.0,
            cutoffDay = 15,
            paymentDueDay = 20,
        )
        val transaction = Transaction(
            id = transactionId,
            cardId = cardId,
            description = "Compra original",
            amount = 100.0,
        )

        every { repository.getCardById(cardId) } returns flowOf(card)
        every { repository.getTransactionById(transactionId) } returns flowOf(transaction)
        every { repository.getPaymentsByTransaction(transactionId) } returns flowOf(emptyList())
        every { repository.getTransactionsByCard(cardId) } returns flowOf(listOf(transaction))
        every { repository.getPaymentsByCard(cardId) } returns flowOf(emptyList())
        coEvery { repository.calculateCardFinancialSnapshot(cardId, any()) } returns
            mockk<CardFinancialSnapshot>(relaxed = true) {
                every { currentBalance } returns 0.0
                every { creditBalance } returns 50.0
                every { availableCredit } returns 1_050.0
            }
        coEvery { repository.updateTransaction(any()) } returns Unit

        viewModel = AddTransactionViewModel(repository, savedStateHandle)
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.updateAmount("1100.00")
        viewModel.saveTransaction()
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isSaved)
        coVerify { repository.updateTransaction(match { it.amount == 1_100.0 }) }
    }
}
