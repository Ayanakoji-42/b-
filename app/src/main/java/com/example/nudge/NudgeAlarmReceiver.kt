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
                val loggedSeconds = dao.getFocusedSecondsForDateOnce(DateKeyHelper.todayKey())
                val loggedMinutes = loggedSeconds / 60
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
                        "Quick focus check-in"
                    } else {
                        "Keep your momentum going"
                    }
                    val message = buildString {
                        if (loggedMinutes == 0) {
                            append("No focus sessions recorded yet today. A single Pomodoro block on ${prefs.focusPriorityArea} keeps your streak active.")
                        } else {
                            append("You've recorded ${loggedMinutes}m of focus today (${remaining}m left to reach your ${prefs.dailyGoalMinutes}m target).")
                        }
                        if (distractionMins >= 30) {
                            append(" ${distractionMins}m went to distraction-tagged apps today.")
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
