package com.example.solanceapp.data.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Every released schema transition is explicit. A missing migration must fail loudly instead
 * of silently deleting the user's financial history.
 */
object DatabaseMigrations {
    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `isInstallment` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `installmentMonths` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `installmentMonthlyAmount` REAL NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `installmentsPaid` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `installmentsPrepaid` INTEGER NOT NULL DEFAULT 0")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `installment_payments` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `transactionId` INTEGER NOT NULL,
                    `paymentId` INTEGER NOT NULL,
                    `periodStartDate` INTEGER NOT NULL,
                    `periodEndDate` INTEGER NOT NULL,
                    `monthNumber` INTEGER NOT NULL,
                    `amount` REAL NOT NULL,
                    `isPrepayment` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    FOREIGN KEY(`transactionId`) REFERENCES `transactions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(`paymentId`) REFERENCES `payments`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_installment_payments_transactionId` ON `installment_payments` (`transactionId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_installment_payments_paymentId` ON `installment_payments` (`paymentId`)")
        }
    }

    val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_date` ON `transactions` (`date`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_cardId_date` ON `transactions` (`cardId`, `date`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_date` ON `payments` (`date`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_cardId_date` ON `payments` (`cardId`, `date`)")
        }
    }

    val MIGRATION_8_9 = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `credit_cards` ADD COLUMN `customGradientId` TEXT DEFAULT NULL")
        }
    }

    /** Compras por revisar, gastos recurrentes y presupuestos. No toca las tablas existentes. */
    val MIGRATION_9_10 = object : Migration(9, 10) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `detected_purchases` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `amount` REAL NOT NULL,
                    `currencyCode` TEXT NOT NULL,
                    `merchant` TEXT NOT NULL,
                    `category` TEXT NOT NULL,
                    `cardLastDigits` TEXT,
                    `cardId` INTEGER,
                    `bankName` TEXT NOT NULL,
                    `installmentMonths` INTEGER NOT NULL,
                    `postedAt` INTEGER NOT NULL,
                    `reports` TEXT NOT NULL,
                    `status` TEXT NOT NULL,
                    `transactionId` INTEGER,
                    `createdAt` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_detected_purchases_status` ON `detected_purchases` (`status`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_detected_purchases_postedAt` ON `detected_purchases` (`postedAt`)")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `recurring_expenses` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `cardId` INTEGER NOT NULL,
                    `description` TEXT NOT NULL,
                    `amount` REAL NOT NULL,
                    `category` TEXT NOT NULL,
                    `frequency` TEXT NOT NULL,
                    `nextDate` INTEGER NOT NULL,
                    `anchorDay` INTEGER NOT NULL,
                    `autoRegister` INTEGER NOT NULL,
                    `active` INTEGER NOT NULL,
                    `lastTransactionId` INTEGER,
                    `createdAt` INTEGER NOT NULL,
                    FOREIGN KEY(`cardId`) REFERENCES `credit_cards`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_expenses_cardId` ON `recurring_expenses` (`cardId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_expenses_nextDate` ON `recurring_expenses` (`nextDate`)")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `category_budgets` (
                    `category` TEXT NOT NULL,
                    `monthlyLimit` REAL NOT NULL,
                    `alertedMonth` TEXT NOT NULL,
                    `alertedLevel` INTEGER NOT NULL,
                    PRIMARY KEY(`category`)
                )
                """.trimIndent()
            )
        }
    }

    val ALL = arrayOf(MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
}
