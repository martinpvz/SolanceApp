package com.example.solanceapp.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCryptoTest {
    @Test
    fun `encrypted backup round trips and is not plaintext`() {
        val plaintext = "{\"amount\":1234.56}".toByteArray()
        val encrypted = BackupCrypto.encrypt(plaintext, "correct-horse".toCharArray())

        assertTrue(BackupCrypto.isEncrypted(encrypted))
        assertFalse(encrypted.toString(Charsets.ISO_8859_1).contains("1234.56"))
        assertArrayEquals(
            plaintext,
            BackupCrypto.decrypt(encrypted, "correct-horse".toCharArray()),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `wrong password cannot decrypt backup`() {
        val encrypted = BackupCrypto.encrypt("secret".toByteArray(), "correct-horse".toCharArray())
        BackupCrypto.decrypt(encrypted, "wrong-password".toCharArray())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `short export password is rejected`() {
        BackupCrypto.encrypt("secret".toByteArray(), "short".toCharArray())
    }

    @Test
    fun `legacy JSON is accepted only with an explicitly blank password`() {
        val legacy = "{\"version\":\"1.1\"}".toByteArray()

        assertArrayEquals(
            legacy,
            BackupCrypto.decryptOrReadLegacy(legacy, charArrayOf()),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun `password cannot silently bypass encryption for legacy JSON`() {
        BackupCrypto.decryptOrReadLegacy(
            "{\"version\":\"1.1\"}".toByteArray(),
            "unexpected-password".toCharArray(),
        )
    }
}
