package com.example.solanceapp.data.export

import io.mockk.coVerify
import android.net.Uri
import com.example.solanceapp.data.model.BankType
import com.example.solanceapp.data.model.CardType
import com.example.solanceapp.data.model.CreditCard
import com.example.solanceapp.data.preferences.AutoBackupSettings
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.data.repository.FinanceBackupSnapshot
import com.example.solanceapp.data.repository.FinanceRepository
import com.example.solanceapp.security.BackupCrypto
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = android.app.Application::class, sdk = [35])
class AutoBackupTest {
    private val tree = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3ADocuments%2FSolance")
    private val settings = MutableStateFlow(AutoBackupSettings())
    private val cards = MutableStateFlow(listOf(CreditCard(1, "Diaria", CardType.VISA, BankType.BBVA, "1234", 10_000.0, 15, 5)))
    private val preferences = mockk<UserPreferencesRepository>(relaxed = true) {
        every { autoBackupFlow } returns settings
        every { frequentPeopleFlow } returns MutableStateFlow(com.example.solanceapp.data.model.FrequentPeople(listOf("Lupita")))
        coEvery { setAutoBackup(any()) } answers { settings.value = firstArg() }
    }
    private val finance = mockk<FinanceRepository>(relaxed = true) {
        every { getAllCards() } returns cards
        coEvery { createBackupSnapshot() } returns FinanceBackupSnapshot(null, emptyList())
    }
    private var secret: String? = null
    private val passwords = mockk<BackupPasswords> { every { get() } answers { secret }; every { set(any()) } answers { secret = firstArg() } }
    private var written = 0
    private var broken = false
    private lateinit var last: ByteArray
    private var reachable = true
    private var sameAddress = false
    private val schedule = mockk<BackupSchedule>(relaxed = true)
    private val folder = mockk<BackupFolder>(relaxed = true) {
        every { hasAccess(any()) } answers { reachable }
        every { write(any(), any(), any()) } answers { check(!broken) { "sin acceso" }; last = thirdArg(); Uri.parse("content://copia/${++written}".let { if (sameAddress) "content://copia/unica" else it }) }
    }
    private val backup = AutoBackup(RuntimeEnvironment.getApplication(), finance, preferences, folder, passwords, schedule)
    private val week = 7 * 86_400_000L

    @Test fun `it saves weekly, keeps four and deletes only its own files`() = runBlocking {
        backup.enable(tree, "contraseña")
        assertEquals("contraseña", secret)
        val content = BackupCrypto.decrypt(last, "contraseña".toCharArray()).decodeToString()
        assertTrue("\"version\"" in content && "Lupita" in content)
        var now = settings.value.lastAt
        backup.runIfDue(now + week - 1)
        assertEquals("Aún no toca", 1, written)
        repeat(5) { now += week; backup.runIfDue(now) }
        assertEquals((3..6).map { "content://copia/$it" }, settings.value.files)
        verify(exactly = 1) { folder.delete(Uri.parse("content://copia/1")) }
        verify(exactly = 1) { folder.delete(Uri.parse("content://copia/2")) }
        verify(exactly = 2) { folder.delete(any()) }
        assertEquals("Solance", AutoBackup.folderName(tree.toString()))
    }

    @Test fun `a folder that cannot be used is reported and nothing is deleted`() = runBlocking {
        broken = true
        assertTrue(runCatching { backup.enable(tree, "contraseña") }.isFailure)
        assertNull("No queda encendido a medias", settings.value.folder)
        assertNull(secret)

        broken = false
        backup.enable(tree, "contraseña")
        val first = settings.value.lastAt
        broken = true
        assertTrue(runCatching { backup.runIfDue(first + week) }.isFailure)
        assertTrue(settings.value.failed)
        broken = false
        backup.runIfDue(first + week + 1)
        assertEquals(false, settings.value.failed)
        verify(exactly = 0) { folder.delete(any()) }

        cards.value = emptyList()
        backup.runIfDue(first + 5 * week)
        assertEquals("Una app vacía no reemplaza copias con datos", 2, written)
        backup.disable()
        assertNull(settings.value.folder)
        assertNull(secret)
        verify(exactly = 0) { folder.delete(any()) }
    }

    @Test fun `a provider that reuses the address never loses the newest copy`() = runBlocking {
        sameAddress = true
        backup.enable(tree, "contraseña")
        var now = settings.value.lastAt
        repeat(6) { now += week; backup.runIfDue(now) }
        assertEquals(listOf("content://copia/unica"), settings.value.files)
        verify(exactly = 0) { folder.delete(any()) }
    }

    @Test fun `without permission nothing is encrypted and it recovers by itself`() = runBlocking {
        backup.enable(tree, "contraseña")
        verify(exactly = 1) { schedule.start() }
        val first = settings.value.lastAt
        reachable = false
        backup.runIfDue(first + week)
        backup.runIfDue(first + week + 1)
        assertTrue(settings.value.failed)
        coVerify(exactly = 1) { finance.createBackupSnapshot() }
        reachable = true
        backup.runIfDue(first + week + 2)
        assertEquals(false, settings.value.failed)
        assertEquals(2, written)
        backup.disable()
        verify(exactly = 1) { schedule.stop() }
    }
}
