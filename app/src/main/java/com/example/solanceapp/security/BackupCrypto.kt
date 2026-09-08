package com.example.solanceapp.security

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Password-based, authenticated encryption for portable Solance backups. */
object BackupCrypto {
    private val MAGIC = "SOLANCE1".toByteArray(Charsets.US_ASCII)
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val PBKDF2_ITERATIONS = 210_000
    private const val GCM_TAG_BITS = 128

    fun isEncrypted(payload: ByteArray): Boolean =
        payload.size >= MAGIC.size && payload.copyOfRange(0, MAGIC.size).contentEquals(MAGIC)

    fun encrypt(plaintext: ByteArray, password: CharArray): ByteArray {
        require(password.size >= 8) { "La contraseña debe tener al menos 8 caracteres" }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        cipher.updateAAD(MAGIC)
        val ciphertext = cipher.doFinal(plaintext)
        return ByteBuffer.allocate(MAGIC.size + salt.size + iv.size + ciphertext.size)
            .put(MAGIC)
            .put(salt)
            .put(iv)
            .put(ciphertext)
            .array()
    }

    fun decrypt(payload: ByteArray, password: CharArray): ByteArray {
        require(isEncrypted(payload)) { "El archivo no es un respaldo cifrado de Solance" }
        require(password.isNotEmpty()) { "Ingresa la contraseña del respaldo" }
        require(payload.size > MAGIC.size + SALT_BYTES + IV_BYTES + 16) {
            "El respaldo cifrado está incompleto"
        }
        val buffer = ByteBuffer.wrap(payload)
        buffer.position(MAGIC.size)
        val salt = ByteArray(SALT_BYTES).also(buffer::get)
        val iv = ByteArray(IV_BYTES).also(buffer::get)
        val ciphertext = ByteArray(buffer.remaining()).also(buffer::get)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, deriveKey(password, salt), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(MAGIC)
            cipher.doFinal(ciphertext)
        } catch (_: AEADBadTagException) {
            throw IllegalArgumentException("Contraseña incorrecta o respaldo alterado")
        }
    }

    /** Los JSON heredados solo se aceptan cuando el usuario eligió explícitamente contraseña vacía. */
    fun decryptOrReadLegacy(payload: ByteArray, password: CharArray): ByteArray {
        return if (isEncrypted(payload)) {
            decrypt(payload, password)
        } else {
            require(password.isEmpty()) {
                "Los respaldos JSON antiguos se importan dejando la contraseña vacía"
            }
            payload
        }
    }

    private fun deriveKey(password: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, PBKDF2_ITERATIONS, KEY_BITS)
        return try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .encoded
            SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}
