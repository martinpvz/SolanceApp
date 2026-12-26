package com.example.solanceapp.data.dao

import androidx.room.*
import com.example.solanceapp.data.model.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE cardId = :cardId ORDER BY date DESC")
    fun getTransactionsByCard(cardId: Long): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE cardId = :cardId ORDER BY date DESC")
    suspend fun getTransactionsByCardOnce(cardId: Long): List<Transaction>

    @Query("SELECT * FROM transactions ORDER BY date DESC")
    fun getAllTransactions(): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE id = :transactionId")
    fun getTransactionById(transactionId: Long): Flow<Transaction?>

    @Query("SELECT * FROM transactions WHERE id IN (:ids)")
    suspend fun getTransactionsByIdsOnce(ids: List<Long>): List<Transaction>

    @Query("SELECT * FROM transactions WHERE id = :transactionId")
    suspend fun getTransactionByIdOnce(transactionId: Long): Transaction?

    @Query("SELECT * FROM transactions WHERE date >= :from AND date < :until ORDER BY date DESC")
    suspend fun getTransactionsBetweenOnce(from: Long, until: Long): List<Transaction>

    @Query("SELECT * FROM transactions WHERE reminder <> ''")
    fun getTransactionsWithReminder(): Flow<List<Transaction>>

    @Query("UPDATE transactions SET reminder = :reminder WHERE id = :transactionId")
    suspend fun setReminder(transactionId: Long, reminder: String)

    @Query("SELECT reminder FROM transactions WHERE id = :transactionId")
    suspend fun getReminder(transactionId: Long): String?

    @Insert
    suspend fun insertTransaction(transaction: Transaction): Long

    @Update
    suspend fun updateTransaction(transaction: Transaction)

    @Delete
    suspend fun deleteTransaction(transaction: Transaction)

    @Query("DELETE FROM transactions WHERE cardId = :cardId")
    suspend fun deleteAllTransactionsByCard(cardId: Long)

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()
}
