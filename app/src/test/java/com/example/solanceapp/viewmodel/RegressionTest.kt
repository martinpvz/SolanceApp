package com.example.solanceapp.viewmodel

import com.example.solanceapp.data.rates.DollarTable
import com.example.solanceapp.data.rates.DollarRates
import com.example.solanceapp.data.model.Cashback
import com.example.solanceapp.data.model.RewardKind
import com.example.solanceapp.data.model.Reward
import androidx.lifecycle.SavedStateHandle
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.notification.NotificationHelper
import com.example.solanceapp.utils.BillingPeriodUtils
import com.example.solanceapp.utils.FinanceCalculator
import com.example.solanceapp.utils.FormatUtils
import com.example.solanceapp.utils.MoneyMath
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.CompletableDeferred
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.TimeZone

/** Un caso por cada error corregido en la auditoría de la versión 2.0. */
@OptIn(ExperimentalCoroutinesApi::class)
class RegressionTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = mockk<FinanceRepository>(relaxed = true)
    private val reminders = mockk<NotificationHelper>(relaxed = true)
    private val card = CreditCard(1, "Diaria", CardType.VISA, BankType.BBVA, "1234", 10_000.0, 15, 5)

    private fun daysAgo(days: Long) = LocalDate.now().minusDays(days).atTime(12, 0)
        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun stub(transactions: List<Transaction>, payments: List<Payment> = emptyList()) {
        every { repository.getAllCards() } returns flowOf(listOf(card))
        every { repository.getCardById(1) } returns flowOf(card)
        every { repository.getTransactionsByCard(1) } returns flowOf(transactions)
        every { repository.getPaymentsByCard(1) } returns flowOf(payments)
        every { repository.getPaymentsByTransaction(any()) } returns flowOf(emptyList())
        transactions.forEach { every { repository.getTransactionById(it.id) } returns flowOf(it) }
        coEvery { repository.calculateCardFinancialSnapshot(any(), any()) } returns
            FinanceCalculator.calculate(card, transactions, payments)
    }

    private fun handle(vararg args: Pair<String, Any?>) = SavedStateHandle(mapOf(*args))

    @Before fun setup() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun `editar una compra de hace mas de un anio conserva su fecha`() = runTest(dispatcher) {
        val old = Transaction(9, 1, "Refrigerador", 5_000.0, date = daysAgo(600))
        stub(listOf(old))
        val vm = AddTransactionViewModel(repository, handle("cardId" to 1L, "transactionId" to 9L))
        advanceUntilIdle()

        assertEquals(old.date, vm.uiState.value.transactionDate)
        assertTrue(old.date in vm.uiState.value.selectedPeriod!!.let { it.startDate..it.endDate })
        val saved = slot<Transaction>()
        coEvery { repository.updateTransaction(capture(saved)) } returns Unit
        vm.saveTransaction()
        advanceUntilIdle()
        assertEquals(old.date, saved.captured.date)
    }

    @Test fun `una compra normal se puede convertir a MSI al editarla`() = runTest(dispatcher) {
        stub(listOf(Transaction(9, 1, "Televisor", 3_000.0, date = daysAgo(1))))
        val vm = AddTransactionViewModel(repository, handle("cardId" to 1L, "transactionId" to 9L))
        advanceUntilIdle()
        vm.toggleInstallment(true)
        assertEquals(3, vm.uiState.value.installmentMonths)
        assertEquals(1_000.0, vm.uiState.value.installmentMonthlyAmount, 0.0)
        assertEquals("3000", vm.uiState.value.amount)
    }

    @Test fun `un doble toque registra una sola compra`() = runTest(dispatcher) {
        stub(emptyList())
        val vm = AddTransactionViewModel(repository, handle("cardId" to 1L))
        advanceUntilIdle()
        vm.updateDescription("Café")
        vm.updateAmount("50")
        vm.saveTransaction()
        vm.saveTransaction()
        advanceUntilIdle()
        vm.saveTransaction()
        advanceUntilIdle()
        coVerify(exactly = 1) { repository.insertTransaction(any()) }
    }

    @Test fun `un doble toque registra una sola tarjeta`() = runTest(dispatcher) {
        coEvery { repository.insertCard(any()) } returns 1L
        val vm = AddEditCardViewModel(repository, reminders, handle())
        vm.updateCardNickname("Diaria"); vm.updateLastFourDigits("1234"); vm.updateCreditLimit("1000")
        vm.updateCutoffDay("15"); vm.updatePaymentDueDay("5")
        vm.saveCard()
        vm.saveCard()
        advanceUntilIdle()
        coVerify(exactly = 1) { repository.insertCard(any()) }
    }

    @Test fun `una tarjeta con millas se guarda como se configuro y se vuelve a abrir igual`() = runTest(dispatcher) {
        val saved = slot<CreditCard>()
        coEvery { repository.insertCard(capture(saved)) } returns 1L
        val vm = AddEditCardViewModel(repository, reminders, handle())
        vm.updateCardNickname("Viajera"); vm.updateLastFourDigits("1234"); vm.updateCreditLimit("1000"); vm.updateCutoffDay("15"); vm.updatePaymentDueDay("5")
        vm.updateRewardKind(RewardKind.MILES); vm.saveCard(); advanceUntilIdle()
        assertEquals("Escribe cuántas millas te da", vm.uiState.value.error)
        vm.updateRate(Cashback.BASE, "2"); vm.updateRate("Viajes", "3"); vm.updateProgram("MileagePlus"); vm.setRewardsInstallments(true)
        vm.setPerDollar(false); vm.saveCard(); advanceUntilIdle()
        assertEquals("Escribe por cada cuántos pesos te dan millas", vm.uiState.value.error)
        vm.setPerDollar(true); vm.saveCard(); advanceUntilIdle()
        val reward = Reward(RewardKind.MILES, mapOf(Cashback.BASE to 2.0, "Viajes" to 3.0), "MileagePlus", 0.0, dollars = true, installments = true)
        assertEquals(reward, saved.captured.reward); assertEquals("", saved.captured.cashback)

        every { repository.getCardById(1) } returns flowOf(saved.captured.copy(id = 1))
        val edit = AddEditCardViewModel(repository, reminders, handle("cardId" to 1L)); advanceUntilIdle()
        assertEquals(listOf(RewardKind.MILES, mapOf(Cashback.BASE to "2", "Viajes" to "3"), "MileagePlus", true, "", true), edit.uiState.value.run { listOf(rewardKind, rates, program, perDollar, every, rewardsInstallments) })
        // Al pasar a cashback, dos millas no se vuelven 2%.
        edit.updateRewardKind(null); edit.updateRewardKind(RewardKind.MILES)
        assertEquals("«Nada» sin querer no borra", "MileagePlus" to "2", edit.uiState.value.run { program to rates[Cashback.BASE] })
        edit.updateRewardKind(null); edit.updateRewardKind(RewardKind.CASHBACK); assertTrue(edit.uiState.value.rates.isEmpty())
        edit.saveCard(); assertEquals("Escribe qué porcentaje te regresa", edit.uiState.value.error)
        edit.updateRate(Cashback.BASE, "150"); assertTrue("Más de 100% no existe", edit.uiState.value.rates.isEmpty())
        edit.updateRewardKind(RewardKind.POINTS); edit.updateRate(Cashback.BASE, "150"); edit.updateEvery("0"); edit.saveCard()
        assertEquals("Revisa el tipo de cambio, o déjalo vacío para usar el de cada día", edit.uiState.value.error)
        edit.setPerDollar(false); edit.updateEvery("1000"); edit.updateThousandWorth("9999999"); edit.saveCard()
        assertEquals("Revisa cuánto valen 1,000 puntos", edit.uiState.value.error)
    }

    @Test fun `el consejo se actualiza al llegar el dolar y al pasar la compra a meses`() = runTest(dispatcher) {
        val miles = card.copy(id = 2, rewards = "MILES|A|0|1|900|0|*=2")
        stub(emptyList())
        every { repository.getAllCards() } returns flowOf(listOf(card.copy(id = 1, cashback = "*=1"), miles))
        every { repository.getAllPayments() } returns flowOf(emptyList())
        val rates = DollarRates()
        val vm = AddTransactionViewModel(repository, handle(), rates = rates); advanceUntilIdle()
        assertEquals(1L, vm.uiState.value.advice.first().card.id)
        rates.set(DollarTable(mapOf(20_000L to 20.0))); advanceUntilIdle()
        assertEquals("2 por dólar valen 9 de cada 100", 2L, vm.uiState.value.advice.first().card.id)
        vm.toggleInstallment(true); advanceUntilIdle()
        assertTrue("A meses ninguna de las dos da", vm.uiState.value.advice.all { it.reward == null })
    }

    @Test fun `editar un cargo futuro no libera credito que no estaba usado`() = runTest(dispatcher) {
        val future = Transaction(9, 1, "Hotel", 4_000.0, date = daysAgo(-10))
        stub(listOf(Transaction(1, 1, "Muebles", 7_000.0, date = daysAgo(3)), future))
        val vm = AddTransactionViewModel(repository, handle("cardId" to 1L, "transactionId" to 9L))
        advanceUntilIdle()
        assertEquals(3_000.0, vm.uiState.value.availableCredit, 0.0)
    }

    @Test fun `la tarjeta solo se reporta borrada cuando la base termino`() = runTest(dispatcher) {
        val cards = MutableStateFlow<CreditCard?>(card)
        stub(emptyList())
        every { repository.getCardById(1) } returns cards
        val finish = CompletableDeferred<Unit>()
        coEvery { repository.deleteCard(any()) } coAnswers { finish.await(); cards.value = null }
        val vm = CardDetailViewModel(repository, reminders, handle("cardId" to 1L))
        advanceUntilIdle()

        vm.deleteCard(card)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isDeleted)
        finish.complete(Unit)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isDeleted)
        assertNull(vm.uiState.value.error)
    }

    @Test fun `si falla el borrado se avisa y se restauran los recordatorios`() = runTest(dispatcher) {
        stub(emptyList())
        coEvery { repository.deleteCard(any()) } throws IllegalStateException("disco lleno")
        val vm = CardDetailViewModel(repository, reminders, handle("cardId" to 1L))
        advanceUntilIdle()
        vm.deleteCard(card)
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isDeleted)
        assertTrue(vm.uiState.value.error!!.contains("disco lleno"))
        coVerify { reminders.scheduleNotification(card) }
    }

    @Test fun `el historial muestra todos los pagos y no se queda cargando`() = runTest(dispatcher) {
        val payments = listOf(Payment(1, 1, null, 100.0, daysAgo(900)), Payment(2, 1, null, 200.0, daysAgo(0)))
        stub(emptyList(), payments)
        val vm = PaymentHistoryViewModel(repository, handle("cardId" to 1L))
        advanceUntilIdle()
        vm.selectPeriod(null)
        assertEquals(2, vm.uiState.value.filteredPayments.size)

        every { repository.getCardById(7) } returns flowOf(null)
        every { repository.getPaymentsByCard(7) } returns flowOf(emptyList())
        every { repository.getTransactionsByCard(7) } returns flowOf(emptyList())
        val missing = PaymentHistoryViewModel(repository, handle("cardId" to 7L))
        advanceUntilIdle()
        assertFalse(missing.uiState.value.isLoading)
        assertNotNull(missing.uiState.value.error)
    }

    @Test fun `la busqueda ignora acentos y mayusculas`() = runTest(dispatcher) {
        every { repository.getAllTransactions() } returns
            flowOf(listOf(Transaction(1, 1, "Café de olla", 60.0), Transaction(2, 1, "Gasolina", 700.0)))
        every { repository.getAllCards() } returns flowOf(listOf(card))
        every { repository.getAllPayments() } returns flowOf(emptyList())
        val vm = AllTransactionsViewModel(repository)
        advanceUntilIdle()
        vm.updateFilters(AllTransactionFilters(searchQuery = "CAFE"))
        advanceUntilIdle()
        assertEquals(listOf(1L), vm.uiState.value.filteredTransactions.map { it.transaction.id })
        assertEquals(60.0, vm.uiState.value.totalAmount, 0.0)
    }

    @Test fun `las fechas siguen la zona horaria actual del telefono`() {
        val original = TimeZone.getDefault()
        try {
            val instant = ZonedDateTime.of(2026, 1, 1, 3, 0, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            assertEquals("01/01/2026", FormatUtils.formatShortDate(instant))
            TimeZone.setDefault(TimeZone.getTimeZone("America/Mexico_City"))
            assertEquals("31/12/2025", FormatUtils.formatShortDate(instant))
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test fun `la mensualidad directa coincide con el reparto completo`() {
        for (total in listOf(0.01, 0.05, 100.0, 999.99, 24_999.0)) for (months in listOf(3, 7, 12, 48)) {
            val split = MoneyMath.splitInstallments(total, months)
            split.forEachIndexed { index, amount ->
                assertEquals(amount, MoneyMath.installmentAmount(total, months, index + 1), 0.0)
            }
        }
    }

    @Test fun `el recordatorio de pago dice cuanto y cuando`() {
        val due = LocalDate.of(2027, 1, 2).atTime(23, 59).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val (title, text) = NotificationHelper.paymentText("Oro", due, 389.9, days = 3)
        assertEquals("Pago de Oro: en 3 días", title)
        assertTrue(text, text.contains("$389.90") && text.contains("2 de enero"))
        assertTrue(NotificationHelper.paymentText("Oro", due, 0.0, days = 1).second.contains("no tienes saldo"))
        // Con los montos ocultos o el bloqueo encendido, el recordatorio no dice cuánto.
        assertFalse(NotificationHelper.paymentText("Oro", due, null, days = 3).second.contains("$"))
        assertFalse(NotificationHelper.cutoffText("Oro", due, null, days = 3).second.contains("$"))
        assertTrue(BillingPeriodUtils.daysUntil(System.currentTimeMillis()) == 0)
    }

    @Test fun `una tarjeta rebasada deja corregir la compra pero no subirla`() = runTest(dispatcher) {
        val purchase = Transaction(9, 1, "Hotel", 4_000.0, date = daysAgo(2))
        stub(listOf(Transaction(1, 1, "Muebles", 7_000.0, date = daysAgo(3)), purchase))
        val vm = AddTransactionViewModel(repository, handle("cardId" to 1L, "transactionId" to 9L))
        advanceUntilIdle()
        assertEquals("Le caben 3,000 y pesa 4,000", 3_000.0, vm.uiState.value.availableCredit, 0.0)
        vm.updateAmount("4100")
        vm.saveTransaction()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.error)
        vm.clearError()
        vm.updateAmount("4000")
        vm.updateNotes("Factura pedida")
        vm.updateTagDraft("viaje")
        vm.saveTransaction()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isSaved)
        // La etiqueta a medio escribir también se guarda.
        coVerify { repository.updateTransaction(match { it.notes == "Factura pedida" && it.tags == "viaje" && it.amount == 4_000.0 }) }
    }

    @Test fun `el limite rebasado dice por cuanto`() = runTest(dispatcher) {
        stub(listOf(Transaction(1, 1, "Muebles", 12_000.0, date = daysAgo(3))))
        val vm = AddTransactionViewModel(repository, handle("cardId" to 1L))
        advanceUntilIdle()
        assertEquals(-2_000.0, vm.uiState.value.availableCredit, 0.0)
    }
}
