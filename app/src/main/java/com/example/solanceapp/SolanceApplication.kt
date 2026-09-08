package com.example.solanceapp

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Clase Application personalizada para Hilt.
 * 
 * Esta clase es el punto de entrada para Hilt, que gestiona
 * automáticamente la inyección de dependencias en toda la aplicación.
 */
@HiltAndroidApp
class SolanceApplication : Application()
