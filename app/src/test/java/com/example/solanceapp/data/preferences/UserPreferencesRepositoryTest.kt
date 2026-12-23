package com.example.solanceapp.data.preferences

import android.app.Application
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class UserPreferencesRepositoryTest {
    /** La pantalla puede cerrarse, o la app bloquearse, justo después de tocar un ajuste. */
    @Test fun `a setting is saved even if its screen goes away`() = runBlocking {
        val preferences = UserPreferencesRepository(RuntimeEnvironment.getApplication())
        listOf("CYAN", "AMBER", "VIOLET").forEach { color ->
            launch(start = CoroutineStart.UNDISPATCHED) { preferences.setAccentColor(color) }.cancelAndJoin()
            assertEquals(color, preferences.accentColorFlow.first())
        }
        launch(start = CoroutineStart.UNDISPATCHED) { preferences.setBankNotificationsEnabled(true) }.cancelAndJoin()
        assertTrue(preferences.bankNotificationsEnabled.first())
    }
}
