package com.example.solanceapp

import android.app.Application
import android.util.Log
import com.example.solanceapp.data.database.AppDatabase
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Clase Application personalizada para Hilt.
 * 
 * Esta clase es el punto de entrada para Hilt, que gestiona
 * automáticamente la inyección de dependencias en toda la aplicación.
 */
@HiltAndroidApp
class SolanceApplication : Application() {

    @Inject lateinit var database: Lazy<AppDatabase>

    override fun onCreate() {
        super.onCreate()
        // Abrir SQLCipher y el almacén de claves tarda; se adelanta fuera del hilo principal
        // para que la primera pantalla no espere. Si falla, quien use la base verá el error.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { database.get() }
                .onFailure { Log.e("SolanceApplication", "No fue posible preparar la base de datos", it) }
        }
    }
}
