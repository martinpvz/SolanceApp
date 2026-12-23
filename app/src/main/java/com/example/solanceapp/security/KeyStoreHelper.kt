@file:Suppress("DEPRECATION")

package com.example.solanceapp.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import androidx.core.content.edit
import java.security.SecureRandom

/**
 * Gestiona la passphrase de SQLCipher.
 * La passphrase se genera aleatoriamente la primera vez y se persiste
 * en EncryptedSharedPreferences (respaldada por Android KeyStore).
 *
 * Se conserva esta API para no cambiar el almacén de la clave de instalaciones existentes;
 * sustituirla sin una migración explícita haría ilegible su base SQLCipher.
 */
object KeyStoreHelper {

    private const val ENCRYPTED_PREFS_NAME = "solance_encrypted_prefs"
    private const val KEY_DB_PASSPHRASE = "db_passphrase"
    private const val KEY_BACKUP_PASSWORD = "backup_password"
    private const val PASSPHRASE_BYTES = 32

    @Synchronized
    fun getDatabaseKey(context: Context): ByteArray {
        val prefs = encryptedPrefs(context)
        val existingHex = prefs.getString(KEY_DB_PASSPHRASE, null)
        if (existingHex != null) return hexToBytes(existingHex)

        val fresh = ByteArray(PASSPHRASE_BYTES).also { SecureRandom().nextBytes(it) }
        // Escritura síncrona y verificada: si el proceso muere con la clave sin guardar,
        // la base recién creada quedaría ilegible para siempre.
        prefs.edit(commit = true) { putString(KEY_DB_PASSPHRASE, bytesToHex(fresh)) }
        check(prefs.getString(KEY_DB_PASSPHRASE, null) == bytesToHex(fresh)) {
            "No fue posible guardar la clave de la base de datos"
        }
        return fresh
    }

    /** Contraseña que eligió la persona para sus respaldos automáticos. */
    @Synchronized
    fun backupPassword(context: Context): String? = encryptedPrefs(context).getString(KEY_BACKUP_PASSWORD, null)

    @Synchronized
    fun setBackupPassword(context: Context, password: String?) =
        encryptedPrefs(context).edit(commit = true) { if (password == null) remove(KEY_BACKUP_PASSWORD) else putString(KEY_BACKUP_PASSWORD, password) }

    /** Abrirlo descifra sus llaves cada vez: se hace una sola. Siempre se llama con el candado de este objeto. */
    private fun encryptedPrefs(context: Context): SharedPreferences = opened ?: open(context.applicationContext).also { opened = it }

    private var opened: SharedPreferences? = null

    private fun open(context: Context): SharedPreferences = EncryptedSharedPreferences.create(
        context,
        ENCRYPTED_PREFS_NAME,
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    private fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }

    private fun hexToBytes(hex: String): ByteArray {
        require(hex.length == PASSPHRASE_BYTES * 2 && hex.all { it.digitToIntOrNull(16) != null }) {
            "La clave cifrada de la base de datos no es válida"
        }
        return ByteArray(hex.length / 2) { i ->
            ((Character.digit(hex[i * 2], 16) shl 4) + Character.digit(hex[i * 2 + 1], 16)).toByte()
        }
    }
}
