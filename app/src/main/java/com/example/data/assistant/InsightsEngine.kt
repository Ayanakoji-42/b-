package com.example.data.assistant

import com.example.data.local.FocusSessionEntity
import com.example.data.local.FocusSessionStatus
import com.example.data.repository.ConsistencyAnalyticsSnapshot
import com.example.data.repository.ConsistencyMetrics
import com.example.data.repository.DateKeyHelper
import com.example.data.usage.AppUsageItem
import com.example.data.usage.PhoneUsageSummary
import com.example.data.usage.TimeOfDayWindow
import com.example.data.usage.UsageBucket

enum class InsightKind(val badgeLabel: String) {
    MEASURED("Measured"),
    INFERRED("Observed Pattern"),
}

data class DailyObservation(
    val text: String,
    val kind: InsightKind,
)

data class DailyProductivityReport(
    val totalFocusedMinutes: Int,
    val totalFocusedSeconds: Int,
    val dailyTargetMinutes: Int,
    val goalCompletionPercent: Int,
    val completedSessionsCount: Int,
    val interruptedSessionsCount: Int,
    val phoneScreenTimeMillis: Long?,
    val topUsedApps: List<AppUsageItem>,
    val observations: List<DailyObservation>,
    val insufficientDataNote: String?,
)

data class SmartRecommendation(
    val title: String,
    val detail: String,
    val evidenceKind: InsightKind,
    val basisLabel: String,
)

class InsightsEngine {

    fun buildDailyReport(
        sessions: List<FocusSessionEntity>,
        metrics: ConsistencyMetrics,
        usage: PhoneUsageSummary,
    ): DailyProductivityReport {
        val todayKey = metrics.todayKey
        val yesterdayKey = DateKeyHelper.keyForDaysAgo(1)
        val todaySessions = sessions.filter { it.dateKey == todayKey }
        val completedCount = todaySessions.count { it.status == FocusSessionStatus.COMPLETED }
        val interruptedCount = todaySessions.count { it.status == FocusSessionStatus.INTERRUPTED }

        val pct = if (metrics.dailyGoalMinutes > 0) {
            ((metrics.todayMinutes.toFloat() / metrics.dailyGoalMinutes.toFloat()) * 100f)
                .toInt()
                .coerceIn(0, 999)
        } else {
            0
        }

        val observations = mutableListOf<DailyObservation>()

        // 1. Compare today against yesterday or 14-day average (when prior history exists)
        val yesterdayMinutes = sessions.filter { it.dateKey == yesterdayKey }
            .sumOf { it.actualFocusedSeconds } / 60
        val activePast14 = metrics.recent14Days.dropLast(1).filter { it.minutes > 0 }

        if (todaySessions.isNotEmpty() && yesterdayMinutes > 0) {
            val diff = metrics.todayMinutes - yesterdayMinutes
            if (diff >= 10) {
                observations.add(
                    DailyObservation(
                        text = "You completed ${diff}m more focus time than yesterday (${yesterdayMinutes}m).",
                        kind = InsightKind.MEASURED,
                    ),
                )
            } else if (diff <= -15) {
                observations.add(
                    DailyObservation(
                        text = "Your focus time (${metrics.todayMinutes}m) is ${-diff}m lower than yesterday (${yesterdayMinutes}m).",
                        kind = InsightKind.MEASURED,
                    ),
                )
            }
        } else if (todaySessions.isNotEmpty() && activePast14.size >= 3) {
            val recentAvg = activePast14.sumOf { it.minutes } / activePast14.size
            if (metrics.todayMinutes + 15 <= recentAvg) {
                observations.add(
                    DailyObservation(
                        text = "Your focus time today is lower than your recent active-day average (${recentAvg}m).",
                        kind = InsightKind.MEASURED,
                    ),
                )
            } else if (metrics.todayMinutes >= recentAvg + 15) {
                observations.add(
                    DailyObservation(
                        text = "Today's focus exceeds your recent active-day average of ${recentAvg}m.",
                        kind = InsightKind.MEASURED,
                    ),
                )
            }
        }

        // 2. Longest session time-of-day or evening/peak phone usage (max 2 observations total)
        if (observations.size < 2 && todaySessions.size >= 2) {
            val longestToday = todaySessions.maxByOrNull { it.actualFocusedSeconds }
            if (longestToday != null && longestToday.actualFocusedSeconds >= 600) {
                val window = TimeOfDayWindow.fromHour(DateKeyHelper.hourOfDay(longestToday.startTimestampMillis))
                observations.add(
                    DailyObservation(
                        text = "Your longest focus session today (${DateKeyHelper.formatSecondsReadable(longestToday.actualFocusedSeconds)}) happened in the ${window.label.lowercase()}.",
                        kind = InsightKind.MEASURED,
                    ),
                )
            }
        }

        if (observations.size < 2 && usage.hasPermission && usage.peakWindowToday != null) {
            val peakBucket = usage.timeOfDayToday.firstOrNull { it.window == usage.peakWindowToday }
            val peakMins = ((peakBucket?.todayMillis ?: 0L) / 60_000L).toInt()
            if (peakMins >= 25) {
                val distractionMins = (usage.distractionMillis / 60_000L).toInt()
                val text = if (distractionMins >= 30 && usage.peakWindowToday == TimeOfDayWindow.EVENING) {
                    "Phone usage peaked in the evening (${peakMins}m), with ${distractionMins}m across distraction-tagged apps."
                } else {
                    "Highest phone activity today occurred during ${usage.peakWindowToday.label.lowercase()} (${peakMins}m)."
                }
                observations.add(
                    DailyObservation(
                        text = text,
                        kind = InsightKind.MEASURED,
                    ),
                )
            }
        }

        val insufficientNote = if (observations.isEmpty()) {
            when {
                todaySessions.isEmpty() && sessions.isEmpty() ->
                    "No focus sessions recorded yet. Complete a Pomodoro session to generate measured daily observations."
                todaySessions.isEmpty() ->
                    "No focus recorded today yet. Your first session will populate today's measured observations."
                else ->
                    "More multi-day session history is needed before meaningful daily comparisons can be shown."
            }
        } else {
            null
        }

        return DailyProductivityReport(
            totalFocusedMinutes = metrics.todayMinutes,
            totalFocusedSeconds = metrics.todaySeconds,
            dailyTargetMinutes = metrics.dailyGoalMinutes,
            goalCompletionPercent = pct,
            completedSessionsCount = completedCount,
            interruptedSessionsCount = interruptedCount,
            phoneScreenTimeMillis = if (usage.hasPermission) usage.totalScreenMillis else null,
            topUsedApps = if (usage.hasPermission) usage.topApps.take(3) else emptyList(),
            observations = observations.take(2),
            insufficientDataNote = insufficientNote,
        )
    }

    fun buildSmartRecommendations(
        sessions: List<FocusSessionEntity>,
        analytics: ConsistencyAnalyticsSnapshot,
    ): List<SmartRecommendation> {
        if (sessions.size < 4) return emptyList()

        val recommendations = mutableListOf<SmartRecommendation>()

        // 1. Equivalent-period improvement or decline
        val comp = analytics.comparison
        if (comp != null && comp.isSufficientData) {
            if (comp.deltaPercent >= 12) {
                recommendations.add(
                    SmartRecommendation(
                        title = "Focus volume is trending upward",
                        detail = "Your ${comp.currentLabel} total (${DateKeyHelper.formatMinutesCompact(comp.currentMinutes)}) improved by ${comp.deltaPercent}% over ${comp.previousLabel}.",
                        evidenceKind = InsightKind.MEASURED,
                        basisLabel = "${comp.currentLabel} vs. ${comp.previousLabel}",
                    ),
                )
            } else if (comp.deltaPercent <= -15) {
                recommendations.add(
                    SmartRecommendation(
                        title = "Recent focus volume declined",
                        detail = "${comp.currentLabel} focus (${DateKeyHelper.formatMinutesCompact(comp.currentMinutes)}) is ${-comp.deltaPercent}% lower than ${comp.previousLabel}. Lowering your next session preset to 25m can restore daily rhythm.",
                        evidenceKind = InsightKind.INFERRED,
                        basisLabel = "${comp.currentLabel} vs. ${comp.previousLabel}",
                    ),
                )
            }
        }

        // 2. Strongest time-of-day window across recorded sessions (requires >= 5 non-legacy timestamped sessions)
        val timedSessions = sessions.filter { it.actualFocusedSeconds >= 300 }
        if (timedSessions.size >= 5) {
            val byWindow = timedSessions.groupBy {
                TimeOfDayWindow.fromHour(DateKeyHelper.hourOfDay(it.startTimestampMillis))
            }.filterValues { it.size >= 2 }

            if (byWindow.size >= 2) {
                val bestWindowEntry = byWindow.maxByOrNull { (_, list) ->
                    list.map { it.actualFocusedSeconds }.average()
                }
                val otherAvg = byWindow.filterKeys { it != bestWindowEntry?.key }
                    .values.flatten()
                    .map { it.actualFocusedSeconds }
                    .average()
                if (bestWindowEntry != null && otherAvg > 0.0) {
                    val bestAvgMins = (bestWindowEntry.value.map { it.actualFocusedSeconds }.average() / 60.0).toInt()
                    val otherAvgMins = (otherAvg / 60.0).toInt()
                    if (bestAvgMins >= otherAvgMins + 5) {
                        val windowLabel = bestWindowEntry.key.label.lowercase()
                        recommendations.add(
                            SmartRecommendation(
                                title = "Schedule demanding work in the $windowLabel",
                                detail = "Your $windowLabel sessions average ${bestAvgMins}m compared to ${otherAvgMins}m in other periods (${bestWindowEntry.value.size} sessions recorded).",
                                evidenceKind = InsightKind.INFERRED,
                                basisLabel = "${timedSessions.size} recorded sessions",
                            ),
                        )
                    }
                }
            }
        }

        // 3. Completion rate check if interruptions are common
        if (recommendations.size < 3 && timedSessions.size >= 6) {
            val recent10 = timedSessions.take(10)
            val interrupted = recent10.count { it.status == FocusSessionStatus.INTERRUPTED }
            if (interrupted >= (recent10.size * 0.5f).toInt()) {
                val avgInterruptedMins = recent10
                    .filter { it.status == FocusSessionStatus.INTERRUPTED }
                    .map { it.actualFocusedSeconds / 60 }
                    .average()
                    .toInt()
                    .coerceAtLeast(15)
                recommendations.add(
                    SmartRecommendation(
                        title = "Shorten planned blocks to match your natural span",
                        detail = "$interrupted of your last ${recent10.size} sessions ended early (averaging ${avgInterruptedMins}m). Try starting with a ${avgInterruptedMins.coerceAtMost(30)}m Pomodoro preset.",
                        evidenceKind = InsightKind.INFERRED,
                        basisLabel = "Last ${recent10.size} sessions",
                    ),
                )
            }
        }

        return recommendations.take(3)
    }
}
