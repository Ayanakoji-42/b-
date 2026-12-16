package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.CadenceApplication
import com.example.data.assistant.DailyProductivityReport
import com.example.data.assistant.InsightsEngine
import com.example.data.assistant.SmartRecommendation
import com.example.data.local.FocusSessionEntity
import com.example.data.local.FocusSessionSource
import com.example.data.local.FocusSessionStatus
import com.example.data.local.TimerStatus
import com.example.data.local.UserPreferences
import com.example.data.repository.AnalyticsPeriod
import com.example.data.repository.ConsistencyAnalyticsCalculator
import com.example.data.repository.ConsistencyAnalyticsSnapshot
import com.example.data.repository.ConsistencyMetrics
import com.example.data.repository.ConsistencyRepository
import com.example.data.repository.DateKeyHelper
import com.example.data.usage.AppUsageItem
import com.example.data.usage.PhoneUsageSummary
import com.example.data.usage.PhoneUsageTracker
import com.example.data.usage.UsageBucket
import com.example.nudge.NudgeScheduler
import com.example.pomodoro.PomodoroManager
import com.example.pomodoro.PomodoroTickSnapshot
import com.example.time.TimeLeftCalculator
import com.example.time.TimeLeftSnapshot
import com.example.ui.theme.AppThemeMode
import com.example.widget.WidgetUpdateDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class CadenceUiState(
    val metrics: ConsistencyMetrics = ConsistencyMetrics(
        todayKey = DateKeyHelper.todayKey(),
        todaySeconds = 0,
        todayMinutes = 0,
        todayCompletedSessions = 0,
        todayTotalSessions = 0,
        dailyGoalMinutes = 120,
        currentStreakDays = 0,
        longestStreakDays = 0,
        consistentDaysLast14 = 0,
        consistencyPercent14 = 0,
        isCheckedInToday = false,
        missedYesterday = false,
        recent14Days = emptyList(),
        recent30Days = emptyList(),
    ),
    val preferences: UserPreferences = UserPreferences(),
    val usageSummary: PhoneUsageSummary = PhoneUsageSummary(),
    val dailyReport: DailyProductivityReport? = null,
    val analytics: ConsistencyAnalyticsSnapshot? = null,
    val selectedPeriod: AnalyticsPeriod = AnalyticsPeriod.DAYS_14,
    val periodOffset: Int = 0,
    val smartRecommendations: List<SmartRecommendation> = emptyList(),
    val allSessions: List<FocusSessionEntity> = emptyList(),
    val selectedHistoryDateKey: String? = null,
    val pomodoroSnapshot: PomodoroTickSnapshot? = null,
    val timeLeft: TimeLeftSnapshot = TimeLeftCalculator.calculate(),
    val isRefreshingUsage: Boolean = false,
    val snackbarMessage: String? = null,
)

class CadenceViewModel(
    application: Application,
    private val repository: ConsistencyRepository,
    private val usageTracker: PhoneUsageTracker,
    private val pomodoroManager: PomodoroManager,
    private val insightsEngine: InsightsEngine,
) : AndroidViewModel(application) {

    private val analyticsCalculator = ConsistencyAnalyticsCalculator()
    private val _selectedPeriod = MutableStateFlow(AnalyticsPeriod.DAYS_14)
    private val _periodOffset = MutableStateFlow(0)
    private val _selectedHistoryDate = MutableStateFlow<String?>(null)
    private val _dayRolloverSignal = MutableStateFlow(DateKeyHelper.todayKey())

    private val _uiState = MutableStateFlow(CadenceUiState())
    val uiState: StateFlow<CadenceUiState> = _uiState.asStateFlow()

    init {
        observeCoreState()
        startTickerLoop()
        refreshPhoneUsage()
    }

    private fun observeCoreState() {
        viewModelScope.launch {
            combine(
                repository.allSessionsFlow,
                repository.preferencesFlow,
                _selectedPeriod,
                _periodOffset,
                _dayRolloverSignal,
            ) { sessions, prefs, period, offset, _ ->
                CoreInputs(sessions, prefs, period, offset)
            }.combine(_selectedHistoryDate) { core, historyDate ->
                core to historyDate
            }.collect { (core, historyDate) ->
                val metrics = repository.computeMetrics(core.sessions, core.prefs.dailyGoalMinutes)
                val analytics = analyticsCalculator.calculate(
                    sessions = core.sessions,
                    goalMinutes = core.prefs.dailyGoalMinutes,
                    currentStreakDays = metrics.currentStreakDays,
                    longestStreakDays = metrics.longestStreakDays,
                    period = core.period,
                    periodOffset = core.offset,
                )
                val currentUsage = _uiState.value.usageSummary
                val report = insightsEngine.buildDailyReport(
                    sessions = core.sessions,
                    metrics = metrics,
                    usage = currentUsage,
                )
                val recs = insightsEngine.buildSmartRecommendations(
                    sessions = core.sessions,
                    analytics = analytics,
                )
                _uiState.update { state ->
                    state.copy(
                        metrics = metrics,
                        preferences = core.prefs,
                        dailyReport = report,
                        analytics = analytics,
                        selectedPeriod = core.period,
                        periodOffset = core.offset,
                        smartRecommendations = recs,
                        allSessions = core.sessions,
                        selectedHistoryDateKey = historyDate,
                    )
                }
            }
        }
    }

    private fun startTickerLoop() {
        viewModelScope.launch {
            pomodoroManager.activePomodoroFlow.collect { activeState ->
                if (activeState.status == TimerStatus.RUNNING) {
                    val completed = pomodoroManager.checkAndFinalizeIfComplete(postNotification = true)
                    if (completed != null) {
                        val mins = (completed.actualFocusedSeconds / 60).coerceAtLeast(1)
                        _uiState.update {
                            it.copy(snackbarMessage = "Focus session completed (+${mins}m recorded)")
                        }
                    }
                }
                _uiState.update {
                    it.copy(pomodoroSnapshot = pomodoroManager.snapshotFor(activeState))
                }
            }
        }

        viewModelScope.launch {
            while (isActive) {
                val nowTimeLeft = TimeLeftCalculator.calculate()
                val currentDayKey = DateKeyHelper.todayKey()
                if (currentDayKey != _dayRolloverSignal.value) {
                    _dayRolloverSignal.value = currentDayKey
                    refreshPhoneUsage()
                    WidgetUpdateDispatcher.refreshAllWidgets(getApplication())
                }

                val currentPomodoro = _uiState.value.pomodoroSnapshot?.activeState
                val updatedPomodoro = if (currentPomodoro != null && currentPomodoro.status == TimerStatus.RUNNING) {
                    val snap = pomodoroManager.snapshotFor(currentPomodoro)
                    if (snap.remainingSeconds <= 0) {
                        val completed = pomodoroManager.checkAndFinalizeIfComplete(postNotification = true)
                        if (completed != null) {
                            val mins = (completed.actualFocusedSeconds / 60).coerceAtLeast(1)
                            _uiState.update {
                                it.copy(snackbarMessage = "Focus session completed (+${mins}m recorded)")
                            }
                        }
                        null
                    } else {
                        snap
                    }
                } else {
                    currentPomodoro?.let { pomodoroManager.snapshotFor(it) }
                }

                _uiState.update { state ->
                    state.copy(
                        timeLeft = nowTimeLeft,
                        pomodoroSnapshot = updatedPomodoro ?: state.pomodoroSnapshot,
                    )
                }
                delay(1000L)
            }
        }
    }

    fun onAppResumed() {
        viewModelScope.launch {
            val completed = pomodoroManager.checkAndFinalizeIfComplete(postNotification = true)
            if (completed != null) {
                val mins = (completed.actualFocusedSeconds / 60).coerceAtLeast(1)
                _uiState.update {
                    it.copy(snackbarMessage = "Focus session completed (+${mins}m recorded)")
                }
            }
            val currentDayKey = DateKeyHelper.todayKey()
            if (currentDayKey != _dayRolloverSignal.value) {
                _dayRolloverSignal.value = currentDayKey
            }
            refreshPhoneUsage()
        }
    }

    fun startPomodoroSession(
        durationMinutes: Int,
        taskName: String,
        category: String,
        description: String,
        onStarted: () -> Unit = {},
    ) {
        viewModelScope.launch {
            val started = pomodoroManager.startSession(
                durationMinutes = durationMinutes,
                taskName = taskName,
                category = category,
                description = description,
                source = FocusSessionSource.POMODORO,
            )
            if (started) {
                onStarted()
            } else {
                _uiState.update {
                    it.copy(snackbarMessage = "A focus session is already active")
                }
                onStarted()
            }
        }
    }

    fun pausePomodoro() {
        viewModelScope.launch { pomodoroManager.pauseSession() }
    }

    fun resumePomodoro() {
        viewModelScope.launch { pomodoroManager.resumeSession() }
    }

    fun restartPomodoro() {
        viewModelScope.launch {
            pomodoroManager.restartSession()
            _uiState.update { it.copy(snackbarMessage = "Session restarted") }
        }
    }

    fun endPomodoroEarly(onEnded: () -> Unit = {}) {
        viewModelScope.launch {
            val saved = pomodoroManager.endSessionEarly()
            val msg = when {
                saved == null -> "Session ended (less than 1s — nothing recorded)"
                saved.status == FocusSessionStatus.COMPLETED ->
                    "Focus session completed (+${DateKeyHelper.formatSecondsReadable(saved.actualFocusedSeconds)})"
                else ->
                    "Recorded ${DateKeyHelper.formatSecondsReadable(saved.actualFocusedSeconds)} of actual focus"
            }
            _uiState.update { it.copy(snackbarMessage = msg) }
            onEnded()
        }
    }

    fun refreshPhoneUsage() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshingUsage = true) }
            val rules = repository.appRulesFlow.first()
            val usage = usageTracker.queryTodayUsage(rules)
            val currentState = _uiState.value
            val report = insightsEngine.buildDailyReport(
                sessions = currentState.allSessions,
                metrics = currentState.metrics,
                usage = usage,
            )
            _uiState.update {
                it.copy(
                    usageSummary = usage,
                    dailyReport = report,
                    isRefreshingUsage = false,
                )
            }
        }
    }

    fun openUsageAccessSettings() {
        usageTracker.openUsageAccessSettings()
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
                it.copy(snackbarMessage = "${item.appName} tagged as ${nextBucket.label}")
            }
        }
    }

    fun selectAnalyticsPeriod(period: AnalyticsPeriod) {
        _selectedPeriod.value = period
        _periodOffset.value = 0
    }

    fun stepAnalyticsOffset(delta: Int) {
        _periodOffset.value = (_periodOffset.value + delta).coerceAtMost(0)
    }

    fun resetAnalyticsToCurrent() {
        _periodOffset.value = 0
    }

    fun selectHistoryDate(dateKey: String?) {
        _selectedHistoryDate.value = dateKey
    }

    fun updateGoalMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.updateDailyGoal(minutes)
            WidgetUpdateDispatcher.refreshAllWidgets(getApplication())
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

    fun updateDefaultWidgetFocusMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.updateDefaultWidgetFocusMinutes(minutes)
            WidgetUpdateDispatcher.refreshFocusWidget(getApplication())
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
            title = "b² Consistency Check",
            message = if (metrics.todayMinutes < metrics.dailyGoalMinutes) {
                "You've recorded ${metrics.todayMinutes}m of ${metrics.dailyGoalMinutes}m today. A 25m focus session on $priority moves you closer to your target."
            } else {
                "Daily target reached (${metrics.todayMinutes}m recorded). Your ${metrics.currentStreakDays}-day streak is intact."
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

    private data class CoreInputs(
        val sessions: List<FocusSessionEntity>,
        val prefs: UserPreferences,
        val period: AnalyticsPeriod,
        val offset: Int,
    )

    companion object {
        fun factory(app: CadenceApplication): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CadenceViewModel(
                        application = app,
                        repository = app.consistencyRepository,
                        usageTracker = app.phoneUsageTracker,
                        pomodoroManager = app.pomodoroManager,
                        insightsEngine = app.insightsEngine,
                    ) as T
                }
            }
    }
}
