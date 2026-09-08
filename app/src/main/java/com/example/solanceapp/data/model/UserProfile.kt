package com.example.solanceapp.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Perfil de usuario de la aplicación.
 * Solo existe un perfil (id = 1) por app.
 */
@Entity(tableName = "user_profile")
data class UserProfile(
    @PrimaryKey
    val id: Long = 1L, // Siempre 1, solo un usuario por app
    
    // Información personal
    val nombre: String = "",
    val apellidos: String = "",
    val email: String = "",
    val telefono: String = "",
    val fechaNacimiento: Long? = null,
    
    // Configuraciones
    val monedaPreferida: String = "MXN",
    val formatoFecha: String = "dd/MM/yyyy",
    val notificacionesHabilitadas: Boolean = true,
    
    // Metadata
    val fechaRegistro: Long = System.currentTimeMillis(),
    val ultimaActualizacion: Long = System.currentTimeMillis()
)
