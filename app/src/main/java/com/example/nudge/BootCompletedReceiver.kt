package com.example.nudge

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.CadenceApplication
import com.example.data.local.PreferencesRepository
import com.example.time.MidnightScheduler
import com.example.widget.WidgetUpdateDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        val app = context.applicationContext as? CadenceApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PreferencesRepository(context).getPreferencesOnce()
                if (prefs.nudgesEnabled) {
                    NudgeScheduler.scheduleDailyNudge(context, prefs.nudgeHour, prefs.nudgeMinute)
                }
                app?.pomodoroManager?.restoreAlarmAfterBoot()
                MidnightScheduler.scheduleNextMidnight(context)
                WidgetUpdateDispatcher.refreshAllWidgets(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
