package com.example.solanceapp.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("user_preferences")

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

class UserPreferencesRepository(private val context: Context) {

    val cardSortOptionFlow: Flow<CardSortOption> = context.dataStore.data.map { prefs ->
        val value = prefs[CARD_SORT_KEY]
        CardSortOption.fromString(value)
    }

    val themeModeFlow: Flow<ThemeMode> = context.dataStore.data.map { prefs ->
        val value = prefs[THEME_MODE_KEY]
        ThemeMode.fromString(value)
    }

    val biometricEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[BIOMETRIC_ENABLED_KEY] ?: false
    }

    val bankNotificationsEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[BANK_NOTIFICATIONS_KEY] ?: false
    }

    val onboardingSeenFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[ONBOARDING_SEEN_KEY] ?: false
    }

    val accentColorFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[ACCENT_COLOR_KEY] ?: "LIME"
    }

    /** Oculta los importes del inicio, útil al abrir la app en público. */
    val hideAmountsFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[HIDE_AMOUNTS_KEY] ?: false
    }

    suspend fun setHideAmounts(hidden: Boolean) {
        context.dataStore.edit { prefs -> prefs[HIDE_AMOUNTS_KEY] = hidden }
    }

    suspend fun setAccentColor(name: String) {
        context.dataStore.edit { prefs -> prefs[ACCENT_COLOR_KEY] = name }
    }

    suspend fun setOnboardingSeen(seen: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[ONBOARDING_SEEN_KEY] = seen
        }
    }

    suspend fun setCardSortOption(option: CardSortOption) {
        context.dataStore.edit { prefs ->
            prefs[CARD_SORT_KEY] = option.name
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[THEME_MODE_KEY] = mode.name
        }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[BIOMETRIC_ENABLED_KEY] = enabled
        }
    }

    suspend fun setBankNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[BANK_NOTIFICATIONS_KEY] = enabled
        }
    }

    /** Gastos mensuales sugeridos que se descartaron, para no volver a proponerlos. */
    val dismissedSuggestionsFlow: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[DISMISSED_SUGGESTIONS_KEY].orEmpty()
    }

    suspend fun dismissSuggestion(key: String) {
        context.dataStore.edit { prefs ->
            prefs[DISMISSED_SUGGESTIONS_KEY] = prefs[DISMISSED_SUGGESTIONS_KEY].orEmpty() + key
        }
    }

    companion object {
        private val DISMISSED_SUGGESTIONS_KEY = androidx.datastore.preferences.core.stringSetPreferencesKey("dismissed_suggestions")
        private val HIDE_AMOUNTS_KEY: Preferences.Key<Boolean> = booleanPreferencesKey("hide_amounts")
        private val CARD_SORT_KEY: Preferences.Key<String> = stringPreferencesKey("card_sort_option")
        private val THEME_MODE_KEY: Preferences.Key<String> = stringPreferencesKey("theme_mode")
        private val BIOMETRIC_ENABLED_KEY: Preferences.Key<Boolean> = booleanPreferencesKey("biometric_enabled")
        private val BANK_NOTIFICATIONS_KEY: Preferences.Key<Boolean> = booleanPreferencesKey("bank_notifications_enabled")
        private val ONBOARDING_SEEN_KEY: Preferences.Key<Boolean> = booleanPreferencesKey("onboarding_seen")
        private val ACCENT_COLOR_KEY: Preferences.Key<String> = stringPreferencesKey("accent_color")
    }
}
