package com.example.solanceapp.viewmodel

import androidx.lifecycle.SavedStateHandle
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddPaymentViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var repository: FinanceRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        repository = mockk(relaxed = true)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `missing payment in edit route cannot create a replacement payment`() = runTest {
        val cardId = 1L
        val paymentId = 99L
        val card = CreditCard(
            id = cardId,
            cardNickname = "Prueba",
            cardType = CardType.VISA,
            bankType = BankType.BBVA,
            lastFourDigits = "1234",
            creditLimit = 10_000.0,
            cutoffDay = 15,
            paymentDueDay = 20,
        )
        every { repository.getCardById(cardId) } returns flowOf(card)
        every { repository.getTransactionsByCard(cardId) } returns flowOf(emptyList())
        every { repository.getPaymentsByCard(cardId) } returns flowOf(emptyList())
        every { repository.getPaymentById(paymentId) } returns flowOf(null)
        coEvery { repository.calculateCardFinancialSnapshot(cardId, any()) } returns
            mockk<CardFinancialSnapshot>(relaxed = true)

        val viewModel = AddPaymentViewModel(
            repository,
            SavedStateHandle(mapOf("cardId" to cardId, "paymentId" to paymentId)),
        )
        dispatcher.scheduler.advanceUntilIdle()

        viewModel.updateAmount("100.00")
        viewModel.savePayment()
        dispatcher.scheduler.advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isSaved)
        assertNotNull(viewModel.uiState.value.error)
        coVerify(exactly = 0) { repository.savePaymentAtomic(any()) }
    }
}
