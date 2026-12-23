package com.example.solanceapp.data.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import com.example.solanceapp.data.preferences.AutoBackupSettings
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.security.KeyStoreHelper
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** Contraseña de los respaldos automáticos, en el almacén cifrado del teléfono. */
class BackupPasswords @Inject constructor(@ApplicationContext private val context: Context) {
    fun get(): String? = KeyStoreHelper.backupPassword(context)
    fun set(password: String?) = KeyStoreHelper.setBackupPassword(context, password)
}

/** La carpeta que eligió la persona, a través del selector de archivos de Android. */
class BackupFolder @Inject constructor(@ApplicationContext private val context: Context) {
    fun keepAccess(tree: Uri) = context.contentResolver.takePersistableUriPermission(tree, ACCESS)

    fun releaseAccess(tree: Uri) {
        // Si ya se había revocado desde el teléfono no queda nada que soltar.
        runCatching { context.contentResolver.releasePersistableUriPermission(tree, ACCESS) }
    }

    fun write(tree: Uri, name: String, payload: ByteArray): Uri {
        val resolver = context.contentResolver
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val file = checkNotNull(DocumentsContract.createDocument(resolver, parent, "application/octet-stream", name)) { "no se pudo crear el archivo" }
        try {
            checkNotNull(resolver.openOutputStream(file)) { "no se pudo escribir el archivo" }.use { it.write(payload) }
        } catch (error: Throwable) {
            delete(file)
            throw error
        }
        return file
    }

    fun delete(file: Uri) { runCatching { DocumentsContract.deleteDocument(context.contentResolver, file) } }

    private companion object {
        const val ACCESS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}

/** Guarda cada semana una copia cifrada y conserva las últimas [KEEP]. */
@Singleton
class AutoBackup @Inject constructor(
    @ApplicationContext private val context: Context,
    private val finance: FinanceRepository,
    private val preferences: UserPreferencesRepository,
    private val folder: BackupFolder,
    private val passwords: BackupPasswords,
) {
    private val turn = Mutex()

    val settings: Flow<AutoBackupSettings> get() = preferences.autoBackupFlow

    /** Guarda la primera copia en el momento: si la carpeta no sirve, se sabe ahora y no en una semana. */
    suspend fun enable(tree: Uri, password: String) = withContext(Dispatchers.IO) {
        turn.withLock {
            val previous = preferences.autoBackupFlow.first()
            folder.keepAccess(tree)
            val file = try {
                save(tree, password)
            } catch (error: Throwable) {
                if (previous.folder != tree.toString()) folder.releaseAccess(tree)
                throw error
            }
            passwords.set(password)
            previous.folder?.takeIf { it != tree.toString() }?.let { folder.releaseAccess(Uri.parse(it)) }
            // Las copias de otra carpeta se quedan donde están: ya no le toca a la app borrarlas.
            val files = if (previous.folder == tree.toString()) previous.files else emptyList()
            finish(tree, files + file.toString(), System.currentTimeMillis())
        }
    }

    /** Las copias ya guardadas se conservan. */
    suspend fun disable() = withContext(Dispatchers.IO) {
        turn.withLock {
            preferences.autoBackupFlow.first().folder?.let { folder.releaseAccess(Uri.parse(it)) }
            passwords.set(null)
            preferences.setAutoBackup(AutoBackupSettings())
        }
    }

    suspend fun runIfDue(now: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
        turn.withLock {
            val current = preferences.autoBackupFlow.first()
            val tree = current.folder?.let(Uri::parse) ?: return@withLock
            if (!current.failed && now - current.lastAt < EVERY_MILLIS) return@withLock
            // Una app vacía no debe desplazar a las copias que sí tienen datos.
            if (finance.getAllCards().first().isEmpty()) return@withLock
            try {
                val password = checkNotNull(passwords.get()) { "falta la contraseña" }
                finish(tree, current.files + save(tree, password).toString(), now)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                preferences.setAutoBackup(current.copy(failed = true))
                throw error
            }
        }
    }

    private suspend fun save(tree: Uri, password: String): Uri =
        folder.write(tree, "solance_auto_${LocalDate.now()}.solance", DataExporter(context, finance).encryptedBackup(password.toCharArray()))

    /** Solo se borran archivos que creó la app, y nunca antes de tener el nuevo. */
    private suspend fun finish(tree: Uri, files: List<String>, now: Long) {
        files.dropLast(KEEP).forEach { folder.delete(Uri.parse(it)) }
        preferences.setAutoBackup(AutoBackupSettings(tree.toString(), files.takeLast(KEEP), now, failed = false))
        preferences.setLastBackup(now)
    }

    companion object {
        const val KEEP = 4
        private const val EVERY_MILLIS = 7 * 86_400_000L

        /** Nombre legible de la carpeta: «Documentos» y no su dirección interna. */
        fun folderName(tree: String): String = runCatching {
            DocumentsContract.getTreeDocumentId(Uri.parse(tree)).substringAfter(':').substringAfterLast('/')
        }.getOrNull().orEmpty().ifBlank { "tu carpeta" }
    }
}
