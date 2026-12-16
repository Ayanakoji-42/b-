package com.example.nudge

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.CadenceDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.repository.DateKeyHelper
import com.example.data.usage.PhoneUsageTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NudgeAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PreferencesRepository(context).getPreferencesOnce()
                if (!prefs.nudgesEnabled) return@launch

                val dao = CadenceDatabase.getInstance(context).cadenceDao()
                val todayCheckIn = dao.getCheckInOnce(DateKeyHelper.todayKey())
                val loggedMinutes = todayCheckIn?.productiveMinutes ?: 0
                val threshold = (prefs.dailyGoalMinutes * 0.5f).toInt().coerceAtLeast(15)

                if (loggedMinutes < threshold) {
                    val remaining = (prefs.dailyGoalMinutes - loggedMinutes).coerceAtLeast(15)
                    val usageTracker = PhoneUsageTracker(context)
                    val usage = if (usageTracker.hasUsageAccessPermission()) {
                        usageTracker.queryTodayUsage(emptyMap())
                    } else {
                        null
                    }
                    val distractionMins = ((usage?.distractionMillis ?: 0L) / 60_000L).toInt()

                    val title = if (loggedMinutes == 0) {
                        "Quick consistency check-in"
                    } else {
                        "Keep your momentum going"
                    }
                    val message = buildString {
                        if (loggedMinutes == 0) {
                            append("You haven't logged productive work today. Even 15–20 min on ${prefs.focusPriorityArea} keeps your streak alive.")
                        } else {
                            append("You've logged ${loggedMinutes}m today (${remaining}m left to hit your ${prefs.dailyGoalMinutes}m goal).")
                        }
                        if (distractionMins >= 30) {
                            append(" Notice: ${distractionMins}m went to distraction apps today — a quick reset now will pay off.")
                        }
                    }

                    NudgeScheduler.postNudgeNotification(context, title, message)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
