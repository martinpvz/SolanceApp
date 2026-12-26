package com.example.solanceapp.viewmodel

import androidx.lifecycle.SavedStateHandle
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.PaymentKind
import com.example.solanceapp.data.model.RecurringExpense
import com.example.solanceapp.data.model.RecurringFrequency
import com.example.solanceapp.data.model.StatementCheck
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.model.WaiverPeriod
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.data.repository.PlanningRepository
import com.example.solanceapp.utils.BillingPeriodUtils
import com.example.solanceapp.utils.FinanceCalculator
import com.example.solanceapp.utils.ForeignCurrency
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Lo que cambió en las pantallas de la versión 2.3. */
@OptIn(ExperimentalCoroutinesApi::class)
class FeatureViewModelsTest {
    private val dispatcher = StandardTestDispatcher()
    private val finance = mockk<FinanceRepository>(relaxed = true)
    private val planning = mockk<PlanningRepository>(relaxed = true)
    private val card = CreditCard(1, "Diaria", CardType.VISA, BankType.BBVA, "1234", 10_000.0, 15, 5)
    private val zone = ZoneId.systemDefault()

    private fun millis(day: LocalDate) = day.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
    private fun daysAgo(days: Long) = millis(LocalDate.now().minusDays(days))
    private fun handle(vararg args: Pair<String, Any?>) = SavedStateHandle(mapOf(*args))

    private fun stub(cards: List<CreditCard>, transactions: List<Transaction> = emptyList(), payments: List<Payment> = emptyList(), checks: List<StatementCheck> = emptyList()) {
        every { finance.getAllCards() } returns flowOf(cards)
        every { finance.getAllTransactions() } returns flowOf(transactions)
        every { finance.getAllPayments() } returns flowOf(payments)
        every { finance.getCardById(any()) } answers { flowOf(cards.find { it.id == firstArg() }) }
        every { finance.getTransactionsByCard(any()) } answers { flowOf(transactions.filter { it.cardId == firstArg() }) }
        every { finance.getPaymentsByCard(any()) } answers { flowOf(payments.filter { it.cardId == firstArg() }) }
        coEvery { finance.calculateCardFinancialSnapshot(any(), any()) } answers {
            FinanceCalculator.calculate(cards.first { it.id == firstArg() }, transactions.filter { it.cardId == firstArg() }, payments.filter { it.cardId == firstArg() })
        }
        every { planning.recurring } returns flowOf(emptyList())
        every { planning.statementChecks(any()) } returns flowOf(checks)
    }

    @Before fun setup() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun `the simulator says the monthly payment and when it ends without saving anything`() = runTest(dispatcher) {
        stub(listOf(card), listOf(Transaction(1, 1, "Laptop", 6_000.0, date = daysAgo(1), isInstallment = true, installmentMonths = 6, installmentMonthlyAmount = 1_000.0)))
        val vm = FutureViewModel(finance, planning, dispatcher)
        advanceUntilIdle()
        assertNull(vm.uiState.value.simulation)

        vm.updateAmount("18000")
        advanceUntilIdle()
        val result = vm.uiState.value.simulation!!
        assertEquals(1_500.0, result.monthly, 0.0)
        assertEquals("Doce pagos ocupan once meses después del primero", result.firstMonth.plusMonths(11), result.lastMonth)
        assertEquals(result.before + 1_500.0, result.after, 0.001)
        assertTrue("No cabe en un límite de 10,000", result.exceedsCredit)

        vm.updateMonths(3)
        vm.updateAmount("900")
        advanceUntilIdle()
        assertEquals(300.0, vm.uiState.value.simulation!!.monthly, 0.0)
        assertFalse(vm.uiState.value.simulation!!.exceedsCredit)
        coVerify(exactly = 0) { finance.insertTransaction(any()) }
    }

    @Test fun `the statement compares with the bank and remembers the progress`() = runTest(dispatcher) {
        val period = BillingPeriodUtils.getAvailablePeriods(card.cutoffDay, card.paymentDueDay).filter { it.endDate < System.currentTimeMillis() }.maxBy { it.endDate }
        val inside = millis(Instant.ofEpochMilli(period.endDate).atZone(zone).toLocalDate().minusDays(3))
        stub(listOf(card), listOf(Transaction(1, 1, "Súper", 500.0, date = inside), Transaction(2, 1, "Cine", 200.0, date = inside)))
        val vm = StatementViewModel(finance, planning, handle("cardId" to 1L), dispatcher)
        advanceUntilIdle()
        assertEquals(700.0, vm.uiState.value.review!!.total, 0.0)
        assertNull(vm.uiState.value.difference)

        vm.updateBankTotal("500")
        vm.toggle("t1")
        advanceUntilIdle()
        assertEquals(-200.0, vm.uiState.value.difference!!, 0.0)
        assertEquals("Cine", vm.uiState.value.review!!.explains(500.0, vm.uiState.value.checked)!!.title)
        vm.setFinished(true)
        advanceUntilIdle()
        val saved = mutableListOf<StatementCheck>()
        coVerify { planning.saveStatementCheck(capture(saved)) }
        assertEquals(500.0, saved.last().bankTotal!!, 0.0)
        assertEquals(setOf("t1"), saved.last().checkedKeys)
        assertNotNull(saved.last().finishedAt)
        // Marcar todo es otro cambio: hay que volver a darlo por terminado.
        vm.checkAll()
        assertFalse(vm.uiState.value.finished)

        // Al volver se recupera lo guardado; un renglón que ya no existe no cuenta.
        stub(listOf(card), listOf(Transaction(1, 1, "Súper", 500.0, date = inside)), checks = listOf(saved.last().copy(checked = "t1 t2")))
        val again = StatementViewModel(finance, planning, handle("cardId" to 1L), dispatcher)
        advanceUntilIdle()
        assertEquals("500", again.uiState.value.bankTotal)
        assertEquals(setOf("t1"), again.uiState.value.checked)
        assertTrue(again.uiState.value.finished)
        assertEquals(0.0, again.uiState.value.difference!!, 0.0)
    }

    @Test fun `a refund is capped by its purchase and is stored as a refund`() = runTest(dispatcher) {
        val purchase = Transaction(1, 1, "Zapatos", 1_000.0, "Ropa y Accesorios", daysAgo(5))
        val before = Payment(1, 1, 1, 400.0, daysAgo(3), kind = PaymentKind.REFUND)
        stub(listOf(card), listOf(purchase), listOf(before))
        every { finance.getTransactionById(1) } returns flowOf(purchase)
        every { finance.getPaymentsByTransaction(1) } returns flowOf(listOf(before))
        val vm = AddPaymentViewModel(finance, handle("cardId" to 1L, "transactionId" to 1L, "refund" to true))
        advanceUntilIdle()
        assertEquals(PaymentKind.REFUND, vm.uiState.value.kind)
        vm.updateAmount("601")
        vm.savePayment()
        advanceUntilIdle()
        assertNotNull("Solo quedan 600 por devolver", vm.uiState.value.error)
        coVerify(exactly = 0) { finance.savePaymentAtomic(any()) }

        vm.updateAmount("600")
        vm.savePayment()
        advanceUntilIdle()
        val saved = slot<Payment>()
        coVerify(exactly = 1) { finance.savePaymentAtomic(capture(saved)) }
        assertEquals(PaymentKind.REFUND, saved.captured.kind)
        assertEquals(1L, saved.captured.transactionId)
    }

    @Test fun `home warns about doubles, prices, fees and old backups until they are dismissed`() {
        val today = LocalDate.of(2026, 5, 10)
        val fee = card.copy(annualFee = 199.0, waiverPeriod = WaiverPeriod.MONTHLY, waiverSpend = 5_000.0)
        val purchases = listOf(
            Transaction(1, 1, "Zapatería León", 800.0, date = millis(today.minusDays(2))), Transaction(2, 1, "Zapatería León", 800.0, date = millis(today.minusDays(1))),
            Transaction(3, 1, "Spotify", 149.0, date = millis(today.minusDays(1))),
        )
        val spotify = RecurringExpense(4, 1, "Spotify", 129.0, "Suscripciones", RecurringFrequency.MONTHLY, today.minusDays(1).toEpochDay())
        fun find(dismissed: Set<String>) = HomeAlert.find(listOf(fee), purchases, emptyList(), listOf(spotify), emptyList(), dismissed, millis(today.minusDays(40)), today, zone)
        val alerts = find(emptySet())
        assertEquals(listOf("Duplicate", "Price", "Fee", "Backup"), alerts.map { it::class.simpleName })
        assertEquals(40, (alerts.last() as HomeAlert.Backup).days)
        assertEquals("Lo descartado no vuelve", emptyList<HomeAlert>(), find(alerts.map { it.key }.toSet()))
    }

    @Test fun `foreign amounts are written like the statement and reuse the last rate`() {
        assertEquals("US$14.99", ForeignCurrency.format(14.99, "USD"))
        assertEquals("JPY 1,500", ForeignCurrency.format(1_500.0, "JPY"))
        assertFalse(ForeignCurrency.isValid("MXN"))
        assertFalse(ForeignCurrency.isValid("XYZ1"))
        val old = Transaction(1, 1, "A", 200.0, date = 1, originalAmount = 10.0, originalCurrency = "USD")
        assertEquals(18.0, ForeignCurrency.lastRate(listOf(old.copy(id = 2, date = 2, amount = 180.0), old), "USD")!!, 0.0)
        assertNull(ForeignCurrency.lastRate(listOf(old), "EUR"))
    }

    @Test fun `changing the period right after typing keeps what was typed`() = runTest(dispatcher) {
        stub(listOf(card), emptyList())
        val vm = StatementViewModel(finance, planning, handle("cardId" to 1L), dispatcher)
        advanceUntilIdle()
        val (latest, older) = vm.uiState.value.periods
        val release = kotlinx.coroutines.CompletableDeferred<Unit>()
        val saved = mutableListOf<StatementCheck>()
        coEvery { planning.saveStatementCheck(capture(saved)) } coAnswers { release.await() }
        vm.updateBankTotal("5")
        vm.updateBankTotal("50")
        vm.selectPeriod(older)
        advanceUntilIdle()
        assertEquals("", vm.uiState.value.bankTotal)
        vm.selectPeriod(latest)
        advanceUntilIdle()
        assertEquals("Aún no termina de guardarse y ya se ve", "50", vm.uiState.value.bankTotal)
        release.complete(Unit)
        advanceUntilIdle()
        assertEquals(50.0, saved.last().bankTotal!!, 0.0)
        assertEquals(1, saved.map { it.cutoffDate }.distinct().size)
    }

    @Test fun `paying a shared purchase only warns when someone still owes their part`() = runTest(dispatcher) {
        val shared = Transaction(7, 1, "Cena", 800.0, date = daysAgo(2), split = "|1;Papá|1")
        coEvery { finance.settleTransaction(7) } returns null
        val vm = ExpenseActionsViewModel(finance, mockk(relaxed = true))
        coEvery { finance.isOwedByOthers(7) } returns true
        vm.pay(shared, 800.0); advanceUntilIdle()
        assertTrue(vm.uiState.value.toSettle!!.forOthers)
        coVerify(exactly = 0) { finance.settleTransaction(any()) }
        vm.cancel()
        coEvery { finance.isOwedByOthers(7) } returns false
        vm.pay(shared, 800.0); advanceUntilIdle()
        assertNull(vm.uiState.value.toSettle)
        coVerify(exactly = 1) { finance.settleTransaction(7) }
        // A meses se confirma siempre, pero sin hablar de los demás.
        vm.pay(shared.copy(isInstallment = true, installmentMonths = 6), 800.0); advanceUntilIdle()
        assertFalse(vm.uiState.value.toSettle!!.forOthers)
    }
}
