package com.example.data.repository

import com.example.data.local.FocusSessionEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

enum class AnalyticsPeriod(val shortLabel: String, val fullLabel: String) {
    DAYS_14("14D", "14 Days"),
    DAYS_30("30D", "30 Days"),
    MONTHS_3("3M", "3 Months"),
    MONTHS_6("6M", "6 Months"),
    YEAR_1("1Y", "1 Year"),
    ALL_TIME("All", "All Time"),
}

data class ConsistencyChartPoint(
    val id: String,
    val axisLabel: String,
    val detailDateLabel: String,
    val minutes: Int,
    val sessionsCount: Int,
    val isBeforeRecordedHistory: Boolean,
)

data class PeriodComparison(
    val title: String,
    val currentLabel: String,
    val previousLabel: String,
    val currentMinutes: Int,
    val previousMinutes: Int,
    val deltaPercent: Int,
    val isSufficientData: Boolean,
    val note: String,
)

data class ConsistencyAnalyticsSnapshot(
    val period: AnalyticsPeriod,
    val periodOffset: Int,
    val periodTitle: String,
    val canGoBack: Boolean,
    val canGoForward: Boolean,
    val aggregationDescription: String,
    val chartPoints: List<ConsistencyChartPoint>,
    val totalFocusedSeconds: Int,
    val averageDailyMinutes: Int,
    val averageWeeklyMinutes: Int,
    val bestDayLabel: String?,
    val bestDayMinutes: Int,
    val mostProductiveMonthLabel: String?,
    val mostProductiveMonthMinutes: Int,
    val daysWithRecordedFocus: Int,
    val currentStreakDays: Int,
    val longestStreakDays: Int,
    val streakRuleText: String,
    val comparison: PeriodComparison?,
    val hasAnyHistory: Boolean,
)

class ConsistencyAnalyticsCalculator {

    fun calculate(
        sessions: List<FocusSessionEntity>,
        goalMinutes: Int,
        currentStreakDays: Int,
        longestStreakDays: Int,
        period: AnalyticsPeriod,
        periodOffset: Int,
    ): ConsistencyAnalyticsSnapshot {
        val safeOffset = periodOffset.coerceAtMost(0)
        val earliestDateKey = sessions.minOfOrNull { it.dateKey }
        val secondsByDate = sessions.groupBy { it.dateKey }
            .mapValues { (_, list) -> list.sumOf { it.actualFocusedSeconds } }
        val countByDate = sessions.groupBy { it.dateKey }
            .mapValues { (_, list) -> list.size }

        val thresholdMinutes = (goalMinutes * 0.5f).toInt().coerceAtLeast(15)
        val streakRule = "Consistent day = at least ${thresholdMinutes}m of recorded focus (50% of daily goal, min 15m)."

        val allSeconds = sessions.sumOf { it.actualFocusedSeconds }
        val bestDayEntry = secondsByDate.maxByOrNull { it.value }
        val bestDayMinutes = (bestDayEntry?.value ?: 0) / 60
        val bestDayLabel = bestDayEntry?.key?.let { DateKeyHelper.formatReadableDate(it) }

        val secondsByMonth = sessions.groupBy { it.dateKey.take(7) }
            .mapValues { (_, list) -> list.sumOf { it.actualFocusedSeconds } }
        val bestMonthEntry = secondsByMonth.maxByOrNull { it.value }
        val bestMonthMinutes = (bestMonthEntry?.value ?: 0) / 60
        val bestMonthLabel = bestMonthEntry?.key?.let { DateKeyHelper.formatMonthKeyReadable(it) }

        val daysWithFocus = secondsByDate.count { it.value >= 60 }
        val spanDays = if (earliestDateKey != null) {
            (DateKeyHelper.daysBetween(earliestDateKey, DateKeyHelper.todayKey()) + 1).coerceAtLeast(1)
        } else {
            0
        }
        val globalAvgDaily = if (spanDays > 0) (allSeconds / 60) / spanDays else 0
        val globalAvgWeekly = if (spanDays >= 7) {
            ((allSeconds / 60) / (spanDays / 7f)).roundToInt()
        } else {
            allSeconds / 60
        }

        val buildResult = when (period) {
            AnalyticsPeriod.DAYS_14 -> buildDailyWindow(
                windowDays = 14,
                offset = safeOffset,
                secondsByDate = secondsByDate,
                countByDate = countByDate,
                earliestDateKey = earliestDateKey,
            )
            AnalyticsPeriod.DAYS_30 -> buildDailyWindow(
                windowDays = 30,
                offset = safeOffset,
                secondsByDate = secondsByDate,
                countByDate = countByDate,
                earliestDateKey = earliestDateKey,
            )
            AnalyticsPeriod.MONTHS_3 -> buildWeeklyWindow(
                weeks = 13,
                offset = safeOffset,
                secondsByDate = secondsByDate,
                countByDate = countByDate,
                earliestDateKey = earliestDateKey,
                titlePrefix = "3-Month Window",
            )
            AnalyticsPeriod.MONTHS_6 -> buildWeeklyWindow(
                weeks = 26,
                offset = safeOffset,
                secondsByDate = secondsByDate,
                countByDate = countByDate,
                earliestDateKey = earliestDateKey,
                titlePrefix = "6-Month Window",
            )
            AnalyticsPeriod.YEAR_1 -> buildMonthlyWindow(
                months = 12,
                offset = safeOffset,
                secondsByMonth = secondsByMonth,
                sessions = sessions,
                earliestDateKey = earliestDateKey,
            )
            AnalyticsPeriod.ALL_TIME -> buildAllTimeWindow(
                secondsByMonth = secondsByMonth,
                sessions = sessions,
                earliestDateKey = earliestDateKey,
            )
        }

        val periodSeconds = buildResult.periodSeconds
        val periodAvgDaily = if (buildResult.activeOrSpannedDays > 0) {
            (periodSeconds / 60) / buildResult.activeOrSpannedDays
        } else {
            globalAvgDaily
        }
        val periodAvgWeekly = if (buildResult.activeOrSpannedDays >= 7) {
            ((periodSeconds / 60) / (buildResult.activeOrSpannedDays / 7f)).roundToInt()
        } else {
            globalAvgWeekly
        }

        val comparison = buildEquivalentComparison(
            period = period,
            offset = safeOffset,
            secondsByDate = secondsByDate,
            secondsByMonth = secondsByMonth,
            earliestDateKey = earliestDateKey,
        )

        val canGoBack = earliestDateKey != null && buildResult.windowStartKey > earliestDateKey

        return ConsistencyAnalyticsSnapshot(
            period = period,
            periodOffset = safeOffset,
            periodTitle = buildResult.title,
            canGoBack = canGoBack,
            canGoForward = safeOffset < 0,
            aggregationDescription = buildResult.aggregationDesc,
            chartPoints = buildResult.points,
            totalFocusedSeconds = if (period == AnalyticsPeriod.ALL_TIME) allSeconds else periodSeconds,
            averageDailyMinutes = if (period == AnalyticsPeriod.ALL_TIME) globalAvgDaily else periodAvgDaily,
            averageWeeklyMinutes = if (period == AnalyticsPeriod.ALL_TIME) globalAvgWeekly else periodAvgWeekly,
            bestDayLabel = bestDayLabel,
            bestDayMinutes = bestDayMinutes,
            mostProductiveMonthLabel = bestMonthLabel,
            mostProductiveMonthMinutes = bestMonthMinutes,
            daysWithRecordedFocus = daysWithFocus,
            currentStreakDays = currentStreakDays,
            longestStreakDays = longestStreakDays,
            streakRuleText = streakRule,
            comparison = comparison,
            hasAnyHistory = sessions.isNotEmpty(),
        )
    }

    private data class WindowBuildResult(
        val title: String,
        val aggregationDesc: String,
        val points: List<ConsistencyChartPoint>,
        val periodSeconds: Int,
        val activeOrSpannedDays: Int,
        val windowStartKey: String,
    )

    private fun buildDailyWindow(
        windowDays: Int,
        offset: Int,
        secondsByDate: Map<String, Int>,
        countByDate: Map<String, Int>,
        earliestDateKey: String?,
    ): WindowBuildResult {
        val endDaysAgo = (-offset) * windowDays
        val startDaysAgo = endDaysAgo + windowDays - 1
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val axisFmt = SimpleDateFormat("d", Locale.getDefault())

        val points = mutableListOf<ConsistencyChartPoint>()
        var totalSeconds = 0
        var spannedDays = 0
        var firstKey = ""
        var lastKey = ""

        for (daysAgo in startDaysAgo downTo endDaysAgo) {
            val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -daysAgo) }
            val key = keyFmt.format(cal.time)
            if (firstKey.isEmpty()) firstKey = key
            lastKey = key
            val secs = secondsByDate[key] ?: 0
            totalSeconds += secs
            val beforeHistory = earliestDateKey == null || key < earliestDateKey
            if (!beforeHistory) spannedDays++
            points.add(
                ConsistencyChartPoint(
                    id = key,
                    axisLabel = axisFmt.format(cal.time),
                    detailDateLabel = DateKeyHelper.formatReadableDate(key),
                    minutes = secs / 60,
                    sessionsCount = countByDate[key] ?: 0,
                    isBeforeRecordedHistory = beforeHistory,
                ),
            )
        }

        val title = "${DateKeyHelper.formatShortDate(firstKey)} – ${DateKeyHelper.formatShortDate(lastKey)}"
        return WindowBuildResult(
            title = title,
            aggregationDesc = "Daily productive minutes",
            points = points,
            periodSeconds = totalSeconds,
            activeOrSpannedDays = spannedDays.coerceAtLeast(if (totalSeconds > 0) 1 else 0),
            windowStartKey = firstKey,
        )
    }

    private fun buildWeeklyWindow(
        weeks: Int,
        offset: Int,
        secondsByDate: Map<String, Int>,
        countByDate: Map<String, Int>,
        earliestDateKey: String?,
        titlePrefix: String,
    ): WindowBuildResult {
        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val axisFmt = SimpleDateFormat("MMM d", Locale.getDefault())
        val endCal = Calendar.getInstance().apply {
            add(Calendar.WEEK_OF_YEAR, offset * weeks)
        }
        val points = mutableListOf<ConsistencyChartPoint>()
        var totalSeconds = 0
        var spannedDays = 0
        var firstKey = ""
        var lastKey = ""

        for (w in (weeks - 1) downTo 0) {
            val weekEnd = (endCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -w * 7) }
            val weekStart = (weekEnd.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -6) }
            val startKey = keyFmt.format(weekStart.time)
            val endKey = keyFmt.format(weekEnd.time)
            if (firstKey.isEmpty()) firstKey = startKey
            lastKey = endKey

            var weekSecs = 0
            var weekCount = 0
            val iter = weekStart.clone() as Calendar
            for (d in 0..6) {
                val k = keyFmt.format(iter.time)
                weekSecs += secondsByDate[k] ?: 0
                weekCount += countByDate[k] ?: 0
                if (earliestDateKey != null && k >= earliestDateKey) spannedDays++
                iter.add(Calendar.DAY_OF_YEAR, 1)
            }
            totalSeconds += weekSecs
            val beforeHistory = earliestDateKey == null || endKey < earliestDateKey
            points.add(
                ConsistencyChartPoint(
                    id = "${startKey}_$endKey",
                    axisLabel = axisFmt.format(weekStart.time),
                    detailDateLabel = "${DateKeyHelper.formatShortDate(startKey)} – ${DateKeyHelper.formatShortDate(endKey)}",
                    minutes = weekSecs / 60,
                    sessionsCount = weekCount,
                    isBeforeRecordedHistory = beforeHistory,
                ),
            )
        }

        val title = "$titlePrefix (${DateKeyHelper.formatShortDate(firstKey)} – ${DateKeyHelper.formatShortDate(lastKey)})"
        return WindowBuildResult(
            title = title,
            aggregationDesc = "Weekly productive minutes",
            points = points,
            periodSeconds = totalSeconds,
            activeOrSpannedDays = spannedDays,
            windowStartKey = firstKey,
        )
    }

    private fun buildMonthlyWindow(
        months: Int,
        offset: Int,
        secondsByMonth: Map<String, Int>,
        sessions: List<FocusSessionEntity>,
        earliestDateKey: String?,
    ): WindowBuildResult {
        val monthFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val axisFmt = SimpleDateFormat("MMM", Locale.getDefault())
        val baseCal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.YEAR, offset)
        }
        val countByMonth = sessions.groupBy { it.dateKey.take(7) }.mapValues { it.value.size }
        val earliestMonth = earliestDateKey?.take(7)
        val points = mutableListOf<ConsistencyChartPoint>()
        var totalSeconds = 0
        var firstKey = ""
        var firstMonth = ""
        var lastMonth = ""

        for (m in (months - 1) downTo 0) {
            val cal = (baseCal.clone() as Calendar).apply { add(Calendar.MONTH, -m) }
            val monthKey = monthFmt.format(cal.time)
            if (firstKey.isEmpty()) {
                firstKey = "$monthKey-01"
                firstMonth = DateKeyHelper.formatMonthKeyReadable(monthKey)
            }
            lastMonth = DateKeyHelper.formatMonthKeyReadable(monthKey)

            val secs = secondsByMonth[monthKey] ?: 0
            totalSeconds += secs
            val beforeHistory = earliestMonth == null || monthKey < earliestMonth
            points.add(
                ConsistencyChartPoint(
                    id = monthKey,
                    axisLabel = axisFmt.format(cal.time),
                    detailDateLabel = DateKeyHelper.formatMonthKeyReadable(monthKey),
                    minutes = secs / 60,
                    sessionsCount = countByMonth[monthKey] ?: 0,
                    isBeforeRecordedHistory = beforeHistory,
                ),
            )
        }

        val spannedDays = if (earliestDateKey != null) {
            val start = maxOf(firstKey, earliestDateKey)
            val today = DateKeyHelper.todayKey()
            (DateKeyHelper.daysBetween(start, today) + 1).coerceIn(1, 366)
        } else {
            0
        }

        return WindowBuildResult(
            title = "$firstMonth – $lastMonth",
            aggregationDesc = "Monthly productive minutes",
            points = points,
            periodSeconds = totalSeconds,
            activeOrSpannedDays = spannedDays,
            windowStartKey = firstKey,
        )
    }

    private fun buildAllTimeWindow(
        secondsByMonth: Map<String, Int>,
        sessions: List<FocusSessionEntity>,
        earliestDateKey: String?,
    ): WindowBuildResult {
        if (earliestDateKey == null) {
            return WindowBuildResult(
                title = "All Recorded History",
                aggregationDesc = "Monthly productive totals",
                points = emptyList(),
                periodSeconds = 0,
                activeOrSpannedDays = 0,
                windowStartKey = DateKeyHelper.todayKey(),
            )
        }

        val monthFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val axisFmt = SimpleDateFormat("MMM yy", Locale.getDefault())
        val startCal = DateKeyHelper.parseDateToCalendar(earliestDateKey)?.apply {
            set(Calendar.DAY_OF_MONTH, 1)
        } ?: Calendar.getInstance()
        val endMonthKey = monthFmt.format(Calendar.getInstance().time)
        val countByMonth = sessions.groupBy { it.dateKey.take(7) }.mapValues { it.value.size }

        val points = mutableListOf<ConsistencyChartPoint>()
        var totalSeconds = 0
        val iter = startCal.clone() as Calendar
        var guard = 0
        while (guard < 120) {
            val monthKey = monthFmt.format(iter.time)
            val secs = secondsByMonth[monthKey] ?: 0
            totalSeconds += secs
            points.add(
                ConsistencyChartPoint(
                    id = monthKey,
                    axisLabel = axisFmt.format(iter.time),
                    detailDateLabel = DateKeyHelper.formatMonthKeyReadable(monthKey),
                    minutes = secs / 60,
                    sessionsCount = countByMonth[monthKey] ?: 0,
                    isBeforeRecordedHistory = false,
                ),
            )
            if (monthKey >= endMonthKey) break
            iter.add(Calendar.MONTH, 1)
            guard++
        }

        return WindowBuildResult(
            title = "All Time (Since ${DateKeyHelper.formatShortDate(earliestDateKey)})",
            aggregationDesc = "Monthly long-term focus totals",
            points = points,
            periodSeconds = totalSeconds,
            activeOrSpannedDays = DateKeyHelper.daysBetween(earliestDateKey, DateKeyHelper.todayKey()) + 1,
            windowStartKey = earliestDateKey,
        )
    }

    private fun buildEquivalentComparison(
        period: AnalyticsPeriod,
        offset: Int,
        secondsByDate: Map<String, Int>,
        secondsByMonth: Map<String, Int>,
        earliestDateKey: String?,
    ): PeriodComparison? {
        if (earliestDateKey == null || offset != 0) return null
        return when (period) {
            AnalyticsPeriod.DAYS_14 -> compareDayWindows(14, secondsByDate, earliestDateKey, "14-Day Comparison", "Last 14d", "Prior 14d")
            AnalyticsPeriod.DAYS_30 -> compareDayWindows(30, secondsByDate, earliestDateKey, "30-Day Comparison", "Last 30d", "Prior 30d")
            AnalyticsPeriod.MONTHS_3, AnalyticsPeriod.MONTHS_6 -> compareDayWindows(30, secondsByDate, earliestDateKey, "30-Day Rolling Comparison", "Last 30d", "Prior 30d")
            AnalyticsPeriod.YEAR_1, AnalyticsPeriod.ALL_TIME -> compareCompleteMonths(secondsByMonth, earliestDateKey)
        }
    }

    private fun compareDayWindows(
        days: Int,
        secondsByDate: Map<String, Int>,
        earliestDateKey: String,
        title: String,
        currentLabel: String,
        previousLabel: String,
    ): PeriodComparison {
        val currentKeys = (days - 1 downTo 0).map { DateKeyHelper.keyForDaysAgo(it) }
        val prevKeys = ((days * 2) - 1 downTo days).map { DateKeyHelper.keyForDaysAgo(it) }
        val currentMins = currentKeys.sumOf { secondsByDate[it] ?: 0 } / 60
        val prevMins = prevKeys.sumOf { secondsByDate[it] ?: 0 } / 60

        val prevStartKey = prevKeys.first()
        val hasEquivalentPreviousHistory = earliestDateKey <= prevStartKey && prevMins > 0
        if (!hasEquivalentPreviousHistory) {
            return PeriodComparison(
                title = title,
                currentLabel = currentLabel,
                previousLabel = previousLabel,
                currentMinutes = currentMins,
                previousMinutes = prevMins,
                deltaPercent = 0,
                isSufficientData = false,
                note = "Requires at least ${days * 2} days of history to compare two complete ${days}-day periods fairly.",
            )
        }

        val deltaPct = (((currentMins - prevMins).toFloat() / prevMins.toFloat()) * 100f).roundToInt()
        return PeriodComparison(
            title = title,
            currentLabel = currentLabel,
            previousLabel = previousLabel,
            currentMinutes = currentMins,
            previousMinutes = prevMins,
            deltaPercent = deltaPct,
            isSufficientData = true,
            note = when {
                deltaPct > 0 -> "Up ${deltaPct}% across an equivalent ${days}-day span."
                deltaPct < 0 -> "Down ${-deltaPct}% across an equivalent ${days}-day span."
                else -> "Consistent with the previous ${days}-day span."
            },
        )
    }

    private fun compareCompleteMonths(
        secondsByMonth: Map<String, Int>,
        earliestDateKey: String,
    ): PeriodComparison {
        val monthFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val lastCompleteCal = Calendar.getInstance().apply { add(Calendar.MONTH, -1) }
        val priorCompleteCal = Calendar.getInstance().apply { add(Calendar.MONTH, -2) }
        val lastMonthKey = monthFmt.format(lastCompleteCal.time)
        val priorMonthKey = monthFmt.format(priorCompleteCal.time)

        val lastMins = (secondsByMonth[lastMonthKey] ?: 0) / 60
        val priorMins = (secondsByMonth[priorMonthKey] ?: 0) / 60
        val earliestMonth = earliestDateKey.take(7)

        val sufficient = earliestMonth <= priorMonthKey && priorMins > 0
        val deltaPct = if (sufficient) {
            (((lastMins - priorMins).toFloat() / priorMins.toFloat()) * 100f).roundToInt()
        } else {
            0
        }

        return PeriodComparison(
            title = "Complete Month Comparison",
            currentLabel = DateKeyHelper.formatMonthKeyReadable(lastMonthKey),
            previousLabel = DateKeyHelper.formatMonthKeyReadable(priorMonthKey),
            currentMinutes = lastMins,
            previousMinutes = priorMins,
            deltaPercent = deltaPct,
            isSufficientData = sufficient,
            note = if (sufficient) {
                "Comparing two complete calendar months (incomplete current month excluded)."
            } else {
                "Incomplete current month is excluded; two complete prior months of records are needed for a fair comparison."
            },
        )
    }
}
