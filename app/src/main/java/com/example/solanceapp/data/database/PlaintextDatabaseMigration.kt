package com.example.solanceapp.data.database

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.FileInputStream

/**
 * Converts the database created by releases prior to SQLCipher without ever discarding it.
 *
 * The original file is moved aside, Room creates a fresh encrypted schema, and rows are copied
 * in foreign-key order. The plaintext source is removed only after integrity and row-count checks.
 * If anything fails, the encrypted work file is discarded and the original is restored.
 */
object PlaintextDatabaseMigration {
    private const val SQLITE_HEADER = "SQLite format 3\u0000"
    private const val BACKUP_SUFFIX = ".plaintext-migration-backup"
    private val tables = listOf(
        "credit_cards",
        "transactions",
        "payments",
        "user_profile",
        "installment_payments",
    )
    private val legacyDefaults = mapOf(
        "transactions" to mapOf(
            "isInstallment" to 0L,
            "installmentMonths" to 0L,
            "installmentMonthlyAmount" to 0.0,
            "installmentsPaid" to 0L,
            "installmentsPrepaid" to 0L,
        )
    )

    fun prepare(context: Context, databaseName: String): File? {
        val database = context.getDatabasePath(databaseName)
        val backup = File(database.parentFile, database.name + BACKUP_SUFFIX)

        if (backup.exists()) {
            // A previous conversion was interrupted. The named backup is the authoritative
            // plaintext copy; any database at the regular path is only an unfinished work file.
            check(hasPlaintextHeader(backup)) {
                "La copia de recuperación de la base de datos no es válida."
            }
            if (database.exists()) context.deleteDatabase(databaseName)
            deleteSidecarFiles(database)
            check(backup.renameTo(database)) { "No fue posible restaurar la base de datos original." }
        }

        if (!database.exists() || !hasPlaintextHeader(database)) return null

        checkpointAndValidate(database)
        check(database.renameTo(backup)) { "No fue posible preparar la base de datos para cifrarla." }
        deleteSidecarFiles(database)
        return backup
    }

    fun copyIntoEncryptedDatabase(
        context: Context,
        databaseName: String,
        encryptedDatabase: AppDatabase,
        plaintextBackup: File,
    ) {
        var source: SQLiteDatabase? = null
        try {
            source = SQLiteDatabase.openDatabase(
                plaintextBackup.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY,
            )
            val plaintext = requireNotNull(source)
            checkIntegrity(plaintext)
            val target = encryptedDatabase.openHelper.writableDatabase
            val sourceCounts = mutableMapOf<String, Long>()

            target.beginTransaction()
            try {
                tables.forEach { table ->
                    if (!plaintext.hasTable(table)) return@forEach
                    val sourceColumns = plaintext.columnsFor(table)
                    val targetColumns = target.query("PRAGMA table_info(`${table}`)").use { cursor ->
                        buildList {
                            val nameIndex = cursor.getColumnIndexOrThrow("name")
                            while (cursor.moveToNext()) add(cursor.getString(nameIndex))
                        }
                    }
                    val defaults = legacyDefaults[table].orEmpty()
                    val columns = targetColumns.filter { it in sourceColumns || it in defaults }
                    check(columns.isNotEmpty()) { "La tabla $table no tiene columnas compatibles." }

                    val quotedColumns = columns.joinToString(",") { "`${it}`" }
                    val sourceSelectColumns = columns.filter { it in sourceColumns }
                    val quotedSourceColumns = sourceSelectColumns.joinToString(",") { "`${it}`" }
                    val placeholders = List(columns.size) { "?" }.joinToString(",")
                    val insert = target.compileStatement(
                        "INSERT OR ABORT INTO `${table}` ($quotedColumns) VALUES ($placeholders)"
                    )
                    val cursor = plaintext.rawQuery(
                        "SELECT $quotedSourceColumns FROM `${table}`",
                        null,
                    )
                    cursor.use {
                        var count = 0L
                        while (it.moveToNext()) {
                            insert.clearBindings()
                            columns.forEachIndexed { index, column ->
                                val sourceIndex = it.getColumnIndex(column)
                                if (sourceIndex >= 0) {
                                    insert.bindCursorValue(index + 1, it, sourceIndex)
                                } else {
                                    insert.bindDefaultValue(index + 1, defaults.getValue(column))
                                }
                            }
                            insert.executeInsert()
                            count++
                        }
                        sourceCounts[table] = count
                    }
                }
                target.setTransactionSuccessful()
            } finally {
                target.endTransaction()
            }

            sourceCounts.forEach { (table, expected) ->
                val actual = target.query("SELECT COUNT(*) FROM `${table}`").use {
                    check(it.moveToFirst())
                    it.getLong(0)
                }
                check(actual == expected) {
                    "La verificación de $table falló: se esperaban $expected filas y se copiaron $actual."
                }
            }

            val targetIntegrity = target.query("PRAGMA integrity_check").use {
                check(it.moveToFirst()) { "No fue posible verificar la base cifrada." }
                it.getString(0)
            }
            check(targetIntegrity.equals("ok", ignoreCase = true)) {
                "La verificación de la base cifrada falló: $targetIntegrity"
            }

            check(plaintextBackup.delete()) {
                "Los datos se cifraron, pero no se pudo retirar la copia temporal sin cifrar."
            }
        } catch (error: Throwable) {
            encryptedDatabase.close()
            context.deleteDatabase(databaseName)
            val original = context.getDatabasePath(databaseName)
            check(plaintextBackup.renameTo(original)) {
                "Falló el cifrado y también la restauración de la base original."
            }
            throw error
        } finally {
            source?.close()
        }
    }

    private fun checkpointAndValidate(database: File) {
        val sqlite = SQLiteDatabase.openDatabase(
            database.absolutePath,
            null,
            SQLiteDatabase.OPEN_READWRITE,
        )
        try {
            checkIntegrity(sqlite)
            sqlite.rawQuery("PRAGMA wal_checkpoint(FULL)", null).use { it.moveToFirst() }
        } finally {
            sqlite.close()
        }
    }

    private fun checkIntegrity(database: SQLiteDatabase) {
        val result = database.rawQuery("PRAGMA integrity_check", null).use {
            check(it.moveToFirst()) { "No fue posible verificar la base de datos." }
            it.getString(0)
        }
        check(result.equals("ok", ignoreCase = true)) { "La base de datos original está dañada: $result" }
    }

    private fun SQLiteDatabase.hasTable(table: String): Boolean = rawQuery(
        "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ? LIMIT 1",
        arrayOf(table),
    ).use { it.moveToFirst() }

    private fun SQLiteDatabase.columnsFor(table: String): List<String> =
        rawQuery("PRAGMA table_info(`${table}`)", null).use { cursor ->
            buildList {
                val nameIndex = cursor.getColumnIndexOrThrow("name")
                while (cursor.moveToNext()) add(cursor.getString(nameIndex))
            }
        }

    private fun androidx.sqlite.db.SupportSQLiteStatement.bindCursorValue(
        parameter: Int,
        cursor: Cursor,
        column: Int,
    ) {
        when (cursor.getType(column)) {
            Cursor.FIELD_TYPE_NULL -> bindNull(parameter)
            Cursor.FIELD_TYPE_INTEGER -> bindLong(parameter, cursor.getLong(column))
            Cursor.FIELD_TYPE_FLOAT -> bindDouble(parameter, cursor.getDouble(column))
            Cursor.FIELD_TYPE_STRING -> bindString(parameter, cursor.getString(column))
            Cursor.FIELD_TYPE_BLOB -> bindBlob(parameter, cursor.getBlob(column))
            else -> error("Tipo de dato SQLite no soportado.")
        }
    }

    private fun androidx.sqlite.db.SupportSQLiteStatement.bindDefaultValue(
        parameter: Int,
        value: Any,
    ) {
        when (value) {
            is Long -> bindLong(parameter, value)
            is Double -> bindDouble(parameter, value)
            is String -> bindString(parameter, value)
            else -> error("Valor predeterminado SQLite no soportado.")
        }
    }

    private fun hasPlaintextHeader(file: File): Boolean {
        if (file.length() < SQLITE_HEADER.length) return false
        val header = ByteArray(SQLITE_HEADER.length)
        FileInputStream(file).use { input ->
            if (input.read(header) != header.size) return false
        }
        return header.toString(Charsets.US_ASCII) == SQLITE_HEADER
    }

    private fun deleteSidecarFiles(database: File) {
        File(database.absolutePath + "-wal").delete()
        File(database.absolutePath + "-shm").delete()
    }
}
