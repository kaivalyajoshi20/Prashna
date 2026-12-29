package com.prashna.app.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.prashnaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "prashna_user_preferences",
)

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Singleton
class AppPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val NOTIFICATIONS_OPT_IN = booleanPreferencesKey("notifications_opt_in")
        val SECURITY_ALERTS_OPT_IN = booleanPreferencesKey("security_alerts_opt_in")
    }

    val themeMode: Flow<ThemeMode> = context.prashnaDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    val onboardingCompleted: Flow<Boolean> = context.prashnaDataStore.data.map { prefs ->
        prefs[Keys.ONBOARDING_COMPLETED] ?: false
    }

    val notificationsOptIn: Flow<Boolean> = context.prashnaDataStore.data.map { prefs ->
        prefs[Keys.NOTIFICATIONS_OPT_IN] ?: true
    }

    val securityAlertsOptIn: Flow<Boolean> = context.prashnaDataStore.data.map { prefs ->
        prefs[Keys.SECURITY_ALERTS_OPT_IN] ?: true
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.prashnaDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.prashnaDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setNotificationsOptIn(enabled: Boolean) {
        context.prashnaDataStore.edit { it[Keys.NOTIFICATIONS_OPT_IN] = enabled }
    }

    suspend fun setSecurityAlertsOptIn(enabled: Boolean) {
        context.prashnaDataStore.edit { it[Keys.SECURITY_ALERTS_OPT_IN] = enabled }
    }

    suspend fun clearSessionScopedPreferences() {
        context.prashnaDataStore.edit { prefs ->
            prefs.remove(Keys.NOTIFICATIONS_OPT_IN)
        }
    }
}
