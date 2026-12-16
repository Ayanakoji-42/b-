package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.CadenceApplication
import com.example.data.assistant.AssistantBrief
import com.example.data.assistant.AssistantBriefRepository
import com.example.data.local.DailyCheckInEntity
import com.example.data.local.UserPreferences
import com.example.data.repository.ConsistencyMetrics
import com.example.data.repository.ConsistencyRepository
import com.example.data.repository.DateKeyHelper
import com.example.data.usage.AppUsageItem
import com.example.data.usage.PhoneUsageSummary
import com.example.data.usage.PhoneUsageTracker
import com.example.data.usage.UsageBucket
import com.example.nudge.NudgeScheduler
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CadenceUiState(
    val metrics: ConsistencyMetrics = ConsistencyMetrics(
        todayKey = DateKeyHelper.todayKey(),
        todayMinutes = 0,
        todayNote = "",
        todayEnergy = "Steady",
        dailyGoalMinutes = 120,
        currentStreakDays = 0,
        consistentDaysLast14 = 0,
        consistencyPercent14 = 0,
        isCheckedInToday = false,
        missedYesterday = false,
        recent28Days = emptyList(),
    ),
    val preferences: UserPreferences = UserPreferences(),
    val usageSummary: PhoneUsageSummary = PhoneUsageSummary(),
    val assistantBrief: AssistantBrief? = null,
    val recentHistory: List<DailyCheckInEntity> = emptyList(),
    val isRefreshingUsage: Boolean = false,
    val snackbarMessage: String? = null,
)

class CadenceViewModel(
    application: Application,
    private val repository: ConsistencyRepository,
    private val usageTracker: PhoneUsageTracker,
    private val assistantRepository: AssistantBriefRepository,
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(CadenceUiState())
    val uiState: StateFlow<CadenceUiState> = _uiState.asStateFlow()

    init {
        observeCoreState()
        refreshPhoneUsage()
    }

    private fun observeCoreState() {
        viewModelScope.launch {
            combine(
                repository.allCheckInsFlow,
                repository.preferencesFlow,
                repository.appRulesFlow,
            ) { checkIns, prefs, rules ->
                Triple(checkIns, prefs, rules)
            }.collect { (checkIns, prefs, _) ->
                val metrics = repository.computeMetrics(checkIns, prefs.dailyGoalMinutes)
                val currentUsage = _uiState.value.usageSummary
                val brief = assistantRepository.buildDailyBrief(
                    metrics = metrics,
                    usage = currentUsage,
                    focusPriority = prefs.focusPriorityArea,
                )
                _uiState.update { state ->
                    state.copy(
                        metrics = metrics,
                        preferences = prefs,
                        assistantBrief = brief,
                        recentHistory = checkIns.take(7),
                    )
                }
            }
        }
    }

    fun refreshPhoneUsage() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingUsage = true) }
            val rules = repository.appRulesFlow.first()
            val usage = usageTracker.queryTodayUsage(rules)
            val currentState = _uiState.value
            val brief = assistantRepository.buildDailyBrief(
                metrics = currentState.metrics,
                usage = usage,
                focusPriority = currentState.preferences.focusPriorityArea,
            )
            _uiState.update {
                it.copy(
                    usageSummary = usage,
                    assistantBrief = brief,
                    isRefreshingUsage = false,
                )
            }
        }
    }

    fun openUsageAccessSettings() {
        usageTracker.openUsageAccessSettings()
    }

    fun addQuickMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.logProductiveMinutes(minutesToAdd = minutes)
            _uiState.update { it.copy(snackbarMessage = "Added +${minutes}m to today's check-in") }
        }
    }

    fun saveTodayCheckIn(minutes: Int, note: String, energyTag: String) {
        viewModelScope.launch {
            repository.saveTodayCheckIn(
                totalMinutes = minutes,
                note = note,
                energyTag = energyTag,
            )
            _uiState.update { it.copy(snackbarMessage = "Today's consistency check-in saved") }
        }
    }

    fun cycleAppBucket(item: AppUsageItem) {
        viewModelScope.launch {
            val nextBucket = when (item.bucket) {
                UsageBucket.PRODUCTIVE -> UsageBucket.NEUTRAL
                UsageBucket.NEUTRAL -> UsageBucket.DISTRACTION
                UsageBucket.DISTRACTION -> UsageBucket.PRODUCTIVE
            }
            repository.setAppBucket(item.packageName, item.appName, nextBucket)
            refreshPhoneUsage()
            _uiState.update {
                it.copy(snackbarMessage = "${item.appName} marked as ${nextBucket.label}")
            }
        }
    }

    fun updateGoalMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.updateDailyGoal(minutes)
        }
    }

    fun updateFocusPriority(priority: String) {
        viewModelScope.launch {
            repository.updateFocusPriority(priority)
        }
    }

    fun updateThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            repository.updateThemeMode(mode)
        }
    }

    fun updateNudgeSettings(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            repository.updateNudgeSettings(enabled, hour, minute)
            val app = getApplication<Application>()
            if (enabled) {
                NudgeScheduler.scheduleDailyNudge(app, hour, minute)
            } else {
                NudgeScheduler.cancelDailyNudge(app)
            }
        }
    }

    fun sendTestNudge() {
        val app = getApplication<Application>()
        val metrics = _uiState.value.metrics
        val priority = _uiState.value.preferences.focusPriorityArea
        val posted = NudgeScheduler.postNudgeNotification(
            context = app,
            title = "b² Nudge",
            message = if (metrics.todayMinutes < metrics.dailyGoalMinutes) {
                "You've logged ${metrics.todayMinutes}m of ${metrics.dailyGoalMinutes}m today. A quick 15m block on $priority keeps your rhythm strong."
            } else {
                "Nice work — you hit ${metrics.todayMinutes}m today! Keep your ${metrics.currentStreakDays}-day streak effortless tomorrow."
            },
        )
        _uiState.update {
            it.copy(
                snackbarMessage = if (posted) {
                    "Test nudge sent to your notifications"
                } else {
                    "Enable notification permission to receive nudges"
                },
            )
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    companion object {
        fun factory(app: CadenceApplication): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CadenceViewModel(
                        application = app,
                        repository = app.consistencyRepository,
                        usageTracker = app.phoneUsageTracker,
                        assistantRepository = app.assistantBriefRepository,
                    ) as T
                }
            }
    }
}
