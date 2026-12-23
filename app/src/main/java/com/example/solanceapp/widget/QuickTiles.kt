package com.example.solanceapp.widget

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.solanceapp.R
import com.example.solanceapp.data.preferences.UserPreferencesRepository
import com.example.solanceapp.navigation.AppLink
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Acceso rápido para registrar una compra desde la barra de ajustes. */
class NewPurchaseTile : TileService() {
    override fun onStartListening() {
        qsTile?.apply { state = Tile.STATE_INACTIVE; updateTile() }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() = unlockAndRun {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(AppLink.pendingIntent(this, AppLink.NEW_PURCHASE))
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(AppLink.intent(this, AppLink.NEW_PURCHASE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

/** Oculta o muestra los importes de la app y del widget. */
@AndroidEntryPoint
class HideAmountsTile : TileService() {
    @Inject lateinit var preferences: UserPreferencesRepository
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watching: Job? = null

    override fun onStartListening() {
        watching?.cancel()
        watching = scope.launch { preferences.hideAmountsFlow.collect(::show) }
    }

    override fun onStopListening() { watching?.cancel() }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onClick() {
        scope.launch {
            val hidden = preferences.hideAmountsFlow.first()
            val toggle: () -> Unit = { scope.launch { preferences.setHideAmounts(!hidden) } }
            // Ocultar se puede siempre; mostrar pide desbloquear el teléfono.
            if (hidden && isLocked) unlockAndRun(toggle) else toggle()
        }
    }

    private fun show(hidden: Boolean) {
        qsTile?.apply {
            state = if (hidden) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            icon = Icon.createWithResource(this@HideAmountsTile, if (hidden) R.drawable.ic_eye_off else R.drawable.ic_eye)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) subtitle = if (hidden) "Ocultos" else "Visibles"
            updateTile()
        }
    }
}
