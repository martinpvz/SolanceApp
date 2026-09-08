package com.example.solanceapp.data.dao

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.solanceapp.data.database.AppDatabase
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TransactionDaoTest {

    private lateinit var database: AppDatabase
    private lateinit var transactionDao: TransactionDao
    private lateinit var creditCardDao: CreditCardDao
    private lateinit var paymentDao: PaymentDao
    private var testCardId: Long = 0

    @Before
    fun setup() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context,
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        
        transactionDao = database.transactionDao()
        creditCardDao = database.creditCardDao()
        paymentDao = database.paymentDao()
        
        // Insert a test card for foreign key constraints
        val testCard = CreditCard(
            id = 0,
            cardNickname = "Test Card",
            cardType = CardType.VISA,
            bankType = BankType.BBVA,
            lastFourDigits = "1234",
            creditLimit = 10000.0,
            cutoffDay = 15,
            paymentDueDay = 20
        )
        testCardId = creditCardDao.insertCard(testCard)
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun insertAndGetTransaction() = runTest {
        // Given
        val transaction = Transaction(
            id = 0,
            cardId = testCardId,
            description = "Test Purchase",
            amount = 500.0,
            category = "Shopping",
            notes = "Test notes",
            date = System.currentTimeMillis()
        )

        // When
        val insertedId = transactionDao.insertTransaction(transaction)
        val retrieved = transactionDao.getTransactionById(insertedId).first()

        // Then
        assertNotNull(retrieved)
        assertEquals("Test Purchase", retrieved?.description)
        assertEquals(500.0, retrieved?.amount ?: 0.0, 0.01)
        assertEquals("Shopping", retrieved?.category)
        assertEquals(testCardId, retrieved?.cardId)
    }

    @Test
    fun getTransactionsByCard() = runTest {
        // Given
        val transaction1 = Transaction(
            id = 0,
            cardId = testCardId,
            description = "Purchase 1",
            amount = 100.0,
            category = "Food",
            date = System.currentTimeMillis()
        )
        val transaction2 = Transaction(
            id = 0,
            cardId = testCardId,
            description = "Purchase 2",
            amount = 200.0,
            category = "Transport",
            date = System.currentTimeMillis() + 1000
        )

        // When
        transactionDao.insertTransaction(transaction1)
        transactionDao.insertTransaction(transaction2)
        val transactions = transactionDao.getTransactionsByCard(testCardId).first()

        // Then
        assertEquals(2, transactions.size)
        assertTrue(transactions.any { it.description == "Purchase 1" })
        assertTrue(transactions.any { it.description == "Purchase 2" })
    }

    @Test
    fun updateTransaction() = runTest {
        // Given
        val original = Transaction(
            id = 0,
            cardId = testCardId,
            description = "Original",
            amount = 100.0,
            category = "Food",
            date = System.currentTimeMillis()
        )
        val transactionId = transactionDao.insertTransaction(original)
        
        // When
        val updated = original.copy(
            id = transactionId,
            description = "Updated",
            amount = 150.0,
            category = "Shopping"
        )
        transactionDao.updateTransaction(updated)
        val retrieved = transactionDao.getTransactionById(transactionId).first()

        // Then
        assertEquals("Updated", retrieved?.description)
        assertEquals(150.0, retrieved?.amount ?: 0.0, 0.01)
        assertEquals("Shopping", retrieved?.category)
    }

    @Test
    fun deleteTransaction() = runTest {
        // Given
        val transaction = Transaction(
            id = 0,
            cardId = testCardId,
            description = "To Delete",
            amount = 100.0,
            category = "Food",
            date = System.currentTimeMillis()
        )
        val transactionId = transactionDao.insertTransaction(transaction)
        val paymentId = paymentDao.insertPayment(
            Payment(
                cardId = testCardId,
                transactionId = transactionId,
                amount = 25.0,
            )
        )
        val inserted = transactionDao.getTransactionById(transactionId).first()

        // When
        transactionDao.deleteTransaction(inserted!!)
        val deleted = transactionDao.getTransactionById(transactionId).first()
        val preservedPayment = paymentDao.getPaymentById(paymentId).first()

        // Then
        assertNull(deleted)
        assertNotNull(preservedPayment)
        assertNull(preservedPayment?.transactionId)
    }

    @Test
    fun deleteAllTransactionsByCard() = runTest {
        // Given
        val transaction1 = Transaction(
            id = 0,
            cardId = testCardId,
            description = "Purchase 1",
            amount = 100.0,
            category = "Food",
            date = System.currentTimeMillis()
        )
        val transaction2 = Transaction(
            id = 0,
            cardId = testCardId,
            description = "Purchase 2",
            amount = 200.0,
            category = "Shopping",
            date = System.currentTimeMillis()
        )

        transactionDao.insertTransaction(transaction1)
        transactionDao.insertTransaction(transaction2)

        // When
        transactionDao.deleteAllTransactionsByCard(testCardId)
        val transactions = transactionDao.getTransactionsByCard(testCardId).first()

        // Then
        assertTrue(transactions.isEmpty())
    }

    @Test
    fun getAllTransactions() = runTest {
        // Given - Create second card
        val card2 = CreditCard(
            id = 0,
            cardNickname = "Card 2",
            cardType = CardType.MASTERCARD,
            bankType = BankType.SANTANDER,
            lastFourDigits = "5678",
            creditLimit = 15000.0,
            cutoffDay = 10,
            paymentDueDay = 25
        )
        val card2Id = creditCardDao.insertCard(card2)
        
        val transaction1 = Transaction(
            id = 0,
            cardId = testCardId,
            description = "Card 1 Purchase",
            amount = 100.0,
            category = "Food",
            date = System.currentTimeMillis()
        )
        val transaction2 = Transaction(
            id = 0,
            cardId = card2Id,
            description = "Card 2 Purchase",
            amount = 200.0,
            category = "Shopping",
            date = System.currentTimeMillis()
        )

        // When
        transactionDao.insertTransaction(transaction1)
        transactionDao.insertTransaction(transaction2)
        val allTransactions = transactionDao.getAllTransactions().first()

        // Then
        assertEquals(2, allTransactions.size)
        assertTrue(allTransactions.any { it.cardId == testCardId })
        assertTrue(allTransactions.any { it.cardId == card2Id })
    }

    @Test
    fun installmentTransaction_storesCorrectly() = runTest {
        // Given
        val installmentTransaction = Transaction(
            id = 0,
            cardId = testCardId,
            description = "MSI Purchase",
            amount = 6000.0,
            category = "Electronics",
            date = System.currentTimeMillis(),
            isInstallment = true,
            installmentMonths = 6,
            installmentMonthlyAmount = 1000.0,
            installmentsPaid = 0
        )

        // When
        val transactionId = transactionDao.insertTransaction(installmentTransaction)
        val retrieved = transactionDao.getTransactionById(transactionId).first()

        // Then
        assertNotNull(retrieved)
        assertTrue(retrieved!!.isInstallment)
        assertEquals(6, retrieved.installmentMonths)
        assertEquals(1000.0, retrieved.installmentMonthlyAmount ?: 0.0, 0.01)
        assertEquals(0, retrieved.installmentsPaid)
    }
}
