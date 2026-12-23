package com.example.solanceapp.utils

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.util.Log
import com.example.solanceapp.service.BankNotificationListener
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Permiso de Android para leer avisos. Es aparte de la opción de Ajustes: el sistema puede retirarlo,
 * por ejemplo al instalar una versión nueva desde un archivo, sin decirle nada a la app.
 */
class NotificationAccess @Inject constructor(@ApplicationContext private val context: Context) {
    private val component = ComponentName(context, BankNotificationListener::class.java)

    fun granted(): Boolean = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        .split(":").any { ComponentName.unflattenFromString(it)?.packageName == context.packageName }

    /** Tras actualizar, algunos teléfonos conservan el permiso pero no vuelven a conectar el servicio. */
    fun reconnect() {
        try {
            NotificationListenerService.requestRebind(component)
        } catch (error: RuntimeException) {
            Log.e("NotificationAccess", "No se pudo reconectar", error)
        }
    }

    /** De la pantalla de Solance a la general: se abre la primera que exista. */
    fun settings(): Array<Intent> = listOfNotNull(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString()) else null,
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), Intent(Settings.ACTION_SETTINGS),
    ).toTypedArray()

    /** Donde Android 13 y posteriores dejan «Permitir ajustes restringidos». */
    fun appInfo(): Intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
}
