package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.cadenceDataStore: DataStore<Preferences> by preferencesDataStore(name = "cadence_prefs")

data class UserPreferences(
    val dailyGoalMinutes: Int = 120,
    val nudgesEnabled: Boolean = true,
    val nudgeHour: Int = 19,
    val nudgeMinute: Int = 0,
    val focusPriorityArea: String = "Deep Work & Skill Building",
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val NUDGES_ENABLED = booleanPreferencesKey("nudges_enabled")
        val NUDGE_HOUR = intPreferencesKey("nudge_hour")
        val NUDGE_MINUTE = intPreferencesKey("nudge_minute")
        val FOCUS_PRIORITY = stringPreferencesKey("focus_priority")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val preferencesFlow: Flow<UserPreferences> = context.cadenceDataStore.data.map { prefs ->
        val rawTheme = prefs[Keys.THEME_MODE]
        val parsedTheme = rawTheme?.let { name ->
            runCatching { AppThemeMode.valueOf(name) }.getOrNull()
        } ?: AppThemeMode.SYSTEM

        UserPreferences(
            dailyGoalMinutes = prefs[Keys.DAILY_GOAL_MINUTES] ?: 120,
            nudgesEnabled = prefs[Keys.NUDGES_ENABLED] ?: true,
            nudgeHour = prefs[Keys.NUDGE_HOUR] ?: 19,
            nudgeMinute = prefs[Keys.NUDGE_MINUTE] ?: 0,
            focusPriorityArea = prefs[Keys.FOCUS_PRIORITY] ?: "Deep Work & Skill Building",
            themeMode = parsedTheme,
        )
    }

    suspend fun getPreferencesOnce(): UserPreferences = preferencesFlow.first()

    suspend fun updateDailyGoal(minutes: Int) {
        val clamped = minutes.coerceIn(15, 600)
        context.cadenceDataStore.edit { it[Keys.DAILY_GOAL_MINUTES] = clamped }
    }

    suspend fun updateNudgeSettings(enabled: Boolean, hour: Int, minute: Int) {
        context.cadenceDataStore.edit {
            it[Keys.NUDGES_ENABLED] = enabled
            it[Keys.NUDGE_HOUR] = hour.coerceIn(0, 23)
            it[Keys.NUDGE_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun updateFocusPriority(priority: String) {
        context.cadenceDataStore.edit {
            it[Keys.FOCUS_PRIORITY] = priority.ifBlank { "Deep Work & Skill Building" }
        }
    }

    suspend fun updateThemeMode(mode: AppThemeMode) {
        context.cadenceDataStore.edit {
            it[Keys.THEME_MODE] = mode.name
        }
    }
}
