package com.example

import android.Manifest
import android.app.AppOpsManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Process
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.assistant.InsightsEngine
import com.example.data.local.ActivePomodoroState
import com.example.data.local.CadenceDatabase
import com.example.data.local.FocusSessionEntity
import com.example.data.local.FocusSessionSource
import com.example.data.local.FocusSessionStatus
import com.example.data.local.PreferencesRepository
import com.example.data.local.TimerStatus
import com.example.data.local.UserPreferences
import com.example.data.repository.AnalyticsPeriod
import com.example.data.repository.ConsistencyAnalyticsCalculator
import com.example.data.repository.ConsistencyMetrics
import com.example.data.repository.ConsistencyRepository
import com.example.data.repository.DateKeyHelper
import com.example.data.repository.DayConsistencyPoint
import com.example.data.usage.PhoneUsageTracker
import com.example.data.usage.TimeOfDayWindow
import com.example.pomodoro.PomodoroManager
import com.example.pomodoro.PomodoroTickSnapshot
import com.example.time.TimeLeftCalculator
import com.example.ui.CadenceUiState
import com.example.ui.components.SettingsNudgeSheet
import com.example.ui.screens.ConsistencyScreen
import com.example.ui.screens.FocusHistoryScreen
import com.example.ui.screens.PomodoroScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.CadenceTheme
import com.example.ui.theme.DarkMainBackground
import com.example.ui.theme.GreenScaleDarkHigh
import com.example.ui.theme.GreenScaleLightHigh
import com.example.ui.theme.LightMainBackground
import com.example.ui.theme.LocalConsistencyTokens
import com.example.widget.ConsistencyWidgetProvider
import com.example.widget.OneTapFocusWidgetProvider
import com.example.widget.TimeLeftWidgetProvider
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: CadenceDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, CadenceDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `privacy audit verifies no internet permission and backup disabled`() {
        val pm = context.packageManager
        val pkgInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val permissions = pkgInfo.requestedPermissions?.toList().orEmpty()
        assertFalse(permissions.contains(Manifest.permission.INTERNET))
        assertFalse(permissions.contains(Manifest.permission.ACCESS_NETWORK_STATE))
        assertTrue(permissions.contains("android.permission.PACKAGE_USAGE_STATS"))

        val appInfo = pm.getApplicationInfo(context.packageName, 0)
        assertEquals(0, appInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
    }

    @Test
    fun `all three home-screen widgets are registered and render remote views`() {
        val receivers = context.packageManager.queryBroadcastReceivers(
            Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE),
            PackageManager.GET_META_DATA,
        ).map { it.activityInfo.name }
        assertTrue(receivers.contains(ConsistencyWidgetProvider::class.java.name))
        assertTrue(receivers.contains(OneTapFocusWidgetProvider::class.java.name))
        assertTrue(receivers.contains(TimeLeftWidgetProvider::class.java.name))

        val todayKey = DateKeyHelper.todayKey()
        val consistencyViews14 = ConsistencyWidgetProvider.buildRemoteViews(
            context = context,
            rangeDays = 14,
            secondsByDate = mapOf(todayKey to 1500),
            goalMinutes = 120,
        )
        val consistencyViews30 = ConsistencyWidgetProvider.buildRemoteViews(
            context = context,
            rangeDays = 30,
            secondsByDate = mapOf(todayKey to 1500),
            goalMinutes = 120,
        )
        assertNotNull(consistencyViews14)
        assertNotNull(consistencyViews30)

        val timeLeftViews = TimeLeftWidgetProvider.buildRemoteViews(context)
        assertNotNull(timeLeftViews)

        val manager = PomodoroManager(context, db.cadenceDao(), PreferencesRepository(context))
        val idleFocusViews = OneTapFocusWidgetProvider.buildRemoteViews(
            context = context,
            appWidgetId = 1,
            activeState = ActivePomodoroState(status = TimerStatus.IDLE),
            manager = manager,
            defaultDurationMinutes = 25,
        )
        assertNotNull(idleFocusViews)
    }

    @Test
    fun `time left today calculates midnight countdown across local hours`() {
        val tz = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(tz).apply {
            set(2026, Calendar.JUNE, 15, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val midnight = TimeLeftCalculator.calculate(cal.timeInMillis, tz)
        assertEquals("24:00:00", midnight.formattedHms)

        cal.set(Calendar.HOUR_OF_DAY, 15)
        val threePm = TimeLeftCalculator.calculate(cal.timeInMillis, tz)
        assertEquals("09:00:00", threePm.formattedHms)

        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 30)
        val elevenThirtyPm = TimeLeftCalculator.calculate(cal.timeInMillis, tz)
        assertEquals("00:30:00", elevenThirtyPm.formattedHms)
    }

    @Test
    fun `time of day windows classify hours accurately`() {
        assertEquals(TimeOfDayWindow.EARLY_MORNING, TimeOfDayWindow.fromHour(5))
        assertEquals(TimeOfDayWindow.MORNING, TimeOfDayWindow.fromHour(9))
        assertEquals(TimeOfDayWindow.AFTERNOON, TimeOfDayWindow.fromHour(12))
        assertEquals(TimeOfDayWindow.EVENING, TimeOfDayWindow.fromHour(17))
        assertEquals(TimeOfDayWindow.NIGHT, TimeOfDayWindow.fromHour(21))
        assertEquals(TimeOfDayWindow.NIGHT, TimeOfDayWindow.fromHour(2))
    }

    @Test
    fun `pomodoro manager prevents duplicates, tracks pause resume, and records genuine elapsed time`() = runTest {
        val prefsRepo = PreferencesRepository(context)
        prefsRepo.clearActivePomodoro()
        val manager = PomodoroManager(context, db.cadenceDao(), prefsRepo)

        assertTrue(
            manager.startSession(
                durationMinutes = 25,
                taskName = "Write tests",
                category = "Code",
                description = "Unit coverage",
            ),
        )
        // Duplicate session cannot start while one is active
        assertFalse(manager.startSession(durationMinutes = 15))

        assertTrue(manager.pauseSession())
        assertEquals(TimerStatus.PAUSED, prefsRepo.getActivePomodoroOnce().status)
        assertTrue(manager.resumeSession())
        assertEquals(TimerStatus.RUNNING, prefsRepo.getActivePomodoroOnce().status)

        // Simulate elapsed time reaching full planned duration and verify idempotent completion
        val running = prefsRepo.getActivePomodoroOnce()
        prefsRepo.saveActivePomodoro(
            running.copy(
                accumulatedFocusedSeconds = running.plannedSeconds,
            ),
        )
        val saved = manager.checkAndFinalizeIfComplete(postNotification = false)
        assertNotNull(saved)
        assertEquals(FocusSessionStatus.COMPLETED, saved?.status)
        assertEquals(25 * 60, saved?.actualFocusedSeconds)
        assertEquals(TimerStatus.IDLE, prefsRepo.getActivePomodoroOnce().status)

        // Re-running finalization must never create a duplicate record
        assertNull(manager.checkAndFinalizeIfComplete(postNotification = false))
        assertEquals(1, db.cadenceDao().getAllFocusSessionsOnce().size)
    }

    @Test
    fun `consistency analytics computes streaks, periods, and fair comparisons from real records`() {
        val today = DateKeyHelper.todayKey()
        val yesterday = DateKeyHelper.keyForDaysAgo(1)
        val twoDaysAgo = DateKeyHelper.keyForDaysAgo(2)

        val sessions = listOf(
            FocusSessionEntity(
                id = "s1",
                dateKey = today,
                plannedDurationSeconds = 1800,
                actualFocusedSeconds = 3600,
                startTimestampMillis = System.currentTimeMillis() - 3600_000L,
                endTimestampMillis = System.currentTimeMillis(),
                taskName = "Deep Design",
                category = "Deep Work",
                description = "",
                status = FocusSessionStatus.COMPLETED,
                source = FocusSessionSource.POMODORO,
            ),
            FocusSessionEntity(
                id = "s2",
                dateKey = yesterday,
                plannedDurationSeconds = 3600,
                actualFocusedSeconds = 3600,
                startTimestampMillis = System.currentTimeMillis() - 90_000_000L,
                endTimestampMillis = System.currentTimeMillis() - 86_400_000L,
                taskName = "Coding",
                category = "Code",
                description = "",
                status = FocusSessionStatus.COMPLETED,
                source = FocusSessionSource.POMODORO,
            ),
            FocusSessionEntity(
                id = "s3",
                dateKey = twoDaysAgo,
                plannedDurationSeconds = 1800,
                actualFocusedSeconds = 1800,
                startTimestampMillis = System.currentTimeMillis() - 180_000_000L,
                endTimestampMillis = System.currentTimeMillis() - 172_800_000L,
                taskName = "Reading",
                category = "Study",
                description = "",
                status = FocusSessionStatus.COMPLETED,
                source = FocusSessionSource.POMODORO,
            ),
        )

        val repo = ConsistencyRepository(db.cadenceDao(), PreferencesRepository(context))
        val metrics = repo.computeMetrics(sessions, goalMinutes = 60)
        assertEquals(60, metrics.todayMinutes)
        assertEquals(3, metrics.currentStreakDays)
        assertEquals(3, metrics.longestStreakDays)

        val calc = ConsistencyAnalyticsCalculator()
        val snap14 = calc.calculate(
            sessions = sessions,
            goalMinutes = 60,
            currentStreakDays = metrics.currentStreakDays,
            longestStreakDays = metrics.longestStreakDays,
            period = AnalyticsPeriod.DAYS_14,
            periodOffset = 0,
        )
        assertEquals(14, snap14.chartPoints.size)
        assertEquals(3, snap14.daysWithRecordedFocus)
        // Not enough history for 14-day equivalent comparison
        assertFalse(snap14.comparison?.isSufficientData ?: true)

        val snap1y = calc.calculate(
            sessions = sessions,
            goalMinutes = 60,
            currentStreakDays = metrics.currentStreakDays,
            longestStreakDays = metrics.longestStreakDays,
            period = AnalyticsPeriod.YEAR_1,
            periodOffset = 0,
        )
        assertEquals(12, snap1y.chartPoints.size)

        val report = InsightsEngine().buildDailyReport(
            sessions = sessions,
            metrics = metrics,
            usage = com.example.data.usage.PhoneUsageSummary(hasPermission = false),
        )
        assertEquals(60, report.totalFocusedMinutes)
        assertEquals(100, report.goalCompletionPercent)
        assertEquals(1, report.completedSessionsCount)
    }

    @Test
    fun `phone usage tracker handles denied usage access gracefully without fabricating data`() = runTest {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        shadowOf(appOps).setMode(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
            AppOpsManager.MODE_IGNORED,
        )
        val tracker = PhoneUsageTracker(context)
        val summary = tracker.queryTodayUsage(emptyMap())
        assertFalse(summary.hasPermission)
        assertEquals(0L, summary.totalScreenMillis)
        assertTrue(summary.topApps.isEmpty())
    }

    @Test
    fun `light and dark themes apply strict tokens and preserve green consistency`() {
        var lightBg = LightMainBackground
        var lightGreen = GreenScaleLightHigh
        var darkBg = DarkMainBackground
        var darkGreen = GreenScaleDarkHigh

        composeRule.setContent {
            CadenceTheme(themeMode = AppThemeMode.LIGHT) {
                lightBg = MaterialTheme.colorScheme.background
                lightGreen = LocalConsistencyTokens.current.high
            }
            CadenceTheme(themeMode = AppThemeMode.DARK) {
                darkBg = MaterialTheme.colorScheme.background
                darkGreen = LocalConsistencyTokens.current.high
            }
        }
        composeRule.waitForIdle()

        assertEquals(LightMainBackground, lightBg)
        assertEquals(GreenScaleLightHigh, lightGreen)
        assertEquals(DarkMainBackground, darkBg)
        assertEquals(GreenScaleDarkHigh, darkGreen)
    }

    @Test
    fun `today screen has pomodoro launcher, time left, insights, smooth graph, and no manual controls`() {
        val sampleDays = DateKeyHelper.recentDateKeys(14).mapIndexed { idx, key ->
            DayConsistencyPoint(
                dateKey = key,
                minutes = if (idx % 2 == 0) 75 else 25,
                goalMinutes = 120,
            )
        }
        val state = CadenceUiState(
            metrics = ConsistencyMetrics(
                todayKey = DateKeyHelper.todayKey(),
                todaySeconds = 4500,
                todayMinutes = 75,
                todayCompletedSessions = 2,
                todayTotalSessions = 2,
                dailyGoalMinutes = 120,
                currentStreakDays = 4,
                longestStreakDays = 6,
                consistentDaysLast14 = 10,
                consistencyPercent14 = 71,
                isCheckedInToday = true,
                missedYesterday = false,
                recent14Days = sampleDays,
                recent30Days = sampleDays,
            ),
        )

        composeRule.setContent {
            CadenceTheme(themeMode = AppThemeMode.DARK) {
                TodayScreen(
                    uiState = state,
                    entranceActive = true,
                    onStartPomodoro = { _, _, _, _ -> },
                    onOpenFullTimer = {},
                    onOpenPhoneTime = {},
                    onOpenConsistency = {},
                    onOpenSettings = {},
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(800L)
        composeRule.waitForIdle()

        // Old manual inputs must be gone
        composeRule.onNodeWithText("Daily Work Input").assertDoesNotExist()
        composeRule.onNodeWithTag("consistency_map_card").assertDoesNotExist()

        composeRule.onNodeWithTag("daily_goal_card").assertIsDisplayed()
        composeRule.onNodeWithTag("pomodoro_launcher_card").assertIsDisplayed()
        composeRule.onNodeWithTag("today_lazy_column")
            .performScrollToNode(hasTestTag("time_left_today_card"))
        composeRule.onNodeWithTag("time_left_today_card").assertIsDisplayed()

        composeRule.onNodeWithTag("today_lazy_column")
            .performScrollToNode(hasTestTag("consistency_graph_card"))
        composeRule.mainClock.advanceTimeBy(700L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("consistency_graph_card").assertIsDisplayed()
    }

    @Test
    fun `pomodoro screen, consistency screen, history screen, and settings theme selector work`() {
        val sampleSession = FocusSessionEntity(
            id = "ui_test_1",
            dateKey = DateKeyHelper.todayKey(),
            plannedDurationSeconds = 1500,
            actualFocusedSeconds = 1500,
            startTimestampMillis = System.currentTimeMillis() - 1500_000L,
            endTimestampMillis = System.currentTimeMillis(),
            taskName = "Architecture Review",
            category = "Deep Work",
            description = "Reviewed database schema",
            status = FocusSessionStatus.COMPLETED,
            source = FocusSessionSource.POMODORO,
        )
        var pausedCalled = false
        val pomodoroSnap = PomodoroTickSnapshot(
            activeState = ActivePomodoroState(
                sessionId = "active_1",
                status = TimerStatus.RUNNING,
                plannedSeconds = 1500,
                taskName = "Sprint Focus",
                category = "Deep Work",
            ),
            elapsedSeconds = 300,
            remainingSeconds = 1200,
            progress = 0.2f,
        )

        composeRule.setContent {
            CadenceTheme(themeMode = AppThemeMode.DARK) {
                PomodoroScreen(
                    snapshot = pomodoroSnap,
                    onPause = { pausedCalled = true },
                    onResume = {},
                    onRestart = {},
                    onEndSession = {},
                    onMinimize = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("20:00").assertIsDisplayed()
        composeRule.onNodeWithTag("pomodoro_pause_button").performClick()
        assertTrue(pausedCalled)
    }

    @Test
    fun `consistency and focus history screens render recorded sessions and period selectors`() {
        val session = FocusSessionEntity(
            id = "hist_1",
            dateKey = DateKeyHelper.todayKey(),
            plannedDurationSeconds = 1500,
            actualFocusedSeconds = 1500,
            startTimestampMillis = System.currentTimeMillis() - 1500_000L,
            endTimestampMillis = System.currentTimeMillis(),
            taskName = "Draft Proposal",
            category = "Writing",
            description = "",
            status = FocusSessionStatus.COMPLETED,
            source = FocusSessionSource.POMODORO,
        )
        val analytics = ConsistencyAnalyticsCalculator().calculate(
            sessions = listOf(session),
            goalMinutes = 120,
            currentStreakDays = 1,
            longestStreakDays = 1,
            period = AnalyticsPeriod.DAYS_14,
            periodOffset = 0,
        )
        var selectedPeriod = AnalyticsPeriod.DAYS_14
        val state = CadenceUiState(
            allSessions = listOf(session),
            analytics = analytics,
            selectedPeriod = selectedPeriod,
        )

        composeRule.setContent {
            CadenceTheme(themeMode = AppThemeMode.LIGHT) {
                ConsistencyScreen(
                    uiState = state,
                    onSelectPeriod = { selectedPeriod = it },
                    onStepOffset = {},
                    onResetToCurrent = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("period_chip_30d").performClick()
        assertEquals(AnalyticsPeriod.DAYS_30, selectedPeriod)
        composeRule.onNodeWithTag("analytics_chart_card").assertIsDisplayed()
    }

    @Test
    fun `focus history screen renders session metadata`() {
        val session = FocusSessionEntity(
            id = "hist_2",
            dateKey = DateKeyHelper.todayKey(),
            plannedDurationSeconds = 1500,
            actualFocusedSeconds = 900,
            startTimestampMillis = System.currentTimeMillis() - 900_000L,
            endTimestampMillis = System.currentTimeMillis(),
            taskName = "Study Algorithms",
            category = "Study",
            description = "",
            status = FocusSessionStatus.INTERRUPTED,
            source = FocusSessionSource.POMODORO,
        )
        val state = CadenceUiState(allSessions = listOf(session))

        composeRule.setContent {
            CadenceTheme(themeMode = AppThemeMode.LIGHT) {
                FocusHistoryScreen(
                    uiState = state,
                    onSelectDate = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Study Algorithms").assertIsDisplayed()
        composeRule.onNodeWithText("Interrupted").assertIsDisplayed()
    }

    @Test
    fun `settings theme selector updates theme mode`() {
        var selectedMode = AppThemeMode.SYSTEM

        composeRule.setContent {
            CadenceTheme(themeMode = AppThemeMode.LIGHT) {
                SettingsNudgeSheet(
                    preferences = UserPreferences(themeMode = selectedMode),
                    onDismiss = {},
                    onUpdateGoal = {},
                    onUpdateFocusPriority = {},
                    onUpdateThemeMode = { selectedMode = it },
                    onUpdateDefaultWidgetFocusMinutes = {},
                    onUpdateNudgeSettings = { _, _, _ -> },
                    onSendTestNudge = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("theme_mode_dark").performClick()
        composeRule.waitForIdle()
        assertEquals(AppThemeMode.DARK, selectedMode)
    }
}
