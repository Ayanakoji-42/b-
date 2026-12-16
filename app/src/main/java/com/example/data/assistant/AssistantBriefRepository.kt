package com.example.data.assistant

import com.example.data.repository.ConsistencyMetrics
import com.example.data.usage.PhoneUsageSummary
import com.example.data.usage.UsageBucket

data class AssistantBrief(
    val headline: String,
    val whereTimeIsGoing: String,
    val whereToFocusMost: String,
    val gentleNudge: String,
    val isSamplePlaceholder: Boolean = true,
)

interface AssistantBriefRepository {
    suspend fun buildDailyBrief(
        metrics: ConsistencyMetrics,
        usage: PhoneUsageSummary,
        focusPriority: String,
    ): AssistantBrief
}

class PlaceholderAssistantBriefRepository : AssistantBriefRepository {
    override suspend fun buildDailyBrief(
        metrics: ConsistencyMetrics,
        usage: PhoneUsageSummary,
        focusPriority: String,
    ): AssistantBrief {
        val goal = metrics.dailyGoalMinutes
        val logged = metrics.todayMinutes
        val remaining = (goal - logged).coerceAtLeast(0)

        val totalPhoneMins = (usage.totalScreenMillis / 60_000L).toInt()
        val distractionMins = (usage.distractionMillis / 60_000L).toInt()
        val productivePhoneMins = (usage.productiveMillis / 60_000L).toInt()
        val topDistraction = usage.topApps.firstOrNull { it.bucket == UsageBucket.DISTRACTION }
        val topProductive = usage.topApps.firstOrNull { it.bucket == UsageBucket.PRODUCTIVE }

        val headline = when {
            logged >= goal -> "[Sample Brief] Target met — strong consistency today"
            metrics.currentStreakDays >= 3 -> "[Sample Brief] ${metrics.currentStreakDays}-day streak in motion"
            metrics.missedYesterday -> "[Sample Brief] Fresh reset day — start small"
            else -> "[Sample Brief] Ready for today's steady check-in"
        }

        val whereTimeIsGoing = if (!usage.hasPermission) {
            "Phone-wide usage access isn't enabled yet. Turn on Usage Access in the Phone Time tab so your assistant can detect where your screen minutes go."
        } else if (totalPhoneMins == 0) {
            "Minimal phone activity detected so far today. Your logged deep work sits at ${logged}m against a ${goal}m daily target."
        } else {
            val topAppDesc = topDistraction?.let {
                " Largest pull on your attention: ${it.appName} (${(it.durationMillis / 60_000L).toInt()}m)."
            } ?: topProductive?.let {
                " Most phone time went to ${it.appName} (${(it.durationMillis / 60_000L).toInt()}m)."
            } ?: ""
            "Today's phone footprint: ${formatMins(totalPhoneMins)} total — ${formatMins(productivePhoneMins)} productive vs. ${formatMins(distractionMins)} distraction.$topAppDesc"
        }

        val whereToFocusMost = when {
            remaining == 0 ->
                "You've already hit your ${goal}m goal on $focusPriority. Protect your energy and wrap up cleanly without overworking."
            usage.hasPermission && distractionMins > logged && topDistraction != null ->
                "Prioritize one uninterrupted 25–30 min block on $focusPriority before opening ${topDistraction.appName} again. That single shift closes ${((25f / remaining.coerceAtLeast(25)) * 100).toInt().coerceAtMost(100)}% of your gap."
            else ->
                "Spend your next focused block (${remaining.coerceAtMost(45)}m) directly on $focusPriority. Small daily inputs compound faster than occasional marathon days."
        }

        val gentleNudge = when {
            logged == 0 && metrics.missedYesterday ->
                "Gentle nudge: you missed yesterday's target. Log just 15 minutes right now to rebuild rhythm without pressure."
            logged == 0 ->
                "Gentle nudge: no productive work logged yet today. Start a quick session and check in so your ${metrics.currentStreakDays}-day streak stays intact."
            logged < goal ->
                "You're ${remaining}m away from today's target. One more focused check-in locks in ${metrics.consistencyPercent14}% 14-day consistency."
            else ->
                "Daily check-in complete (${logged}m). Keep tomorrow friction-free by noting your first step for $focusPriority."
        }

        return AssistantBrief(
            headline = headline,
            whereTimeIsGoing = whereTimeIsGoing,
            whereToFocusMost = whereToFocusMost,
            gentleNudge = gentleNudge,
            isSamplePlaceholder = true,
        )
    }

    private fun formatMins(mins: Int): String {
        val h = mins / 60
        val m = mins % 60
        return if (h > 0) "${h}h ${m}m" else "${m}m"
    }
}
