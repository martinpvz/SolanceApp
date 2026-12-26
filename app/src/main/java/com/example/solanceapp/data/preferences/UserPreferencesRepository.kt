package com.example.solanceapp.data.preferences

import android.content.Context
import android.util.Log
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.solanceapp.data.model.FrequentPeople
import java.io.IOException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.withContext

private val Context.dataStore by preferencesDataStore(
    "user_preferences",
    // Un archivo dañado no debe impedir abrir la app. El bloqueo se deja encendido por si lo estaba:
    // siempre se puede pasar con el PIN del teléfono.
    corruptionHandler = ReplaceFileCorruptionHandler {
        preferencesOf(booleanPreferencesKey("biometric_enabled") to true, booleanPreferencesKey("onboarding_seen") to true)
    },
)

enum class CardSortOption {
    ADDED,
    ALPHABETICAL,
    CUTOFF_DAY,
    PAYMENT_DAY;

    companion object {
        fun fromString(value: String?): CardSortOption =
            entries.firstOrNull { it.name == value } ?: ADDED
    }
}

enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM;

    companion object {
        fun fromString(value: String?): ThemeMode {
            return when (value) {
                "LIGHT" -> LIGHT
                "DARK" -> DARK
                "SYSTEM" -> SYSTEM
                else -> SYSTEM // Default
            }
        }
    }
}

/** Respaldo automático: apagado si no hay [folder]. [files] son las copias que ha creado la app ahí. */
data class AutoBackupSettings(val folder: String? = null, val files: List<String> = emptyList(), val lastAt: Long = 0, val failed: Boolean = false)

class UserPreferencesRepository(private val context: Context) {

    /** Un fallo al leer se reintenta; mientras no cede, valen los ajustes de fábrica en vez de cerrar la app. */
    private val preferences: Flow<Preferences> = context.dataStore.data
        .retryWhen { cause, attempt ->
            if (cause !is IOException) return@retryWhen false
            if (attempt == 3L) emit(preferencesOf(BIOMETRIC_ENABLED_KEY to true, ONBOARDING_SEEN_KEY to true))
            // Se sigue intentando: en cuanto se pueda leer, vuelven los ajustes de la persona.
            delay(if (attempt < 3) 150 else 5_000)
            true
        }

    /**
     * Si el teléfono no deja escribir (sin espacio, por ejemplo), el ajuste se queda como estaba.
     * No se cancela: salir de la pantalla, o que se bloquee la app, no debe dejar un ajuste a medias.
     */
    private suspend fun save(change: (MutablePreferences) -> Unit) {
        try {
            withContext(NonCancellable) { context.dataStore.edit { change(it) } }
        } catch (error: IOException) {
            Log.e("UserPreferences", "No se pudo guardar un ajuste", error)
        }
    }

    val cardSortOptionFlow: Flow<CardSortOption> = preferences.map { prefs ->
        val value = prefs[CARD_SORT_KEY]
        CardSortOption.fromString(value)
    }

    val themeModeFlow: Flow<ThemeMode> = preferences.map { prefs ->
        val value = prefs[THEME_MODE_KEY]
        ThemeMode.fromString(value)
    }

    val biometricEnabledFlow: Flow<Boolean> = preferences.map { prefs ->
        prefs[BIOMETRIC_ENABLED_KEY] ?: false
    }

    val bankNotificationsEnabled: Flow<Boolean> = preferences.map { prefs ->
        prefs[BANK_NOTIFICATIONS_KEY] ?: false
    }

    val onboardingSeenFlow: Flow<Boolean> = preferences.map { prefs ->
        prefs[ONBOARDING_SEEN_KEY] ?: false
    }

    /** Ya deslizó una compra alguna vez: deja de hacer falta explicarlo. */
    val swipeLearnedFlow: Flow<Boolean> = preferences.map { prefs -> prefs[SWIPE_LEARNED_KEY] ?: false }

    suspend fun setSwipeLearned() {
        save { prefs -> prefs[SWIPE_LEARNED_KEY] = true }
    }

    val accentColorFlow: Flow<String> = preferences.map { prefs ->
        prefs[ACCENT_COLOR_KEY] ?: "LIME"
    }

    /** Oculta los importes del inicio, útil al abrir la app en público. */
    val hideAmountsFlow: Flow<Boolean> = preferences.map { prefs ->
        prefs[HIDE_AMOUNTS_KEY] ?: false
    }

    /** Con los montos ocultos o el bloqueo encendido, un aviso solo dice el monto de la compra que pide confirmar. */
    suspend fun hidesAmounts(): Boolean = hideAmountsFlow.first() || biometricEnabledFlow.first()

    suspend fun setHideAmounts(hidden: Boolean) {
        save { prefs -> prefs[HIDE_AMOUNTS_KEY] = hidden }
    }

    suspend fun setAccentColor(name: String) {
        save { prefs -> prefs[ACCENT_COLOR_KEY] = name }
    }

    suspend fun setOnboardingSeen(seen: Boolean) {
        save { prefs ->
            prefs[ONBOARDING_SEEN_KEY] = seen
        }
    }

    suspend fun setCardSortOption(option: CardSortOption) {
        save { prefs ->
            prefs[CARD_SORT_KEY] = option.name
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        save { prefs ->
            prefs[THEME_MODE_KEY] = mode.name
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        save { prefs ->
            prefs[BIOMETRIC_ENABLED_KEY] = enabled
        }
    }

    suspend fun setBankNotificationsEnabled(enabled: Boolean) {
        save { prefs ->
            prefs[BANK_NOTIFICATIONS_KEY] = enabled
        }
    }

    /** Gastos mensuales sugeridos que se descartaron, para no volver a proponerlos. */
    val dismissedSuggestionsFlow: Flow<Set<String>> = preferences.map { prefs ->
        prefs[DISMISSED_SUGGESTIONS_KEY].orEmpty()
    }

    suspend fun dismissSuggestion(key: String) {
        save { prefs ->
            prefs[DISMISSED_SUGGESTIONS_KEY] = prefs[DISMISSED_SUGGESTIONS_KEY].orEmpty() + key
        }
    }

    val frequentPeopleFlow: Flow<FrequentPeople> = preferences.map(::people)

    suspend fun updateFrequentPeople(edit: (FrequentPeople) -> FrequentPeople) {
        save { prefs ->
            val people = edit(people(prefs))
            prefs[PEOPLE_KEY] = people.saved.joinToString("\n")
            prefs[HIDDEN_PEOPLE_KEY] = people.hidden
        }
    }

    private fun people(prefs: Preferences) = FrequentPeople(prefs[PEOPLE_KEY].orEmpty().lines().filter { it.isNotEmpty() }, prefs[HIDDEN_PEOPLE_KEY].orEmpty())

    /** Avisos del inicio que ya se atendieron o se descartaron. */
    val dismissedAlertsFlow: Flow<Set<String>> = preferences.map { prefs -> prefs[DISMISSED_ALERTS_KEY].orEmpty() }

    suspend fun dismissAlert(key: String) {
        save { prefs -> prefs[DISMISSED_ALERTS_KEY] = prefs[DISMISSED_ALERTS_KEY].orEmpty() + key }
    }

    /** Último respaldo que terminó bien, a mano o automático. Cero si nunca se ha hecho. */
    val lastBackupFlow: Flow<Long> = preferences.map { prefs -> prefs[LAST_BACKUP_KEY] ?: 0L }

    suspend fun setLastBackup(at: Long) {
        save { prefs -> prefs[LAST_BACKUP_KEY] = at }
    }

    /** Avisos que ya se mandaron como notificación: cada uno llega una sola vez. */
    val notifiedAlertsFlow: Flow<Set<String>> = preferences.map { prefs -> prefs[NOTIFIED_ALERTS_KEY].orEmpty() }

    suspend fun markNotified(key: String) {
        save { prefs -> prefs[NOTIFIED_ALERTS_KEY] = prefs[NOTIFIED_ALERTS_KEY].orEmpty() + key }
    }

    val autoBackupFlow: Flow<AutoBackupSettings> = preferences.map { prefs ->
        AutoBackupSettings(prefs[AUTO_BACKUP_FOLDER_KEY], prefs[AUTO_BACKUP_FILES_KEY].orEmpty().lines().filter { it.isNotEmpty() },
            prefs[AUTO_BACKUP_LAST_KEY] ?: 0L, prefs[AUTO_BACKUP_FAILED_KEY] ?: false)
    }

    suspend fun setAutoBackup(settings: AutoBackupSettings) {
        save { prefs ->
            if (settings.folder == null) prefs.remove(AUTO_BACKUP_FOLDER_KEY) else prefs[AUTO_BACKUP_FOLDER_KEY] = settings.folder
            prefs[AUTO_BACKUP_FILES_KEY] = settings.files.joinToString("\n")
            prefs[AUTO_BACKUP_LAST_KEY] = settings.lastAt
            prefs[AUTO_BACKUP_FAILED_KEY] = settings.failed
        }
    }

    companion object {
        private val NOTIFIED_ALERTS_KEY = androidx.datastore.preferences.core.stringSetPreferencesKey("notified_alerts")
        private val AUTO_BACKUP_FOLDER_KEY = stringPreferencesKey("auto_backup_folder")
        private val AUTO_BACKUP_FILES_KEY = stringPreferencesKey("auto_backup_files")
        private val AUTO_BACKUP_LAST_KEY = androidx.datastore.preferences.core.longPreferencesKey("auto_backup_last")
        private val AUTO_BACKUP_FAILED_KEY = booleanPreferencesKey("auto_backup_failed")
        private val PEOPLE_KEY = stringPreferencesKey("frequent_people")
        private val HIDDEN_PEOPLE_KEY = androidx.datastore.preferences.core.stringSetPreferencesKey("hidden_people")
        private val DISMISSED_ALERTS_KEY = androidx.datastore.preferences.core.stringSetPreferencesKey("dismissed_alerts")
        private val LAST_BACKUP_KEY = androidx.datastore.preferences.core.longPreferencesKey("last_backup")
        private val DISMISSED_SUGGESTIONS_KEY = androidx.datastore.preferences.core.stringSetPreferencesKey("dismissed_suggestions")
        private val HIDE_AMOUNTS_KEY: Preferences.Key<Boolean> = booleanPreferencesKey("hide_amounts")
        private val CARD_SORT_KEY: Preferences.Key<String> = stringPreferencesKey("card_sort_option")
        private val THEME_MODE_KEY: Preferences.Key<String> = stringPreferencesKey("theme_mode")
        private val BIOMETRIC_ENABLED_KEY: Preferences.Key<Boolean> = booleanPreferencesKey("biometric_enabled")
        private val BANK_NOTIFICATIONS_KEY: Preferences.Key<Boolean> = booleanPreferencesKey("bank_notifications_enabled")
        private val ONBOARDING_SEEN_KEY: Preferences.Key<Boolean> = booleanPreferencesKey("onboarding_seen")
        private val SWIPE_LEARNED_KEY: Preferences.Key<Boolean> = booleanPreferencesKey("swipe_learned")
        private val ACCENT_COLOR_KEY: Preferences.Key<String> = stringPreferencesKey("accent_color")
    }
}
