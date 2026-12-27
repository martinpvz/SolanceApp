package com.example.solanceapp.data.database

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/** Crea la base tal como la dejó la versión 2.0.0 y la abre con la actual: Room valida cada tabla. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class MigrationTest {
    @Test fun `version 9 data survives the update`() = migrates(from = 9)

    @Test fun `version 10 data survives the update`() = migrates(from = 10)

    @Test fun `version 11 data survives the update`() = migrates(from = 11)

    @Test fun `version 12 data survives and what was owed to you belongs to someone else`() = migrates(from = 12, extra = { db ->
        fun buy(id: Int, amount: Double, reimbursable: Int, at: Long?) = db.execSQL("INSERT INTO transactions (id, cardId, description, amount, category, date, notes, markedAsPaid, isInstallment, " +
            "installmentMonths, installmentMonthlyAmount, installmentsPaid, installmentsPrepaid, tags, reimbursable, reimbursedAt, duplicateReviewed) VALUES ($id, 1, 'Cena', $amount, 'General', 5, '', 0, 0, 0, 0, 0, 0, '', $reimbursable, $at, 0)")
        buy(1, 100.5, 0, null); buy(2, 200.0, 1, null); buy(3, 300.1, 1, 77L)
        db.execSQL("INSERT INTO payments (cardId, transactionId, amount, date, notes, kind) VALUES (1, 3, 100.0, 6, '', 'REFUND')")
    }) { db ->
        db.query("SELECT split, reimbursable, reimbursedAt FROM transactions ORDER BY id").use {
            val rows = generateSequence { if (it.moveToNext()) listOf(it.getString(0), it.getInt(1), it.isNull(2)) else null }.toList()
            assertEquals(listOf(listOf("", 0, true), listOf("Alguien|1", 0, true), listOf("Alguien|1|20010@77", 0, true)), rows)
        }
    }

    @Test fun `version 13 data survives and no purchase starts with a reminder`() = migrates(from = 13, extra = { db ->
        db.execSQL("INSERT INTO transactions (id, cardId, description, amount, category, date, notes, markedAsPaid, isInstallment, installmentMonths, " +
            "installmentMonthlyAmount, installmentsPaid, installmentsPrepaid, tags, reimbursable, duplicateReviewed, split) VALUES (1, 1, 'Cena', 100.5, 'General', 5, '', 0, 0, 0, 0, 0, 0, '', 0, 0, '|1;Papá|1')")
    }) { db ->
        db.query("SELECT split, reminder FROM transactions").use { it.moveToFirst(); assertEquals("|1;Papá|1" to "", it.getString(0) to it.getString(1)) }
    }

    @Test fun `version 14 cards keep their cashback and start without miles`() = migrates(from = 14) { db ->
        db.query("SELECT cashback, rewards FROM credit_cards").use { it.moveToFirst(); assertEquals("1234" to "", it.getString(0) to it.getString(1)) }
    }

    private fun migrates(from: Int, extra: (SQLiteDatabase) -> Unit = {}, check: (androidx.sqlite.db.SupportSQLiteDatabase) -> Unit = {}) {
        val context = RuntimeEnvironment.getApplication()
        val file = context.getDatabasePath("migration.db").apply { parentFile?.mkdirs(); delete() }
        val schema = JSONObject(File("schemas/com.example.solanceapp.data.database.AppDatabase/$from.json").readText()).getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                entity.optJSONArray("indices")?.let { indices ->
                    for (j in 0 until indices.length()) db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.version = from
            val columns = entities.let { all -> (0 until all.length()).map(all::getJSONObject).first { it.getString("tableName") == "credit_cards" } }
                .getJSONArray("fields")
            // Rellena cada columna obligatoria según su tipo para no depender del modelo actual.
            val values = (0 until columns.length()).map(columns::getJSONObject).filter { it.optBoolean("notNull") }.associate {
                it.getString("columnName") to when (it.getString("columnName")) {
                    "cardType" -> "'VISA'"; "bankType" -> "'BBVA'"; "cardNickname" -> "'Vieja'"
                    else -> if (it.getString("affinity") == "TEXT") "'1234'" else "1"
                }
            }
            db.execSQL("INSERT INTO credit_cards (${values.keys.joinToString { "`$it`" }}) VALUES (${values.values.joinToString()})")
            extra(db)
        }
        val room = Room.databaseBuilder(context, AppDatabase::class.java, "migration.db").addMigrations(*DatabaseMigrations.ALL)
            .allowMainThreadQueries().build()
        try {
            val db = room.openHelper.writableDatabase
            check(db)
            db.query("SELECT annualFee, cashback FROM credit_cards").use { 
                it.moveToFirst()
                // La 11 ya tenía estas columnas: se conserva lo guardado. Antes nacen vacías.
                assertEquals(if (from >= 11) 1.0 else 0.0, it.getDouble(0), 0.0)
                assertEquals(if (from >= 11) "1234" else "", it.getString(1))
            }
            db.query("SELECT COUNT(*) FROM sqlite_master WHERE type = 'index' AND name = 'index_detected_purchases_transactionId'").use {
                it.moveToFirst(); assertEquals(1, it.getInt(0))
            }
            db.query("SELECT cardNickname FROM credit_cards").use { assertTrue(it.moveToFirst()); assertEquals("Vieja", it.getString(0)) }
            listOf("detected_purchases", "recurring_expenses", "category_budgets", "merchant_rules", "statement_checks").forEach { table ->
                db.query("SELECT COUNT(*) FROM $table").use { it.moveToFirst(); assertEquals(0, it.getInt(0)) }
            }
        } finally { room.close() }
    }
}
