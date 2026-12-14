package com.fairly.app.data.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode(val label: String) { System("Match system"), Light("Light"), Dark("Dark") }

data class AppSettings(
    val onboardingDone: Boolean = false,
    val appLockEnabled: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.System,
    val currency: String = "EUR",
    val remindersEnabled: Boolean = true,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val onboarding = booleanPreferencesKey("onboarding_done")
        val appLock = booleanPreferencesKey("app_lock")
        val theme = stringPreferencesKey("theme")
        val currency = stringPreferencesKey("currency")
        val reminders = booleanPreferencesKey("reminders")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p: Preferences ->
        AppSettings(
            onboardingDone = p[Keys.onboarding] ?: false,
            appLockEnabled = p[Keys.appLock] ?: false,
            themeMode = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.System,
            currency = p[Keys.currency] ?: "EUR",
            remindersEnabled = p[Keys.reminders] ?: true,
        )
    }

    suspend fun setOnboardingDone() = context.dataStore.edit { it[Keys.onboarding] = true }
    suspend fun setAppLock(enabled: Boolean) = context.dataStore.edit { it[Keys.appLock] = enabled }
    suspend fun setTheme(mode: ThemeMode) = context.dataStore.edit { it[Keys.theme] = mode.name }
    suspend fun setCurrency(code: String) = context.dataStore.edit { it[Keys.currency] = code }
    suspend fun setReminders(enabled: Boolean) = context.dataStore.edit { it[Keys.reminders] = enabled }
}
