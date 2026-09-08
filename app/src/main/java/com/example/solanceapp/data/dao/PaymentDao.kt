package com.example.solanceapp.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.solanceapp.data.model.Payment
import kotlinx.coroutines.flow.Flow

@Dao
interface PaymentDao {

    @Query("SELECT * FROM payments ORDER BY date DESC, id DESC")
    fun getAllPayments(): Flow<List<Payment>>

    @Query("SELECT * FROM payments WHERE cardId = :cardId ORDER BY date DESC, id DESC")
    fun getPaymentsByCard(cardId: Long): Flow<List<Payment>>

    @Query("SELECT * FROM payments WHERE cardId = :cardId ORDER BY date DESC, id DESC")
    suspend fun getPaymentsByCardOnce(cardId: Long): List<Payment>

    @Query("SELECT * FROM payments WHERE transactionId = :transactionId ORDER BY date DESC, id DESC")
    fun getPaymentsByTransaction(transactionId: Long): Flow<List<Payment>>

    @Query("SELECT * FROM payments WHERE transactionId = :transactionId ORDER BY date DESC, id DESC")
    suspend fun getPaymentsByTransactionOnce(transactionId: Long): List<Payment>

    @Query("SELECT * FROM payments WHERE id = :paymentId")
    fun getPaymentById(paymentId: Long): Flow<Payment?>

    @Query("SELECT * FROM payments WHERE id = :paymentId")
    suspend fun getPaymentByIdOnce(paymentId: Long): Payment?

    @Insert
    suspend fun insertPayment(payment: Payment): Long

    @Update
    suspend fun updatePayment(payment: Payment)

    @Query("DELETE FROM payments WHERE id = :paymentId")
    suspend fun deletePaymentById(paymentId: Long)

    @Query("DELETE FROM payments")
    suspend fun deleteAllPayments()
}
