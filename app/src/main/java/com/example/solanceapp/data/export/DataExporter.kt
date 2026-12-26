package com.example.solanceapp.data.export

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.security.BackupCrypto
import com.google.gson.GsonBuilder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Clase para exportar todos los datos de la app a JSON.
 */
class DataExporter(
    private val context: Context,
    private val repository: FinanceRepository,
    private val preferences: UserPreferencesRepository? = null,
) {
    private val gson = GsonBuilder()
        .setPrettyPrinting()
        .create()

    /** Exporta todos los datos a un archivo cifrado y devuelve dónde quedó. */
    suspend fun exportData(password: CharArray): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            Result.success(saveToFile(encryptedBackup(password)))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Todos los datos en JSON cifrado. Borra [password] al terminar. */
    suspend fun encryptedBackup(password: CharArray): ByteArray = try {
        val snapshot = repository.createBackupSnapshot()
        val exportData = ExportData(
            exportDate = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault()).format(Date()),
            userProfile = snapshot.userProfile,
            cards = snapshot.cards.map { CardData(it.card, it.transactions, it.payments, installmentPayments = emptyList()) },
            recurring = snapshot.recurring,
            budgets = snapshot.budgets,
            merchantRules = snapshot.merchantRules,
            statementChecks = snapshot.statementChecks,
            people = preferences?.frequentPeopleFlow?.first(),
        )
        BackupCrypto.encrypt(gson.toJson(exportData).toByteArray(Charsets.UTF_8), password)
    } finally {
        password.fill('\u0000')
    }

    /**
     * Guarda el JSON en un archivo en Downloads.
     */
    private fun saveToFile(payload: ByteArray): Uri {
        val fileName = "solance_backup_${System.currentTimeMillis()}.solance"
        
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10+ usa MediaStore
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val uri = context.contentResolver.insert(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                contentValues
            ) ?: throw Exception("No se pudo crear el archivo")

            try {
                context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                    outputStream.write(payload)
                } ?: throw Exception("No se pudo escribir en el archivo")
                check(
                    context.contentResolver.update(
                        uri,
                        ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                        null,
                        null,
                    ) == 1
                ) { "No se pudo finalizar el archivo de respaldo" }
                uri
            } catch (error: Throwable) {
                context.contentResolver.delete(uri, null, null)
                throw error
            }
        } else {
            // Android 9: crear en caché privada evita pedir permiso de almacenamiento.
            // El selector de compartir permite que el usuario lo guarde donde prefiera.
            val backupDir = java.io.File(context.cacheDir, "backups").apply {
                check(exists() || mkdirs()) { "No se pudo preparar el respaldo" }
            }
            val file = java.io.File(backupDir, fileName)
            try {
                file.writeBytes(payload)
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            } catch (error: Throwable) {
                file.delete()
                throw error
            }
        }
    }

}
