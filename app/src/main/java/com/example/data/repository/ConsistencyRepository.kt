package com.example.data.repository

import com.example.data.local.AppCategoryRuleEntity
import com.example.data.local.CadenceDao
import com.example.data.local.FocusSessionEntity
import com.example.data.local.FocusSessionStatus
import com.example.data.local.PreferencesRepository
import com.example.data.local.UserPreferences
import com.example.data.usage.UsageBucket
import com.example.ui.theme.AppThemeMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

object DateKeyHelper {
    private fun keyFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getDefault()
        }

    private fun labelFormat(): SimpleDateFormat =
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).apply {
            timeZone = TimeZone.getDefault()
        }

    private fun shortDateFormat(): SimpleDateFormat =
        SimpleDateFormat("MMM d", Locale.getDefault()).apply {
            timeZone = TimeZone.getDefault()
        }

    private fun monthYearFormat(): SimpleDateFormat =
        SimpleDateFormat("MMM yyyy", Locale.getDefault()).apply {
            timeZone = TimeZone.getDefault()
        }

    private fun timeFormat(): SimpleDateFormat =
        SimpleDateFormat("h:mm a", Locale.getDefault()).apply {
            timeZone = TimeZone.getDefault()
        }

    fun todayKey(): String = keyFormat().format(Calendar.getInstance().time)

    fun dateKeyForMillis(millis: Long): String = keyFormat().format(millis)

    fun keyForDaysAgo(daysAgo: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return keyFormat().format(cal.time)
    }

    fun formatReadableDate(dateKey: String): String {
        return try {
            val date = keyFormat().parse(dateKey)
            if (date != null) labelFormat().format(date) else dateKey
        } catch (_: Exception) {
            dateKey
        }
    }

    fun formatShortDate(dateKey: String): String {
        return try {
            val date = keyFormat().parse(dateKey)
            if (date != null) shortDateFormat().format(date) else dateKey
        } catch (_: Exception) {
            dateKey
        }
    }

    fun formatTimeOfDay(millis: Long): String = timeFormat().format(millis)

    fun formatMonthYear(cal: Calendar): String = monthYearFormat().format(cal.time)

    fun formatMonthKeyReadable(monthKey: String): String {
        return try {
            val fmt = SimpleDateFormat("yyyy-MM", Locale.US)
            val date = fmt.parse(monthKey)
            if (date != null) monthYearFormat().format(date) else monthKey
        } catch (_: Exception) {
            monthKey
        }
    }

    fun recentDateKeys(days: Int = 28): List<String> {
        return (days - 1 downTo 0).map { keyForDaysAgo(it) }
    }

    fun parseDateToCalendar(dateKey: String): Calendar? {
        return try {
            val date = keyFormat().parse(dateKey) ?: return null
            Calendar.getInstance().apply { time = date }
        } catch (_: Exception) {
            null
        }
    }

    fun daysBetween(startKey: String, endKey: String): Int {
        val start = parseDateToCalendar(startKey) ?: return 0
        val end = parseDateToCalendar(endKey) ?: return 0
        start.set(Calendar.HOUR_OF_DAY, 12)
        end.set(Calendar.HOUR_OF_DAY, 12)
        val diff = end.timeInMillis - start.timeInMillis
        return (diff / (24L * 60L * 60L * 1000L)).toInt()
    }

    fun hourOfDay(millis: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    fun formatMinutesCompact(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun formatSecondsReadable(totalSeconds: Int): String {
        val mins = totalSeconds / 60
        val secs = totalSeconds % 60
        return when {
            mins >= 60 -> {
                val h = mins / 60
                val remM = mins % 60
                if (remM > 0) "${h}h ${remM}m" else "${h}h"
            }
            mins > 0 -> "${mins}m"
            else -> "${secs}s"
        }
    }
}

data class DayConsistencyPoint(
    val dateKey: String,
    val minutes: Int,
    val goalMinutes: Int,
) {
    val ratio: Float
        get() = if (goalMinutes <= 0) 0f else (minutes.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1.5f)
}

data class ConsistencyMetrics(
    val todayKey: String,
    val todaySeconds: Int,
    val todayMinutes: Int,
    val todayCompletedSessions: Int,
    val todayTotalSessions: Int,
    val dailyGoalMinutes: Int,
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val consistentDaysLast14: Int,
    val consistencyPercent14: Int,
    val isCheckedInToday: Boolean,
    val missedYesterday: Boolean,
    val recent14Days: List<DayConsistencyPoint>,
    val recent30Days: List<DayConsistencyPoint>,
)

class ConsistencyRepository(
    private val dao: CadenceDao,
    private val prefsRepo: PreferencesRepository,
) {
    val allSessionsFlow: Flow<List<FocusSessionEntity>> = dao.observeAllFocusSessions()
    val preferencesFlow: Flow<UserPreferences> = prefsRepo.preferencesFlow

    val appRulesFlow: Flow<Map<String, UsageBucket>> = dao.observeAllAppRules().map { rules ->
        rules.associate { entity ->
            val bucket = runCatching { UsageBucket.valueOf(entity.bucket) }.getOrDefault(UsageBucket.NEUTRAL)
            entity.packageName to bucket
        }
    }

    suspend fun setAppBucket(packageName: String, appLabel: String, bucket: UsageBucket) {
        dao.upsertAppRule(
            AppCategoryRuleEntity(
                packageName = packageName,
                appLabel = appLabel,
                bucket = bucket.name,
            ),
        )
    }

    suspend fun updateDailyGoal(minutes: Int) = prefsRepo.updateDailyGoal(minutes)

    suspend fun updateNudgeSettings(enabled: Boolean, hour: Int, minute: Int) =
        prefsRepo.updateNudgeSettings(enabled, hour, minute)

    suspend fun updateFocusPriority(priority: String) = prefsRepo.updateFocusPriority(priority)

    suspend fun updateThemeMode(mode: AppThemeMode) = prefsRepo.updateThemeMode(mode)

    suspend fun updateDefaultWidgetFocusMinutes(minutes: Int) =
        prefsRepo.updateDefaultWidgetFocusMinutes(minutes)

    fun streakThresholdMinutes(goalMinutes: Int): Int =
        (goalMinutes * 0.5f).toInt().coerceAtLeast(15)

    fun computeMetrics(
        sessions: List<FocusSessionEntity>,
        goalMinutes: Int,
    ): ConsistencyMetrics {
        val secondsByDate = sessions.groupBy { it.dateKey }
            .mapValues { (_, list) -> list.sumOf { it.actualFocusedSeconds } }
        val minutesByDate = secondsByDate.mapValues { (_, secs) -> secs / 60 }

        val todayKey = DateKeyHelper.todayKey()
        val yesterdayKey = DateKeyHelper.keyForDaysAgo(1)
        val todaySessions = sessions.filter { it.dateKey == todayKey }
        val todaySeconds = secondsByDate[todayKey] ?: 0
        val todayMinutes = todaySeconds / 60
        val todayCompleted = todaySessions.count { it.status == FocusSessionStatus.COMPLETED }

        val minConsistentThreshold = streakThresholdMinutes(goalMinutes)

        // Current streak: include today if today hits threshold; otherwise consecutive days ending yesterday.
        var currentStreak = 0
        val startOffset = if (todayMinutes >= minConsistentThreshold) 0 else 1
        for (offset in startOffset..3650) {
            val key = DateKeyHelper.keyForDaysAgo(offset)
            val mins = minutesByDate[key] ?: 0
            if (mins >= minConsistentThreshold) {
                currentStreak++
            } else {
                break
            }
        }

        // Longest streak across all recorded history
        val longestStreak = computeLongestStreak(minutesByDate, minConsistentThreshold, todayKey)

        val last14Keys = DateKeyHelper.recentDateKeys(14)
        val consistentLast14 = last14Keys.count { key ->
            (minutesByDate[key] ?: 0) >= minConsistentThreshold
        }
        val consistencyPercent14 = ((consistentLast14 / 14f) * 100f).toInt().coerceIn(0, 100)

        val recent30 = DateKeyHelper.recentDateKeys(30).map { key ->
            DayConsistencyPoint(
                dateKey = key,
                minutes = minutesByDate[key] ?: 0,
                goalMinutes = goalMinutes,
            )
        }
        val recent14 = recent30.takeLast(14)

        val yesterdayMinutes = minutesByDate[yesterdayKey] ?: 0
        val missedYesterday = yesterdayMinutes < minConsistentThreshold

        return ConsistencyMetrics(
            todayKey = todayKey,
            todaySeconds = todaySeconds,
            todayMinutes = todayMinutes,
            todayCompletedSessions = todayCompleted,
            todayTotalSessions = todaySessions.size,
            dailyGoalMinutes = goalMinutes,
            currentStreakDays = currentStreak,
            longestStreakDays = maxOf(longestStreak, currentStreak),
            consistentDaysLast14 = consistentLast14,
            consistencyPercent14 = consistencyPercent14,
            isCheckedInToday = todaySeconds > 0,
            missedYesterday = missedYesterday,
            recent14Days = recent14,
            recent30Days = recent30,
        )
    }

    private fun computeLongestStreak(
        minutesByDate: Map<String, Int>,
        thresholdMinutes: Int,
        todayKey: String,
    ): Int {
        val earliestKey = minutesByDate.keys.minOrNull() ?: return 0
        val totalSpan = DateKeyHelper.daysBetween(earliestKey, todayKey).coerceIn(0, 3650)
        var longest = 0
        var running = 0
        val cal = DateKeyHelper.parseDateToCalendar(earliestKey) ?: return 0
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        for (i in 0..totalSpan) {
            val key = fmt.format(cal.time)
            if ((minutesByDate[key] ?: 0) >= thresholdMinutes) {
                running++
                if (running > longest) longest = running
            } else {
                running = 0
            }
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return longest
    }
}
