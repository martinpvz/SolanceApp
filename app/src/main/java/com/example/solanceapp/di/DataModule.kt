package com.example.solanceapp.di

import android.content.Context
import androidx.room.Room
import com.example.solanceapp.data.dao.CreditCardDao
import com.example.solanceapp.security.KeyStoreHelper
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import com.example.solanceapp.data.dao.InstallmentPaymentDao
import com.example.solanceapp.data.dao.PaymentDao
import com.example.solanceapp.data.dao.TransactionDao
import com.example.solanceapp.data.dao.UserProfileDao
import com.example.solanceapp.data.database.AppDatabase
import com.example.solanceapp.data.database.DatabaseMigrations
import com.example.solanceapp.data.database.PlaintextDatabaseMigration
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Módulo de Hilt que proporciona las dependencias de datos.
 * 
 * Este módulo enseña a Hilt cómo crear instancias de:
 * - Base de datos Room (AppDatabase)
 * - DAOs (CreditCardDao, TransactionDao, PaymentDao, etc.)
 * - Repositorios (FinanceRepository, UserPreferencesRepository)
 */
@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    /**
     * Provee la instancia única de la base de datos de la aplicación.
     * 
     * @Singleton garantiza que solo habrá una instancia en toda la app.
     */
    private const val DB_NAME = "solance_database"

    @Provides
    @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context
    ): AppDatabase {
        System.loadLibrary("sqlcipher")

        val plaintextBackup = PlaintextDatabaseMigration.prepare(context, DB_NAME)

        val passphrase = KeyStoreHelper.getDatabaseKey(context)
        val factory = SupportOpenHelperFactory(passphrase)

        val database = Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            DB_NAME
        )
            .openHelperFactory(factory)
            .addMigrations(*DatabaseMigrations.ALL)
            .build()

        if (plaintextBackup != null) {
            PlaintextDatabaseMigration.copyIntoEncryptedDatabase(
                context = context,
                databaseName = DB_NAME,
                encryptedDatabase = database,
                plaintextBackup = plaintextBackup,
            )
        }
        return database
    }

    /**
     * Provee el DAO de tarjetas de crédito.
     */
    @Provides
    @Singleton
    fun provideCreditCardDao(database: AppDatabase): CreditCardDao {
        return database.creditCardDao()
    }

    /**
     * Provee el DAO de transacciones.
     */
    @Provides
    @Singleton
    fun provideTransactionDao(database: AppDatabase): TransactionDao {
        return database.transactionDao()
    }

    /**
     * Provee el DAO de pagos.
     */
    @Provides
    @Singleton
    fun providePaymentDao(database: AppDatabase): PaymentDao {
        return database.paymentDao()
    }

    /**
     * Provee el DAO de perfil de usuario.
     */
    @Provides
    @Singleton
    fun provideUserProfileDao(database: AppDatabase): UserProfileDao {
        return database.userProfileDao()
    }

    /**
     * Provee el DAO de pagos a plazos (MSI).
     */
    @Provides
    @Singleton
    fun provideInstallmentPaymentDao(database: AppDatabase): InstallmentPaymentDao {
        return database.installmentPaymentDao()
    }

    /**
     * Provee el repositorio principal de finanzas.
     * 
     * Hilt automáticamente inyecta todos los DAOs necesarios.
     */
    @Provides
    @Singleton
    fun provideFinanceRepository(
        database: AppDatabase,
        creditCardDao: CreditCardDao,
        transactionDao: TransactionDao,
        paymentDao: PaymentDao,
        userProfileDao: UserProfileDao,
        installmentPaymentDao: InstallmentPaymentDao
    ): FinanceRepository {
        return FinanceRepository(
            database = database,
            creditCardDao = creditCardDao,
            transactionDao = transactionDao,
            paymentDao = paymentDao,
            userProfileDao = userProfileDao,
            installmentPaymentDao = installmentPaymentDao
        )
    }

    /**
     * Provee el repositorio de preferencias de usuario.
     */
    @Provides
    @Singleton
    fun provideUserPreferencesRepository(
        @ApplicationContext context: Context
    ): UserPreferencesRepository {
        return UserPreferencesRepository(context)
    }
}
