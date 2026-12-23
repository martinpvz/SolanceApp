package com.example.solanceapp.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent

/** Abre la primera pantalla que exista en este teléfono; hay marcas que quitan algunas. Falso si no hay ninguna. */
fun Context.tryStart(vararg options: Intent): Boolean = options.any { intent ->
    try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
