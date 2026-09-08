package com.example.solanceapp.utils

import android.content.ComponentName
import android.content.Context
import android.provider.Settings

object NotificationListenerChecker {
    /**
     * Verifica si el servicio de notificaciones está habilitado
     */
    fun isNotificationServiceEnabled(context: Context): Boolean {
        val packageName = context.packageName
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        )
        
        if (flat.isNullOrEmpty()) {
            return false
        }
        
        val names = flat.split(":")
        for (name in names) {
            val componentName = ComponentName.unflattenFromString(name)
            if (componentName != null) {
                if (componentName.packageName == packageName) {
                    return true
                }
            }
        }
        
        return false
    }
}
