package com.example.solanceapp.data.repository

import android.app.Application
import androidx.room.Room
import com.example.solanceapp.data.database.AppDatabase
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.DetectionStatus
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.PurchaseReport
import com.example.solanceapp.data.model.RecurringExpense
import com.example.solanceapp.data.model.Transaction
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

private const val BANK = "com.bancomer.mbanking"
private const val WALLET = "com.google.android.apps.walletnfcrel"

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class PlanningRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var finance: FinanceRepository
    private lateinit var planning: PlanningRepository
    private var cardId = 0L
    private val now = System.currentTimeMillis()

    @Before fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).allowMainThreadQueries().build()
        finance = FinanceRepository(db, db.creditCardDao(), db.transactionDao(), db.paymentDao(), db.userProfileDao(), db.installmentPaymentDao())
        planning = PlanningRepository(db, finance)
        cardId = finance.insertCard(CreditCard(cardNickname = "Oro", cardType = CardType.VISA, bankType = BankType.BBVA, lastFourDigits = "4821",
            creditLimit = 10_000.0, cutoffDay = 12, paymentDueDay = 2))
    }

    @After fun tearDown() = db.close()

    private fun report(source: String, merchant: String = "STARBUCKS", amount: Double = 89.0, at: Long = now, digits: String? = "4821", months: Int = 0) =
        PurchaseReport(source, "$source-$at", at, amount, "MXN", merchant, digits, "BBVA", months, isWallet = source == WALLET)

    private suspend fun transactions() = finance.getAllTransactions().first()

    @Test fun `simultaneous bank and wallet notices leave one pending purchase`() = runBlocking {
        val outcomes = listOf(BANK, WALLET).map { async { planning.record(report(it)) } }.awaitAll()
        assertEquals(1, outcomes.count { it is DetectionOutcome.New })
        assertEquals(1, outcomes.count { it is DetectionOutcome.Merged })
        val pending = planning.pending.first().single()
        assertEquals("Starbucks", pending.merchant)
        assertEquals("Comida y Bebidas", pending.category)
        assertEquals(cardId, pending.cardId)
    }

    @Test fun `saving registers once and undo removes it`() = runBlocking {
        val id = (planning.record(report(BANK, amount = 600.0, months = 6)) as DetectionOutcome.New).purchase.id
        val saved = planning.savePending(id)
        assertNotNull(saved)
        assertNull("Un doble toque no registra dos veces", planning.savePending(id))
        transactions().single().let {
            assertTrue(it.isInstallment)
            assertEquals(6, it.installmentMonths)
            assertEquals(100.0, it.installmentMonthlyAmount, 0.0)
        }
        assertTrue("El aviso de la cartera llega tarde y no revive la compra", planning.record(report(WALLET, amount = 600.0)) is DetectionOutcome.Ignored)
        assertTrue(planning.pending.first().isEmpty())

        planning.undo(id)
        assertTrue(transactions().isEmpty())
        assertEquals(id, planning.pending.first().single().id)
    }

    @Test fun `two equal rides the same day are not flagged as duplicates`() = runBlocking {
        val noon = LocalDate.now().atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val first = (planning.record(report(BANK, "METROBUSL1NTAPAMEX", 6.0, at = noon)) as DetectionOutcome.New).purchase
        planning.savePending(first.id)
        val back = planning.record(report(BANK, "METROBUSL1NTAPAMEX", 6.0, at = noon + 3_600_000)) as DetectionOutcome.New
        assertNull(back.duplicateOf)
        val typed = planning.record(report("com.nu.production", "METROBUS", 6.0, at = noon + 7_200_000)) as DetectionOutcome.New
        assertNotNull("De otra app y fuera de tiempo sí conviene revisarla", typed.duplicateOf)
        assertNotNull(planning.savePending(back.purchase.id))
        assertEquals(2, transactions().size)
    }

    @Test fun `undo keeps a purchase that already has payments`() = runBlocking {
        val id = (planning.record(report(BANK)) as DetectionOutcome.New).purchase.id
        val saved = planning.savePending(id)!!
        finance.insertPayment(Payment(cardId = cardId, transactionId = saved.transaction.id, amount = 10.0))
        planning.undo(id)
        assertEquals(1, transactions().size)
        assertEquals(DetectionStatus.SAVED, planning.detected(id)!!.status)
    }

    @Test fun `a purchase without a known card cannot be saved in one tap`() = runBlocking {
        val id = (planning.record(report(BANK, digits = "0000")) as DetectionOutcome.New).purchase.id
        assertNull(planning.savePending(id))
        assertEquals(DetectionStatus.PENDING, planning.detected(id)!!.status)
    }

    private fun subscription(next: LocalDate, auto: Boolean = true) =
        RecurringExpense(cardId = cardId, description = "Netflix", amount = 249.0, nextDate = next.toEpochDay(), autoRegister = auto)

    @Test fun `overdue charges are registered once each`() = runBlocking {
        val today = LocalDate.now()
        val first = today.minusMonths(2)
        planning.saveRecurring(subscription(first))
        val result = planning.processDue(today)
        assertEquals(transactions().size, result.registered.size)
        assertTrue(result.registered.size in 2..3)
        assertTrue(planning.processDue(today).registered.isEmpty())
        assertTrue(planning.recurring.first().single().nextDate > today.toEpochDay())
    }

    @Test fun `the bank notice of an automatic charge is not a second purchase`() = runBlocking {
        planning.saveRecurring(subscription(LocalDate.now()))
        planning.processDue()
        assertTrue(planning.record(report(BANK, "NETFLIX.COM", 249.0)) is DetectionOutcome.Ignored)
        assertEquals(1, transactions().size)
        assertTrue(planning.pending.first().isEmpty())
    }

    @Test fun `a charge the bank reported earlier that day is not registered twice`() = runBlocking {
        val yesterday = LocalDate.now().minusDays(1)
        val dawn = yesterday.atTime(3, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        planning.record(report(BANK, "NETFLIX.COM", 249.0, at = dawn))
        planning.saveRecurring(subscription(yesterday))
        planning.processDue()
        assertTrue(transactions().isEmpty())
        assertEquals(1, planning.pending.first().size)
    }

    @Test fun `without auto register the charge waits for confirmation`() = runBlocking {
        planning.saveRecurring(subscription(LocalDate.now(), auto = false))
        val result = planning.processDue()
        assertEquals(1, result.toReview.size)
        assertTrue(transactions().isEmpty())
        assertNotNull(planning.savePending(result.toReview.single().id))
        assertEquals("Suscripciones", transactions().single().category)
    }

    @Test fun `paused subscriptions do nothing and deleting the card removes them`() = runBlocking {
        planning.saveRecurring(subscription(LocalDate.now()).copy(active = false))
        assertTrue(planning.processDue().registered.isEmpty())
        finance.deleteCard(finance.getCardById(cardId).first()!!)
        assertTrue(planning.recurring.first().isEmpty())
    }

    @Test fun `a purchase saved from its notice cannot be saved again from the form`() = runBlocking {
        val id = (planning.record(report(BANK)) as DetectionOutcome.New).purchase.id
        val typed = Transaction(cardId = cardId, description = "Starbucks", amount = 95.0, date = now)
        assertTrue(planning.saveReviewed(id, typed))
        assertFalse(planning.saveReviewed(id, typed))
        assertEquals(95.0, transactions().single().amount, 0.0)
        assertEquals(transactions().single().id, planning.detected(id)!!.transactionId)
    }

    @Test fun `if the purchase cannot be saved its notice stays pending`() = runBlocking {
        val id = (planning.record(report(BANK)) as DetectionOutcome.New).purchase.id
        assertTrue(runCatching { planning.saveReviewed(id, Transaction(cardId = 999, description = "Starbucks", amount = 95.0, date = now)) }.isFailure)
        assertEquals(DetectionStatus.PENDING, planning.detected(id)!!.status)
        assertTrue(transactions().isEmpty())
    }

    @Test fun `a dismissed notice does not cancel the automatic charge`() = runBlocking {
        val id = (planning.record(report(BANK, "NETFLIX.COM", 249.0)) as DetectionOutcome.New).purchase.id
        planning.dismiss(id)
        planning.saveRecurring(subscription(LocalDate.now()))
        assertEquals(1, planning.processDue().registered.size)
    }

    @Test fun `the same charge on another card does not cancel the automatic one`() = runBlocking {
        val other = finance.insertCard(finance.getCardById(cardId).first()!!.copy(id = 0, cardNickname = "Azul", lastFourDigits = "7777"))
        planning.record(report(BANK, "NETFLIX.COM", 249.0, digits = "7777"))
        planning.saveRecurring(subscription(LocalDate.now()))
        assertEquals(listOf(cardId), planning.processDue().registered.map { it.transaction.cardId })
        assertEquals(other, planning.pending.first().single().cardId)
    }

    @Test fun `changing the cutoff day moves the months already paid`() = runBlocking {
        val day = LocalDate.now().minusMonths(3).withDayOfMonth(20).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val purchase = finance.insertTransaction(Transaction(cardId = cardId, description = "Pantalla", amount = 3_000.0, date = day,
            isInstallment = true, installmentMonths = 6, installmentMonthlyAmount = 500.0))
        finance.savePaymentAtomic(Payment(cardId = cardId, transactionId = purchase, amount = 1_000.0, date = now))
        val before = db.installmentPaymentDao().getInstallmentPaymentsByTransaction(purchase).first()
        finance.updateCard(finance.getCardById(cardId).first()!!.copy(cutoffDay = 25))
        val after = db.installmentPaymentDao().getInstallmentPaymentsByTransaction(purchase).first()
        assertEquals(2, before.size)
        assertEquals(before.map { it.monthNumber to it.amount }, after.map { it.monthNumber to it.amount })
        assertNotEquals(before.map { it.periodEndDate }, after.map { it.periodEndDate })
    }

    // --- Pagar completa una compra desde su fila

    @Test fun `paying a purchase in full settles only what is missing and only once`() = runBlocking {
        val id = finance.insertTransaction(Transaction(cardId = cardId, description = "Tacos", amount = 100.0, date = now))
        finance.savePaymentAtomic(Payment(cardId = cardId, transactionId = id, amount = 30.0, date = now))
        val settled = finance.settleTransaction(id)!!
        assertEquals(70.0, settled.amount, 0.0)
        assertNull(finance.settleTransaction(id))
        assertEquals(0.0, finance.calculateCardFinancialSnapshot(cardId).currentBalance, 0.0)
        finance.undoSettle(settled)
        assertEquals(70.0, finance.calculateCardFinancialSnapshot(cardId).currentBalance, 0.0)
        assertEquals(30.0, finance.getAllPayments().first().single().amount, 0.0)
    }

    @Test fun `general payments already covering a purchase are not paid again`() = runBlocking {
        val old = finance.insertTransaction(Transaction(cardId = cardId, description = "Cine", amount = 200.0, date = now - 86_400_000L))
        val new = finance.insertTransaction(Transaction(cardId = cardId, description = "Tacos", amount = 100.0, date = now))
        finance.savePaymentAtomic(Payment(cardId = cardId, amount = 250.0, date = now))
        assertNull(finance.settleTransaction(old))
        assertEquals(50.0, finance.settleTransaction(new)!!.amount, 0.0)
        assertEquals(0.0, finance.calculateCardFinancialSnapshot(cardId).currentBalance, 0.0)
    }

    @Test fun `settling every month can be undone and keeps the reserved mark`() = runBlocking {
        val id = finance.insertTransaction(Transaction(cardId = cardId, description = "Pantalla", amount = 3_000.0, date = now,
            isInstallment = true, installmentMonths = 6, markedAsPaid = true, markedAsPaidDate = 5L))
        val settled = finance.settleTransaction(id)!!
        val paid = finance.getTransactionById(id).first()!!
        assertEquals(6, paid.installmentsPaid)
        assertFalse(paid.markedAsPaid)
        finance.undoSettle(settled)
        val back = finance.getTransactionById(id).first()!!
        assertEquals(0, back.installmentsPaid)
        assertTrue(back.markedAsPaid)
        assertEquals(5L, back.markedAsPaidDate)
    }
}
