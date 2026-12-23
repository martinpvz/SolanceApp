package com.example.solanceapp.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.example.solanceapp.data.model.CategoryBudget
import com.example.solanceapp.data.model.DetectedPurchase
import com.example.solanceapp.data.model.RecurringExpense
import kotlinx.coroutines.flow.Flow

/** Compras detectadas, gastos recurrentes y presupuestos. */
@Dao
interface PlanningDao {
    @Query("SELECT * FROM detected_purchases WHERE status = 'PENDING' ORDER BY postedAt DESC, id DESC")
    fun pendingPurchases(): Flow<List<DetectedPurchase>>

    @Query("SELECT * FROM detected_purchases WHERE id = :id")
    suspend fun detectedPurchase(id: Long): DetectedPurchase?

    @Query("SELECT * FROM detected_purchases WHERE postedAt >= :since ORDER BY postedAt DESC")
    suspend fun detectedSince(since: Long): List<DetectedPurchase>

    @Query("SELECT * FROM detected_purchases WHERE transactionId IS NOT NULL")
    fun savedDetections(): Flow<List<DetectedPurchase>>

    @Query("SELECT * FROM detected_purchases WHERE transactionId IS NOT NULL")
    suspend fun savedDetectionsOnce(): List<DetectedPurchase>

    @Insert suspend fun insertDetected(purchase: DetectedPurchase): Long
    @Update suspend fun updateDetected(purchase: DetectedPurchase)

    @Query("DELETE FROM detected_purchases WHERE status != 'PENDING' AND postedAt < :before")
    suspend fun pruneDetected(before: Long)

    @Query("DELETE FROM detected_purchases") suspend fun deleteAllDetected()

    @Query("SELECT * FROM recurring_expenses ORDER BY active DESC, nextDate, id")
    fun recurring(): Flow<List<RecurringExpense>>

    @Query("SELECT * FROM recurring_expenses ORDER BY id")
    suspend fun recurringOnce(): List<RecurringExpense>

    @Query("SELECT * FROM recurring_expenses WHERE active = 1 AND nextDate <= :day ORDER BY nextDate")
    suspend fun recurringDue(day: Long): List<RecurringExpense>

    @Query("SELECT * FROM recurring_expenses WHERE id = :id")
    suspend fun recurringById(id: Long): RecurringExpense?

    @Upsert suspend fun upsertRecurring(expense: RecurringExpense): Long
    @Delete suspend fun deleteRecurring(expense: RecurringExpense)
    @Query("DELETE FROM recurring_expenses") suspend fun deleteAllRecurring()

    @Query("SELECT * FROM category_budgets ORDER BY category")
    fun budgets(): Flow<List<CategoryBudget>>

    @Query("SELECT * FROM category_budgets ORDER BY category")
    suspend fun budgetsOnce(): List<CategoryBudget>

    @Upsert suspend fun upsertBudget(budget: CategoryBudget)

    @Query("UPDATE category_budgets SET alertedMonth = :month, alertedLevel = :level WHERE category = :category")
    suspend fun markBudgetAlerted(category: String, month: String, level: Int)

    @Query("DELETE FROM category_budgets WHERE category = :category") suspend fun deleteBudget(category: String)
    @Query("DELETE FROM category_budgets") suspend fun deleteAllBudgets()
}
