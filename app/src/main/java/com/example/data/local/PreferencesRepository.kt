package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.cadenceDataStore: DataStore<Preferences> by preferencesDataStore(name = "cadence_prefs")

enum class TimerStatus {
    IDLE,
    RUNNING,
    PAUSED,
}

data class ActivePomodoroState(
    val sessionId: String? = null,
    val status: TimerStatus = TimerStatus.IDLE,
    val plannedSeconds: Int = 25 * 60,
    val accumulatedFocusedSeconds: Int = 0,
    val segmentStartElapsedRealtimeMs: Long = 0L,
    val segmentStartWallMs: Long = 0L,
    val sessionStartWallMs: Long = 0L,
    val taskName: String = "",
    val category: String = "Deep Work",
    val description: String = "",
    val source: String = FocusSessionSource.POMODORO,
)

data class UserPreferences(
    val dailyGoalMinutes: Int = 120,
    val nudgesEnabled: Boolean = true,
    val nudgeHour: Int = 19,
    val nudgeMinute: Int = 0,
    val focusPriorityArea: String = "Deep Work & Skill Building",
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val defaultWidgetFocusMinutes: Int = 25,
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val NUDGES_ENABLED = booleanPreferencesKey("nudges_enabled")
        val NUDGE_HOUR = intPreferencesKey("nudge_hour")
        val NUDGE_MINUTE = intPreferencesKey("nudge_minute")
        val FOCUS_PRIORITY = stringPreferencesKey("focus_priority")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_WIDGET_FOCUS_MINUTES = intPreferencesKey("default_widget_focus_minutes")

        val POMODORO_SESSION_ID = stringPreferencesKey("pomodoro_session_id")
        val POMODORO_STATUS = stringPreferencesKey("pomodoro_status")
        val POMODORO_PLANNED_SECONDS = intPreferencesKey("pomodoro_planned_seconds")
        val POMODORO_ACCUMULATED_SECONDS = intPreferencesKey("pomodoro_accumulated_seconds")
        val POMODORO_SEGMENT_ELAPSED_MS = longPreferencesKey("pomodoro_segment_elapsed_ms")
        val POMODORO_SEGMENT_WALL_MS = longPreferencesKey("pomodoro_segment_wall_ms")
        val POMODORO_SESSION_START_WALL_MS = longPreferencesKey("pomodoro_session_start_wall_ms")
        val POMODORO_TASK_NAME = stringPreferencesKey("pomodoro_task_name")
        val POMODORO_CATEGORY = stringPreferencesKey("pomodoro_category")
        val POMODORO_DESCRIPTION = stringPreferencesKey("pomodoro_description")
        val POMODORO_SOURCE = stringPreferencesKey("pomodoro_source")
    }

    val preferencesFlow: Flow<UserPreferences> = context.cadenceDataStore.data.map { prefs ->
        parseUserPreferences(prefs)
    }

    val activePomodoroFlow: Flow<ActivePomodoroState> = context.cadenceDataStore.data.map { prefs ->
        parseActivePomodoro(prefs)
    }

    suspend fun getPreferencesOnce(): UserPreferences = preferencesFlow.first()

    suspend fun getActivePomodoroOnce(): ActivePomodoroState = activePomodoroFlow.first()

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

    suspend fun updateDefaultWidgetFocusMinutes(minutes: Int) {
        context.cadenceDataStore.edit {
            it[Keys.DEFAULT_WIDGET_FOCUS_MINUTES] = minutes.coerceIn(5, 180)
        }
    }

    suspend fun saveActivePomodoro(state: ActivePomodoroState) {
        context.cadenceDataStore.edit {
            if (state.sessionId == null) {
                it.remove(Keys.POMODORO_SESSION_ID)
            } else {
                it[Keys.POMODORO_SESSION_ID] = state.sessionId
            }
            it[Keys.POMODORO_STATUS] = state.status.name
            it[Keys.POMODORO_PLANNED_SECONDS] = state.plannedSeconds
            it[Keys.POMODORO_ACCUMULATED_SECONDS] = state.accumulatedFocusedSeconds
            it[Keys.POMODORO_SEGMENT_ELAPSED_MS] = state.segmentStartElapsedRealtimeMs
            it[Keys.POMODORO_SEGMENT_WALL_MS] = state.segmentStartWallMs
            it[Keys.POMODORO_SESSION_START_WALL_MS] = state.sessionStartWallMs
            it[Keys.POMODORO_TASK_NAME] = state.taskName
            it[Keys.POMODORO_CATEGORY] = state.category
            it[Keys.POMODORO_DESCRIPTION] = state.description
            it[Keys.POMODORO_SOURCE] = state.source
        }
    }

    suspend fun clearActivePomodoro() {
        saveActivePomodoro(ActivePomodoroState())
    }

    suspend fun setConsistencyWidgetRangeDays(appWidgetId: Int, days: Int) {
        val valid = if (days == 30) 30 else 14
        context.cadenceDataStore.edit {
            it[intPreferencesKey("widget_consistency_days_$appWidgetId")] = valid
        }
    }

    suspend fun getConsistencyWidgetRangeDays(appWidgetId: Int): Int {
        val prefs = context.cadenceDataStore.data.first()
        val stored = prefs[intPreferencesKey("widget_consistency_days_$appWidgetId")] ?: 14
        return if (stored == 30) 30 else 14
    }

    suspend fun setFocusWidgetDurationMinutes(appWidgetId: Int, minutes: Int) {
        val valid = minutes.coerceIn(5, 180)
        context.cadenceDataStore.edit {
            it[intPreferencesKey("widget_focus_mins_$appWidgetId")] = valid
            it[Keys.DEFAULT_WIDGET_FOCUS_MINUTES] = valid
        }
    }

    suspend fun getFocusWidgetDurationMinutes(appWidgetId: Int): Int {
        val prefs = context.cadenceDataStore.data.first()
        return prefs[intPreferencesKey("widget_focus_mins_$appWidgetId")]
            ?: prefs[Keys.DEFAULT_WIDGET_FOCUS_MINUTES]
            ?: 25
    }

    suspend fun removeWidgetConfigs(appWidgetIds: IntArray) {
        context.cadenceDataStore.edit { prefs ->
            appWidgetIds.forEach { id ->
                prefs.remove(intPreferencesKey("widget_consistency_days_$id"))
                prefs.remove(intPreferencesKey("widget_focus_mins_$id"))
            }
        }
    }

    private fun parseUserPreferences(prefs: Preferences): UserPreferences {
        val rawTheme = prefs[Keys.THEME_MODE]
        val parsedTheme = rawTheme?.let { name ->
            runCatching { AppThemeMode.valueOf(name) }.getOrNull()
        } ?: AppThemeMode.SYSTEM

        return UserPreferences(
            dailyGoalMinutes = prefs[Keys.DAILY_GOAL_MINUTES] ?: 120,
            nudgesEnabled = prefs[Keys.NUDGES_ENABLED] ?: true,
            nudgeHour = prefs[Keys.NUDGE_HOUR] ?: 19,
            nudgeMinute = prefs[Keys.NUDGE_MINUTE] ?: 0,
            focusPriorityArea = prefs[Keys.FOCUS_PRIORITY] ?: "Deep Work & Skill Building",
            themeMode = parsedTheme,
            defaultWidgetFocusMinutes = prefs[Keys.DEFAULT_WIDGET_FOCUS_MINUTES] ?: 25,
        )
    }

    private fun parseActivePomodoro(prefs: Preferences): ActivePomodoroState {
        val status = prefs[Keys.POMODORO_STATUS]?.let {
            runCatching { TimerStatus.valueOf(it) }.getOrNull()
        } ?: TimerStatus.IDLE
        return ActivePomodoroState(
            sessionId = prefs[Keys.POMODORO_SESSION_ID],
            status = status,
            plannedSeconds = prefs[Keys.POMODORO_PLANNED_SECONDS] ?: (25 * 60),
            accumulatedFocusedSeconds = prefs[Keys.POMODORO_ACCUMULATED_SECONDS] ?: 0,
            segmentStartElapsedRealtimeMs = prefs[Keys.POMODORO_SEGMENT_ELAPSED_MS] ?: 0L,
            segmentStartWallMs = prefs[Keys.POMODORO_SEGMENT_WALL_MS] ?: 0L,
            sessionStartWallMs = prefs[Keys.POMODORO_SESSION_START_WALL_MS] ?: 0L,
            taskName = prefs[Keys.POMODORO_TASK_NAME] ?: "",
            category = prefs[Keys.POMODORO_CATEGORY] ?: "Deep Work",
            description = prefs[Keys.POMODORO_DESCRIPTION] ?: "",
            source = prefs[Keys.POMODORO_SOURCE] ?: FocusSessionSource.POMODORO,
        )
    }
}
