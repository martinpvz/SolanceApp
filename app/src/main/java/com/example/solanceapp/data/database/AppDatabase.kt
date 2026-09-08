package com.example.solanceapp.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.solanceapp.data.dao.CreditCardDao
import com.example.solanceapp.data.dao.PaymentDao
import com.example.solanceapp.data.dao.TransactionDao
import com.example.solanceapp.data.dao.UserProfileDao
import com.example.solanceapp.data.dao.InstallmentPaymentDao
import com.example.solanceapp.data.model.Converters
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.model.Payment
import com.example.solanceapp.data.model.Transaction
import com.example.solanceapp.data.model.UserProfile
import com.example.solanceapp.data.model.InstallmentPayment

@Database(
    entities = [CreditCard::class, Transaction::class, Payment::class, UserProfile::class, InstallmentPayment::class],
    version = 9,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun creditCardDao(): CreditCardDao
    abstract fun transactionDao(): TransactionDao
    abstract fun paymentDao(): PaymentDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun installmentPaymentDao(): InstallmentPaymentDao
}
