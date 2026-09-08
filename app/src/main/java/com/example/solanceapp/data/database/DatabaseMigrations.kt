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

    val ALL = arrayOf(MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
}
