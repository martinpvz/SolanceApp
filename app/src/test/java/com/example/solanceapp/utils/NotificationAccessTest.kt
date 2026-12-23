package com.example.solanceapp.utils

import android.app.Application
import android.provider.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
class NotificationAccessTest {
    private val context = RuntimeEnvironment.getApplication()
    private val access = NotificationAccess(context)
    private fun allow(value: String?) = Settings.Secure.putString(context.contentResolver, "enabled_notification_listeners", value)

    @Test fun `only its own permission counts`() {
        allow(null); assertFalse(access.granted())
        allow("com.otra.app/com.otra.app.Servicio"); assertFalse(access.granted())
        allow("com.otra.app/com.otra.app.Servicio:${context.packageName}/com.example.solanceapp.service.BankNotificationListener")
        assertTrue(access.granted())
    }

    @Test fun `it opens its own page first and always has where to go`() {
        assertEquals(
            listOf(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS, Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, Settings.ACTION_SETTINGS),
            access.settings().map { it.action },
        )
        assertEquals("package:${context.packageName}", access.appInfo().dataString)
    }
}
