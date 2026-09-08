package com.example.solanceapp.data.dao

import androidx.room.*
import com.example.solanceapp.data.model.InstallmentPayment
import kotlinx.coroutines.flow.Flow

@Dao
interface InstallmentPaymentDao {
    @Query("SELECT * FROM installment_payments WHERE transactionId = :transactionId ORDER BY monthNumber ASC")
    fun getInstallmentPaymentsByTransaction(transactionId: Long): Flow<List<InstallmentPayment>>
    
    @Insert
    suspend fun insertInstallmentPayments(installmentPayments: List<InstallmentPayment>)
    
    @Query("DELETE FROM installment_payments WHERE transactionId = :transactionId")
    suspend fun deleteInstallmentPaymentsByTransaction(transactionId: Long)
    
    @Query("DELETE FROM installment_payments WHERE paymentId = :paymentId")
    suspend fun deleteInstallmentPaymentsByPayment(paymentId: Long)

    @Query("DELETE FROM installment_payments")
    suspend fun deleteAllInstallments()
}
