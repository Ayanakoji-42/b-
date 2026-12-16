package com.example.time

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.widget.WidgetUpdateDispatcher

object MidnightScheduler {
    private const val MIDNIGHT_REQUEST_CODE = 3042

    fun scheduleNextMidnight(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAt = TimeLeftCalculator.nextLocalMidnightMillis()
        val pendingIntent = buildPendingIntent(context)
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAt,
            pendingIntent,
        )
    }

    private fun buildPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MidnightResetReceiver::class.java).apply {
            action = ACTION_MIDNIGHT_ROLLOVER
        }
        return PendingIntent.getBroadcast(
            context,
            MIDNIGHT_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    const val ACTION_MIDNIGHT_ROLLOVER = "com.example.action.MIDNIGHT_ROLLOVER"
}

class MidnightResetReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pendingResult = goAsync()
        try {
            MidnightScheduler.scheduleNextMidnight(context)
            WidgetUpdateDispatcher.refreshAllWidgets(context)
        } finally {
            pendingResult.finish()
        }
    }
}
