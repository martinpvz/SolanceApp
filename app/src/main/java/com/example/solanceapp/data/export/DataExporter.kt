package com.example.solanceapp.data.export

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.security.BackupCrypto
import com.google.gson.GsonBuilder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Clase para exportar todos los datos de la app a JSON.
 */
class DataExporter(
    private val context: Context,
    private val repository: FinanceRepository
) {
    private val gson = GsonBuilder()
        .setPrettyPrinting()
        .create()

    /**
     * Exporta todos los datos a un archivo JSON.
     * @return URI del archivo creado o null si falla
     */
    suspend fun exportData(password: CharArray): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            // Recopilar todos los datos
            val snapshot = repository.createBackupSnapshot()
            val cardDataList = snapshot.cards.map { cardSnapshot ->
                CardData(
                    card = cardSnapshot.card,
                    transactions = cardSnapshot.transactions,
                    payments = cardSnapshot.payments,
                    installmentPayments = emptyList()
                )
            }

            // Crear objeto de exportación
            val exportData = ExportData(
                exportDate = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
                    .format(Date()),
                userProfile = snapshot.userProfile,
                cards = cardDataList,
                recurring = snapshot.recurring,
                budgets = snapshot.budgets,
                merchantRules = snapshot.merchantRules,
                statementChecks = snapshot.statementChecks,
            )

            // Convertir a JSON
            val encrypted = BackupCrypto.encrypt(
                gson.toJson(exportData).toByteArray(Charsets.UTF_8),
                password,
            )

            // Guardar archivo
            val uri = saveToFile(encrypted)
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            password.fill('\u0000')
        }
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
