package com.example.solanceapp.data.dao

import androidx.room.*
import com.example.solanceapp.data.model.CreditCard
import kotlinx.coroutines.flow.Flow

@Dao
interface CreditCardDao {
    @Query("SELECT * FROM credit_cards ORDER BY createdAt DESC")
    fun getAllCards(): Flow<List<CreditCard>>

    @Query("SELECT * FROM credit_cards ORDER BY createdAt DESC")
    suspend fun getAllCardsOnce(): List<CreditCard>

    @Query("SELECT * FROM credit_cards WHERE id = :cardId")
    fun getCardById(cardId: Long): Flow<CreditCard?>

    @Query("SELECT * FROM credit_cards WHERE id = :cardId")
    suspend fun getCardByIdOnce(cardId: Long): CreditCard?

    @Insert
    suspend fun insertCard(card: CreditCard): Long

    @Update
    suspend fun updateCard(card: CreditCard)

    @Delete
    suspend fun deleteCard(card: CreditCard)

    @Query("DELETE FROM credit_cards WHERE id = :cardId")
    suspend fun deleteCardById(cardId: Long)

    @Query("DELETE FROM credit_cards")
    suspend fun deleteAllCards()
}
