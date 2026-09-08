package com.example.solanceapp.data.dao

import androidx.room.*
import com.example.solanceapp.data.model.UserProfile
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    
    /**
     * Obtiene el perfil del usuario.
     * Como solo hay un usuario, siempre devuelve el perfil con id = 1.
     */
    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    fun getUserProfile(): Flow<UserProfile?>

    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    suspend fun getUserProfileOnce(): UserProfile?
    
    /**
     * Inserta o actualiza el perfil del usuario.
     */
    @Upsert
    suspend fun upsertUserProfile(profile: UserProfile)
    
    /**
     * Verifica si existe un perfil.
     */
    @Query("SELECT COUNT(*) FROM user_profile WHERE id = 1")
    suspend fun hasProfile(): Int

    @Query("DELETE FROM user_profile")
    suspend fun deleteAll()
}
