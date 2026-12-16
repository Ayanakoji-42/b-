package com.example.data.repository

import com.example.data.local.AppCategoryRuleEntity
import com.example.data.local.CadenceDao
import com.example.data.local.DailyCheckInEntity
import com.example.data.local.PreferencesRepository
import com.example.data.local.UserPreferences
import com.example.data.usage.UsageBucket
import com.example.ui.theme.AppThemeMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

object DateKeyHelper {
    private val keyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val labelFormat = SimpleDateFormat("EEE, MMM d", Locale.getDefault())

    fun todayKey(): String = keyFormat.format(Calendar.getInstance().time)

    fun keyForDaysAgo(daysAgo: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return keyFormat.format(cal.time)
    }

    fun formatReadableDate(dateKey: String): String {
        return try {
            val date = keyFormat.parse(dateKey)
            if (date != null) labelFormat.format(date) else dateKey
        } catch (_: Exception) {
            dateKey
        }
    }

    fun recentDateKeys(days: Int = 28): List<String> {
        return (days - 1 downTo 0).map { keyForDaysAgo(it) }
    }
}

data class ConsistencyMetrics(
    val todayKey: String,
    val todayMinutes: Int,
    val todayNote: String,
    val todayEnergy: String,
    val dailyGoalMinutes: Int,
    val currentStreakDays: Int,
    val consistentDaysLast14: Int,
    val consistencyPercent14: Int,
    val isCheckedInToday: Boolean,
    val missedYesterday: Boolean,
    val recent28Days: List<DayConsistencyPoint>,
)

data class DayConsistencyPoint(
    val dateKey: String,
    val minutes: Int,
    val goalMinutes: Int,
) {
    val ratio: Float
        get() = if (goalMinutes <= 0) 0f else (minutes.toFloat() / goalMinutes.toFloat()).coerceIn(0f, 1.5f)
}

class ConsistencyRepository(
    private val dao: CadenceDao,
    private val prefsRepo: PreferencesRepository,
) {
    val allCheckInsFlow: Flow<List<DailyCheckInEntity>> = dao.observeAllCheckIns()
    val preferencesFlow: Flow<UserPreferences> = prefsRepo.preferencesFlow

    val appRulesFlow: Flow<Map<String, UsageBucket>> = dao.observeAllAppRules().map { rules ->
        rules.associate { entity ->
            val bucket = runCatching { UsageBucket.valueOf(entity.bucket) }.getOrDefault(UsageBucket.NEUTRAL)
            entity.packageName to bucket
        }
    }

    suspend fun logProductiveMinutes(
        minutesToAdd: Int,
        note: String? = null,
        energyTag: String? = null,
    ) {
        val today = DateKeyHelper.todayKey()
        val existing = dao.getCheckInOnce(today)
        val updatedMinutes = ((existing?.productiveMinutes ?: 0) + minutesToAdd).coerceIn(0, 1440)
        val updatedNote = note?.trim()?.takeIf { it.isNotEmpty() } ?: existing?.focusInputSummary.orEmpty()
        val updatedEnergy = energyTag ?: existing?.energyTag ?: "Steady"

        dao.upsertCheckIn(
            DailyCheckInEntity(
                dateKey = today,
                productiveMinutes = updatedMinutes,
                focusInputSummary = updatedNote,
                energyTag = updatedEnergy,
                updatedAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun saveTodayCheckIn(
        totalMinutes: Int,
        note: String,
        energyTag: String,
    ) {
        val today = DateKeyHelper.todayKey()
        dao.upsertCheckIn(
            DailyCheckInEntity(
                dateKey = today,
                productiveMinutes = totalMinutes.coerceIn(0, 1440),
                focusInputSummary = note.trim(),
                energyTag = energyTag,
                updatedAtMillis = System.currentTimeMillis(),
            ),
        )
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

    suspend fun getTodayCheckInOnce(): DailyCheckInEntity? =
        dao.getCheckInOnce(DateKeyHelper.todayKey())

    suspend fun updateDailyGoal(minutes: Int) = prefsRepo.updateDailyGoal(minutes)

    suspend fun updateNudgeSettings(enabled: Boolean, hour: Int, minute: Int) =
        prefsRepo.updateNudgeSettings(enabled, hour, minute)

    suspend fun updateFocusPriority(priority: String) = prefsRepo.updateFocusPriority(priority)

    suspend fun updateThemeMode(mode: AppThemeMode) = prefsRepo.updateThemeMode(mode)

    fun computeMetrics(
        checkIns: List<DailyCheckInEntity>,
        goalMinutes: Int,
    ): ConsistencyMetrics {
        val byDate = checkIns.associateBy { it.dateKey }
        val todayKey = DateKeyHelper.todayKey()
        val yesterdayKey = DateKeyHelper.keyForDaysAgo(1)
        val todayEntry = byDate[todayKey]
        val todayMinutes = todayEntry?.productiveMinutes ?: 0

        // Threshold for a day counting as consistent: at least 50% of daily goal (or >= 15 min)
        val minConsistentThreshold = (goalMinutes * 0.5f).toInt().coerceAtLeast(15)

        var streak = 0
        // If today already hits threshold, include today; otherwise count unbroken streak ending yesterday.
        val startOffset = if (todayMinutes >= minConsistentThreshold) 0 else 1
        for (offset in startOffset..365) {
            val key = DateKeyHelper.keyForDaysAgo(offset)
            val mins = byDate[key]?.productiveMinutes ?: 0
            if (mins >= minConsistentThreshold) {
                streak++
            } else {
                break
            }
        }

        val last14Keys = DateKeyHelper.recentDateKeys(14)
        val consistentLast14 = last14Keys.count { key ->
            (byDate[key]?.productiveMinutes ?: 0) >= minConsistentThreshold
        }
        val consistencyPercent14 = ((consistentLast14 / 14f) * 100f).toInt().coerceIn(0, 100)

        val recent28 = DateKeyHelper.recentDateKeys(28).map { key ->
            DayConsistencyPoint(
                dateKey = key,
                minutes = byDate[key]?.productiveMinutes ?: 0,
                goalMinutes = goalMinutes,
            )
        }

        val yesterdayMinutes = byDate[yesterdayKey]?.productiveMinutes ?: 0
        val missedYesterday = yesterdayMinutes < minConsistentThreshold

        return ConsistencyMetrics(
            todayKey = todayKey,
            todayMinutes = todayMinutes,
            todayNote = todayEntry?.focusInputSummary.orEmpty(),
            todayEnergy = todayEntry?.energyTag ?: "Steady",
            dailyGoalMinutes = goalMinutes,
            currentStreakDays = streak,
            consistentDaysLast14 = consistentLast14,
            consistencyPercent14 = consistencyPercent14,
            isCheckedInToday = todayMinutes > 0,
            missedYesterday = missedYesterday,
            recent28Days = recent28,
        )
    }
}
