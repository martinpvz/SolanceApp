package com.example.solanceapp.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent

/** Las apps del teléfono con las que se puede mandar [text]. */
fun shareText(text: String): Intent = Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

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
