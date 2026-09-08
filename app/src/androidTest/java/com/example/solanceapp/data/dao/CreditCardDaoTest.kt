package com.example.solanceapp.data.dao

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.solanceapp.data.database.AppDatabase
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CreditCardDaoTest {

    private lateinit var database: AppDatabase
    private lateinit var creditCardDao: CreditCardDao

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context,
            AppDatabase::class.java
        ).allowMainThreadQueries().build()
        
        creditCardDao = database.creditCardDao()
    }

    @After
    fun teardown() {
        database.close()
    }

    @Test
    fun insertAndGetCard() = runTest {
        // Given
        val card = CreditCard(
            id = 0,
            cardNickname = "Test Card",
            cardType = CardType.VISA,
            bankType = BankType.BBVA,
            lastFourDigits = "1234",
            creditLimit = 10000.0,
            cutoffDay = 15,
            paymentDueDay = 20
        )

        // When
        val insertedId = creditCardDao.insertCard(card)
        val retrievedCard = creditCardDao.getCardById(insertedId).first()

        // Then
        assertNotNull(retrievedCard)
        assertEquals("Test Card", retrievedCard?.cardNickname)
        assertEquals(CardType.VISA, retrievedCard?.cardType)
        assertEquals(BankType.BBVA, retrievedCard?.bankType)
        assertEquals("1234", retrievedCard?.lastFourDigits)
        assertEquals(10000.0, retrievedCard?.creditLimit ?: 0.0, 0.01)
        assertEquals(15, retrievedCard?.cutoffDay)
        assertEquals(20, retrievedCard?.paymentDueDay)
    }

    @Test
    fun getAllCards() = runTest {
        // Given
        val card1 = CreditCard(
            id = 0,
            cardNickname = "Card 1",
            cardType = CardType.VISA,
            bankType = BankType.BBVA,
            lastFourDigits = "1111",
            creditLimit = 10000.0,
            cutoffDay = 15,
            paymentDueDay = 20
        )
        val card2 = CreditCard(
            id = 0,
            cardNickname = "Card 2",
            cardType = CardType.MASTERCARD,
            bankType = BankType.SANTANDER,
            lastFourDigits = "2222",
            creditLimit = 15000.0,
            cutoffDay = 10,
            paymentDueDay = 25
        )

        // When
        creditCardDao.insertCard(card1)
        creditCardDao.insertCard(card2)
        val allCards = creditCardDao.getAllCards().first()

        // Then
        assertEquals(2, allCards.size)
        assertTrue(allCards.any { it.cardNickname == "Card 1" })
        assertTrue(allCards.any { it.cardNickname == "Card 2" })
    }

    @Test
    fun updateCard() = runTest {
        // Given
        val originalCard = CreditCard(
            id = 0,
            cardNickname = "Original Name",
            cardType = CardType.VISA,
            bankType = BankType.BBVA,
            lastFourDigits = "1234",
            creditLimit = 10000.0,
            cutoffDay = 15,
            paymentDueDay = 20
        )
        val cardId = creditCardDao.insertCard(originalCard)
        
        // When
        val updatedCard = originalCard.copy(
            id = cardId,
            cardNickname = "Updated Name",
            creditLimit = 12000.0
        )
        creditCardDao.updateCard(updatedCard)
        val retrievedCard = creditCardDao.getCardById(cardId).first()

        // Then
        assertNotNull(retrievedCard)
        assertEquals("Updated Name", retrievedCard?.cardNickname)
        assertEquals(12000.0, retrievedCard?.creditLimit ?: 0.0, 0.01)
    }

    @Test
    fun deleteCard() = runTest {
        // Given
        val card = CreditCard(
            id = 0,
            cardNickname = "Test Card",
            cardType = CardType.VISA,
            bankType = BankType.BBVA,
            lastFourDigits = "1234",
            creditLimit = 10000.0,
            cutoffDay = 15,
            paymentDueDay = 20
        )
        val cardId = creditCardDao.insertCard(card)
        val insertedCard = creditCardDao.getCardById(cardId).first()

        // When
        creditCardDao.deleteCard(insertedCard!!)
        val deletedCard = creditCardDao.getCardById(cardId).first()

        // Then
        assertNull(deletedCard)
    }

    @Test
    fun deleteCardById() = runTest {
        // Given
        val card = CreditCard(
            id = 0,
            cardNickname = "Test Card",
            cardType = CardType.VISA,
            bankType = BankType.BBVA,
            lastFourDigits = "1234",
            creditLimit = 10000.0,
            cutoffDay = 15,
            paymentDueDay = 20
        )
        val cardId = creditCardDao.insertCard(card)

        // When
        creditCardDao.deleteCardById(cardId)
        val deletedCard = creditCardDao.getCardById(cardId).first()

        // Then
        assertNull(deletedCard)
    }

    @Test
    fun getCardById_nonExistent_returnsNull() = runTest {
        // When
        val card = creditCardDao.getCardById(999L).first()

        // Then
        assertNull(card)
    }

    @Test
    fun getAllCards_empty_returnsEmptyList() = runTest {
        // When
        val cards = creditCardDao.getAllCards().first()

        // Then
        assertTrue(cards.isEmpty())
    }

    @Test
    fun insertMultipleCards_maintainsOrder() = runTest {
        // Given
        val cards = listOf(
            CreditCard(
                id = 0,
                cardNickname = "Card A",
                cardType = CardType.VISA,
                bankType = BankType.BBVA,
                lastFourDigits = "1111",
                creditLimit = 10000.0,
                cutoffDay = 15,
                paymentDueDay = 20,
                createdAt = System.currentTimeMillis()
            ),
            CreditCard(
                id = 0,
                cardNickname = "Card B",
                cardType = CardType.MASTERCARD,
                bankType = BankType.SANTANDER,
                lastFourDigits = "2222",
                creditLimit = 15000.0,
                cutoffDay = 10,
                paymentDueDay = 25,
                createdAt = System.currentTimeMillis() + 1000
            )
        )

        // When
        cards.forEach { creditCardDao.insertCard(it) }
        val retrievedCards = creditCardDao.getAllCards().first()

        // Then
        assertEquals(2, retrievedCards.size)
        assertEquals("Card A", retrievedCards[0].cardNickname)
        assertEquals("Card B", retrievedCards[1].cardNickname)
    }
}
