package com.example.solanceapp.data.repository

import android.app.Application
import androidx.room.Room
import com.example.solanceapp.data.database.AppDatabase
import com.example.solanceapp.data.model.AdditionalCard
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.PurchaseReport
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.utils.PaymentAllocationCalculator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Lo repartido contra la base de datos real. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class SharedPaymentsTest {
    private lateinit var db: AppDatabase
    private lateinit var finance: FinanceRepository
    private var card = 0L
    private val now = System.currentTimeMillis()
    private val day = 86_400_000L

    @Before fun setUp() = runBlocking {
        db = Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), AppDatabase::class.java).allowMainThreadQueries().build()
        finance = FinanceRepository(db, db.creditCardDao(), db.transactionDao(), db.paymentDao(), db.userProfileDao(), db.installmentPaymentDao())
        card = finance.insertCard(CreditCard(cardNickname = "Oro", cardType = CardType.VISA, bankType = BankType.BBVA, lastFourDigits = "4821",
            creditLimit = 50_000.0, cutoffDay = 12, paymentDueDay = 2, additionals = "Papá|4830"))
    }

    @After fun tearDown() = db.close()

    private suspend fun buy(amount: Double, split: String, daysAgo: Int = 3, months: Int = 0) = finance.insertTransaction(Transaction(cardId = card, description = "Súper",
        amount = amount, date = now - daysAgo * day, split = split, isInstallment = months > 0, installmentMonths = months, installmentMonthlyAmount = if (months > 0) amount / months else 0.0))
    private suspend fun purchase(id: Long) = finance.getTransactionById(id).first()!!
    private suspend fun allocation(id: Long) = PaymentAllocationCalculator.allocate(finance.getTransactionsByCard(card).first(), finance.getPaymentsByCard(card).first()).getValue(id)
    private suspend fun owes(id: Long, name: String) = allocation(id).people.single { it.name == name }.owes

    @Test fun `his payment lowers the real balance and deleting it brings it back`() = runBlocking {
        val id = buy(2_000.0, "|1;Papá|1")
        val payment = finance.savePaymentAtomic(Payment(cardId = card, transactionId = id, amount = 500.0, date = now, person = " Papá "))
        assertEquals("Papá", finance.getPaymentById(payment).first()!!.person)
        assertEquals(1_500.0, finance.calculateCardFinancialSnapshot(card).currentBalance, 0.0)
        assertEquals(500.0 to 1_000.0, owes(id, "Papá") to owes(id, ""))
        finance.deletePaymentAndReconcile(payment)
        assertEquals(1_000.0, owes(id, "Papá"), 0.0)
    }

    @Test fun `what he gives you is noted, never more than he owes, and can be undone`() = runBlocking {
        val id = buy(2_000.0, "|1;Papá|1")
        assertTrue(runCatching { finance.receiveFrom("Papá", card, id, 1_000.01, now) }.isFailure)
        val before = finance.receiveFrom("papá", card, id, 400.0, now)
        assertEquals(600.0, owes(id, "Papá"), 0.0)
        assertEquals("La tarjeta no cambia", 2_000.0, finance.calculateCardFinancialSnapshot(card).currentBalance, 0.0)
        finance.restoreSplits(before)
        assertEquals("|1;Papá|1", purchase(id).split)
    }

    @Test fun `money for everything he owes goes first to what is due`() = runBlocking {
        val laptop = buy(12_000.0, "Papá|1", daysAgo = 40, months = 12)
        val dinner = buy(500.0, "Papá|1", daysAgo = 35)
        val due = com.example.solanceapp.utils.SharedPurchases.onCard(finance.getCardById(card).first()!!, finance.getTransactionsByCard(card).first(),
            PaymentAllocationCalculator.allocate(finance.getTransactionsByCard(card).first(), emptyList())).single { it.name == "Papá" }.dueNow
        finance.receiveFrom("Papá", card, null, due, now)
        assertEquals("La cena ya venció: queda cubierta", 0.0, owes(dinner, "Papá"), 0.0)
        assertEquals(12_500.0 - due, owes(laptop, "Papá"), 0.0)
    }

    @Test fun `renaming who carries the card renames their purchases and payments`() = runBlocking {
        val id = buy(2_000.0, "|1;Papá|1")
        val payment = finance.savePaymentAtomic(Payment(cardId = card, transactionId = id, amount = 500.0, date = now, person = "Papá"))
        finance.saveAdditional(card, AdditionalCard("Papá", "4830"), AdditionalCard("Pedro", "4831"))
        assertEquals("|1;Pedro|1", purchase(id).split)
        assertEquals("Pedro", finance.getPaymentById(payment).first()!!.person)
        assertEquals("Pedro|4831", finance.getCardById(card).first()!!.additionals)
        assertTrue(runCatching { finance.saveAdditional(card, null, AdditionalCard("Ana", "4821")) }.isFailure)
        finance.deleteAdditional(card, AdditionalCard("Pedro", "4831"))
        assertEquals("" to "|1;Pedro|1", finance.getCardById(card).first()!!.additionals to purchase(id).split)
    }

    @Test fun `a purchase detected with the additional card is saved to whoever carries it`() = runBlocking {
        val planning = PlanningRepository(db, finance)
        planning.record(PurchaseReport("com.bancomer.mbanking", "k", now, 320.0, "MXN", "OXXO", "4830", "BBVA", 0, isWallet = false))
        val pending = planning.pending.first().single()
        assertEquals(card, pending.cardId)
        planning.savePending(pending.id)
        assertEquals("Papá|1", finance.getAllTransactions().first().single().split)
    }

    @Test fun `deleting a shared purchase keeps his payment on the card`() = runBlocking {
        val id = buy(2_000.0, "|1;Papá|1")
        val other = buy(900.0, "Papá|1")
        finance.savePaymentAtomic(Payment(cardId = card, transactionId = id, amount = 500.0, date = now, person = "Papá"))
        finance.deleteTransaction(purchase(id))
        assertNull(finance.getPaymentsByCard(card).first().single().transactionId)
        assertEquals("Ahora cubre lo demás que debe", 400.0, owes(other, "Papá"), 0.0)
    }
}
