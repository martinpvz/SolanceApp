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

    /** Devoluciones, etiquetas, otras divisas, anualidad, comercios aprendidos y revisión de estados de cuenta. */
    val MIGRATION_10_11 = object : Migration(10, 11) {
        override fun migrate(db: SupportSQLiteDatabase) {
            listOf(
                "`payments` ADD COLUMN `kind` TEXT NOT NULL DEFAULT 'PAYMENT'",
                "`payments` ADD COLUMN `category` TEXT",
                "`transactions` ADD COLUMN `originalAmount` REAL",
                "`transactions` ADD COLUMN `originalCurrency` TEXT",
                "`transactions` ADD COLUMN `tags` TEXT NOT NULL DEFAULT ''",
                "`transactions` ADD COLUMN `reimbursable` INTEGER NOT NULL DEFAULT 0",
                "`transactions` ADD COLUMN `reimbursedAt` INTEGER",
                "`transactions` ADD COLUMN `duplicateReviewed` INTEGER NOT NULL DEFAULT 0",
                "`credit_cards` ADD COLUMN `annualFee` REAL NOT NULL DEFAULT 0",
                "`credit_cards` ADD COLUMN `annualFeeMonth` INTEGER",
                "`credit_cards` ADD COLUMN `waiverPeriod` TEXT",
                "`credit_cards` ADD COLUMN `waiverSpend` REAL NOT NULL DEFAULT 0",
                "`credit_cards` ADD COLUMN `cashback` TEXT NOT NULL DEFAULT ''",
            ).forEach { db.execSQL("ALTER TABLE $it") }
            db.execSQL("CREATE TABLE IF NOT EXISTS `merchant_rules` (`key` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`category` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`key`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `statement_checks` (`cardId` INTEGER NOT NULL, `cutoffDate` INTEGER NOT NULL, " +
                "`bankTotal` REAL, `checked` TEXT NOT NULL, `finishedAt` INTEGER, PRIMARY KEY(`cardId`, `cutoffDate`), " +
                "FOREIGN KEY(`cardId`) REFERENCES `credit_cards`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        }
    }

    /** Encontrar el aviso de una compra sin recorrer todos. */
    val MIGRATION_11_12 = object : Migration(11, 12) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_detected_purchases_transactionId` ON `detected_purchases` (`transactionId`)")
        }
    }

    /** Compras repartidas entre personas y tarjetas adicionales. Lo que estaba «por cobrar» pasa a ser de alguien más. */
    val MIGRATION_12_13 = object : Migration(12, 13) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `transactions` ADD COLUMN `split` TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE `payments` ADD COLUMN `person` TEXT")
            db.execSQL("ALTER TABLE `credit_cards` ADD COLUMN `additionals` TEXT NOT NULL DEFAULT ''")
            db.execSQL("UPDATE `transactions` SET `split` = 'Alguien|1' WHERE `reimbursable` = 1")
            // Ya se había cobrado: lo que costó, menos lo que devolvió la tienda.
            val net = "CAST(ROUND(`amount` * 100) AS INTEGER) - (SELECT COALESCE(SUM(CAST(ROUND(p.`amount` * 100) AS INTEGER)), 0) " +
                "FROM `payments` p WHERE p.`transactionId` = `transactions`.`id` AND p.`kind` <> 'PAYMENT')"
            db.execSQL("UPDATE `transactions` SET `split` = `split` || '|' || ($net) || '@' || `reimbursedAt` " +
                "WHERE `reimbursable` = 1 AND `reimbursedAt` IS NOT NULL AND ($net) > 0")
            db.execSQL("UPDATE `transactions` SET `reimbursable` = 0, `reimbursedAt` = NULL")
        }
    }

    /** Recordatorios por compra. */
    val MIGRATION_13_14 = object : Migration(13, 14) {
        override fun migrate(db: SupportSQLiteDatabase) = db.execSQL("ALTER TABLE `transactions` ADD COLUMN `reminder` TEXT NOT NULL DEFAULT ''")
    }

    /** Millas y puntos por tarjeta. */
    val MIGRATION_14_15 = object : Migration(14, 15) {
        override fun migrate(db: SupportSQLiteDatabase) = db.execSQL("ALTER TABLE `credit_cards` ADD COLUMN `rewards` TEXT NOT NULL DEFAULT ''")
    }

    val ALL = arrayOf(MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15)
}
