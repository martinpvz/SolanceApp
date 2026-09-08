package com.example.solanceapp.data.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.solanceapp.data.model.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.*
import org.junit.Assert.*

class PlaintextUpgradeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "upgrade-fixture"
    private var opened: AppDatabase? = null

    @After fun cleanup() {
        opened?.close()
        context.deleteDatabase(name)
        java.io.File(context.getDatabasePath(name).path + ".plaintext-migration-backup").delete()
    }

    @Test fun plaintextPlayDatabaseUpgradesWithoutLosingPayments() = runBlocking {
        context.deleteDatabase(name)
        val legacy = Room.databaseBuilder(context, AppDatabase::class.java, name).build()
        val cardId = legacy.creditCardDao().insertCard(CreditCard(cardNickname="Demo",
            cardType=CardType.VISA,bankType=BankType.OTRO,lastFourDigits="1234",
            creditLimit=10000.0,cutoffDay=15,paymentDueDay=5))
        val txId = legacy.transactionDao().insertTransaction(Transaction(cardId=cardId,
            description="MSI", amount=6304.0,isInstallment=true,installmentMonths=3))
        legacy.paymentDao().insertPayment(Payment(cardId=cardId,transactionId=txId,amount=1850.0))
        legacy.paymentDao().insertPayment(Payment(cardId=cardId,transactionId=txId,amount=800.0))
        legacy.close()

        val backup = requireNotNull(PlaintextDatabaseMigration.prepare(context,name))
        System.loadLibrary("sqlcipher")
        val encrypted = Room.databaseBuilder(context,AppDatabase::class.java,name)
            .openHelperFactory(SupportOpenHelperFactory(ByteArray(32) { 65 }))
            .build().also { opened=it }
        PlaintextDatabaseMigration.copyIntoEncryptedDatabase(context,name,encrypted,backup)

        assertEquals(cardId, encrypted.creditCardDao().getAllCards().first().single().id)
        assertEquals(6304.0, encrypted.transactionDao().getTransactionsByCard(cardId).first().single().amount, 0.0)
        val payments = encrypted.paymentDao().getPaymentsByCard(cardId).first()
        assertEquals(2650.0,payments.sumOf { it.amount },0.0)
        assertTrue(payments.all { it.transactionId == txId })
        assertFalse(backup.exists())
        val header = context.getDatabasePath(name).inputStream().use { input ->
            ByteArray(16).also { input.read(it) }
        }
        assertFalse(header.toString(Charsets.US_ASCII).startsWith("SQLite format 3"))
    }
}
