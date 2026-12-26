package com.example.solanceapp.viewmodel

import androidx.lifecycle.SavedStateHandle
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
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
import org.junit.Assert.assertEquals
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
    @Test fun `custom MSI amount stays stable through repository emissions and saving`() = runTest {
        val card = CreditCard(1,"Prueba",CardType.VISA,BankType.BBVA,"1234",10000.0,15,20)
        val tx = com.example.solanceapp.data.model.Transaction(id=1,cardId=1,description="MSI",amount=6304.0,isInstallment=true,installmentMonths=3,date=1L)
        val payments = kotlinx.coroutines.flow.MutableStateFlow<List<com.example.solanceapp.data.model.Payment>>(emptyList())
        every { repository.getCardById(1) } returns flowOf(card)
        every { repository.getTransactionById(1) } returns flowOf(tx)
        every { repository.getTransactionsByCard(1) } returns flowOf(listOf(tx))
        every { repository.getPaymentsByCard(1) } returns payments
        coEvery { repository.calculateCardFinancialSnapshot(1,any()) } returns mockk<CardFinancialSnapshot>(relaxed=true)
        val vm = AddPaymentViewModel(repository,SavedStateHandle(mapOf("cardId" to 1L,"transactionId" to 1L)))
        dispatcher.scheduler.advanceUntilIdle()
        vm.updateAmount("200")
        payments.value = listOf(com.example.solanceapp.data.model.Payment(id=1,cardId=1,transactionId=1,amount=50.0,date=2L))
        dispatcher.scheduler.advanceUntilIdle()
        org.junit.Assert.assertEquals("200",vm.uiState.value.amount)
        vm.setPaymentMode(PaymentMode.CUSTOM_AMOUNT)
        vm.updateCustomAmount("800")
        coEvery { repository.savePaymentAtomic(any()) } coAnswers {
            payments.value = payments.value + firstArg<com.example.solanceapp.data.model.Payment>().copy(id=2)
            kotlinx.coroutines.yield()
            org.junit.Assert.assertEquals("800",vm.uiState.value.amount)
            2L
        }
        vm.savePayment()
        vm.updateAmount("999")
        vm.savePayment()
        dispatcher.scheduler.advanceUntilIdle()
        org.junit.Assert.assertTrue(vm.uiState.value.isSaved)
        org.junit.Assert.assertEquals("800",vm.uiState.value.amount)
        coVerify(exactly=1) { repository.savePaymentAtomic(match { it.amount == 800.0 }) }
    }

    private val card = CreditCard(1, "Prueba", CardType.VISA, BankType.BBVA, "1234", 10_000.0, 15, 20)

    @Test fun `typing another amount for a purchase in months is no longer this month's payment`() = runTest {
        val tx = Transaction(id = 1, cardId = 1, description = "MSI", amount = 6_000.0, isInstallment = true, installmentMonths = 6, date = 1L)
        every { repository.getCardById(1) } returns flowOf(card)
        every { repository.getTransactionById(1) } returns flowOf(tx)
        every { repository.getTransactionsByCard(1) } returns flowOf(listOf(tx))
        every { repository.getPaymentsByCard(1) } returns flowOf(emptyList())
        coEvery { repository.calculateCardFinancialSnapshot(1, any()) } returns mockk<CardFinancialSnapshot>(relaxed = true)
        val vm = AddPaymentViewModel(repository, SavedStateHandle(mapOf("cardId" to 1L, "transactionId" to 1L)))
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals(PaymentMode.CURRENT_MONTH, vm.uiState.value.paymentMode)
        vm.updateAmount("250")
        assertEquals(PaymentMode.CUSTOM_AMOUNT, vm.uiState.value.paymentMode)
        assertEquals("250", vm.uiState.value.customAmount)
    }

    @Test fun `a balance that cannot be read is explained instead of closing the app`() = runTest {
        every { repository.getCardById(1) } returns flowOf(card)
        every { repository.getTransactionsByCard(1) } returns flowOf(emptyList())
        every { repository.getPaymentsByCard(1) } returns flowOf(emptyList())
        coEvery { repository.calculateCardFinancialSnapshot(1, any()) } throws IllegalStateException("La tarjeta ya no existe")
        val vm = AddPaymentViewModel(repository, SavedStateHandle(mapOf("cardId" to 1L)))
        dispatcher.scheduler.advanceUntilIdle()
        assertEquals("La tarjeta ya no existe", vm.uiState.value.error)
    }

    @Test fun `a payment that was just saved can be undone and the form stays as it was`() = runTest {
        val card = CreditCard(1, "Prueba", CardType.VISA, BankType.BBVA, "1234", 10_000.0, 15, 20)
        every { repository.getCardById(1) } returns flowOf(card)
        every { repository.getTransactionsByCard(1) } returns flowOf(emptyList())
        every { repository.getPaymentsByCard(1) } returns flowOf(emptyList())
        coEvery { repository.calculateCardFinancialSnapshot(1, any()) } returns mockk<CardFinancialSnapshot>(relaxed = true) { every { currentBalance } returns 500.0 }
        coEvery { repository.savePaymentAtomic(any()) } returns 77L
        val vm = AddPaymentViewModel(repository, SavedStateHandle(mapOf("cardId" to 1L)))
        dispatcher.scheduler.advanceUntilIdle()
        vm.undoPayment()
        dispatcher.scheduler.advanceUntilIdle()
        coVerify(exactly = 0) { repository.deletePaymentAndReconcile(any()) }

        vm.updateAmount("500")
        vm.savePayment()
        dispatcher.scheduler.advanceUntilIdle()
        org.junit.Assert.assertTrue(vm.uiState.value.isSaved && vm.uiState.value.canUndo)
        // Tocar dos veces no borra otra cosa.
        vm.undoPayment(); vm.undoPayment()
        org.junit.Assert.assertTrue("Mientras tanto no se puede salir", vm.uiState.value.isUndoing)
        dispatcher.scheduler.advanceUntilIdle()
        assertFalse(vm.uiState.value.isUndoing)
        coVerify(exactly = 1) { repository.deletePaymentAndReconcile(77L) }
        assertFalse(vm.uiState.value.isSaved)
        org.junit.Assert.assertEquals("500", vm.uiState.value.amount)
    }

    // --- Compras repartidas

    private fun shared(purchase: Transaction, payments: List<com.example.solanceapp.data.model.Payment> = emptyList(), person: String = "Papá"): AddPaymentViewModel {
        every { repository.getCardById(1) } returns flowOf(card)
        every { repository.getTransactionById(1) } returns flowOf(purchase)
        every { repository.getTransactionsByCard(1) } returns flowOf(listOf(purchase))
        every { repository.getPaymentsByCard(1) } returns flowOf(payments)
        coEvery { repository.calculateCardFinancialSnapshot(1, any()) } returns mockk<CardFinancialSnapshot>(relaxed = true)
        coEvery { repository.savePaymentAtomic(any()) } returns 5L
        return AddPaymentViewModel(repository, SavedStateHandle(mapOf("cardId" to 1L, "transactionId" to 1L, "person" to person)))
            .also { dispatcher.scheduler.advanceUntilIdle() }
    }
    private val yesterday = System.currentTimeMillis() - 86_400_000L

    @Test fun `someone's part is paid to the card in their name`() = runTest {
        val vm = shared(Transaction(id = 1, cardId = 1, description = "Súper", amount = 2_000.0, date = yesterday, split = "|1;Papá|1"))
        assertEquals(listOf("", "Papá"), vm.uiState.value.payers)
        assertEquals(1_000.0, vm.uiState.value.personOwes, 0.0)
        assertFalse(vm.uiState.value.toMe)
        vm.updateAmount("500"); vm.savePayment(); dispatcher.scheduler.advanceUntilIdle()
        coVerify { repository.savePaymentAtomic(match { it.person == "Papá" && it.amount == 500.0 && it.transactionId == 1L }) }
    }

    @Test fun `if you already paid it the money comes to you and never more than owed`() = runTest {
        coEvery { repository.receiveFrom(any(), any(), any(), any(), any()) } returns mapOf(1L to "|1;Papá|1")
        val vm = shared(Transaction(id = 1, cardId = 1, description = "Súper", amount = 2_000.0, date = yesterday, split = "|1;Papá|1"),
            listOf(com.example.solanceapp.data.model.Payment(1, 1, 1, 2_000.0, yesterday)))
        org.junit.Assert.assertTrue(vm.uiState.value.toMe)
        vm.updateAmount("1500"); vm.savePayment()
        assertEquals("Papá solo debe ${'$'}1,000.00", vm.uiState.value.error)
        vm.clearError(); vm.updateAmount("1000"); vm.savePayment(); dispatcher.scheduler.advanceUntilIdle()
        coVerify(exactly = 0) { repository.savePaymentAtomic(any()) }
        coVerify { repository.receiveFrom("Papá", 1, 1, 1_000.0, any()) }
        vm.undoPayment(); dispatcher.scheduler.advanceUntilIdle()
        coVerify { repository.restoreSplits(mapOf(1L to "|1;Papá|1")) }
    }

    @Test fun `in a purchase in months each one is offered their own month`() = runTest {
        val vm = shared(Transaction(id = 1, cardId = 1, description = "Laptop", amount = 12_000.0, date = yesterday, isInstallment = true, installmentMonths = 12, split = "|3;Papá|1"))
        assertEquals("250.00", vm.uiState.value.amount)
        vm.setPaymentMode(PaymentMode.PREPAY_MONTHS, 3)
        assertEquals("750.00", vm.uiState.value.amount)
        vm.selectPerson("")
        assertEquals("750.00" to PaymentMode.CURRENT_MONTH, vm.uiState.value.amount to vm.uiState.value.paymentMode)
        assertEquals(9_000.0, vm.uiState.value.personOwes, 0.0)
        vm.selectKind(com.example.solanceapp.data.model.PaymentKind.REFUND)
        assertEquals("12000.00", vm.uiState.value.amount)
        vm.savePayment(); dispatcher.scheduler.advanceUntilIdle()
        coVerify { repository.savePaymentAtomic(match { it.person == null }) }
    }
}
