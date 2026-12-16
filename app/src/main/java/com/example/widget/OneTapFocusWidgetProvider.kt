package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.example.CadenceApplication
import com.example.MainActivity
import com.example.R
import com.example.data.local.ActivePomodoroState
import com.example.data.local.CadenceDatabase
import com.example.data.local.FocusSessionSource
import com.example.data.local.PreferencesRepository
import com.example.data.local.TimerStatus
import com.example.pomodoro.PomodoroManager
import com.example.ui.screens.formatTimerClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class OneTapFocusWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_START_FOCUS) {
            val pendingResult = goAsync()
            val appContext = context.applicationContext
            val widgetId = intent.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID,
            )
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val manager = resolvePomodoroManager(appContext)
                    val prefsRepo = PreferencesRepository(appContext)
                    val durationMins = if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                        prefsRepo.getFocusWidgetDurationMinutes(widgetId)
                    } else {
                        prefsRepo.getPreferencesOnce().defaultWidgetFocusMinutes
                    }
                    val prefs = prefsRepo.getPreferencesOnce()
                    manager.startSession(
                        durationMinutes = durationMins,
                        taskName = prefs.focusPriorityArea,
                        category = "Quick Focus",
                        description = "",
                        source = FocusSessionSource.WIDGET,
                    )
                    WidgetUpdateDispatcher.refreshFocusWidget(appContext)
                } finally {
                    pendingResult.finish()
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val manager = resolvePomodoroManager(appContext)
                val prefsRepo = PreferencesRepository(appContext)
                manager.checkAndFinalizeIfComplete(postNotification = true)
                val active = prefsRepo.getActivePomodoroOnce()

                for (appWidgetId in appWidgetIds) {
                    val defaultMins = prefsRepo.getFocusWidgetDurationMinutes(appWidgetId)
                    val views = buildRemoteViews(
                        context = appContext,
                        appWidgetId = appWidgetId,
                        activeState = active,
                        manager = manager,
                        defaultDurationMinutes = defaultMins,
                    )
                    appWidgetManager.updateAppWidget(appWidgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                PreferencesRepository(appContext).removeWidgetConfigs(appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun resolvePomodoroManager(appContext: Context): PomodoroManager {
        val app = appContext as? CadenceApplication
        return app?.pomodoroManager ?: PomodoroManager(
            context = appContext,
            dao = CadenceDatabase.getInstance(appContext).cadenceDao(),
            prefsRepo = PreferencesRepository(appContext),
        )
    }

    companion object {
        const val ACTION_START_FOCUS = "com.example.action.WIDGET_START_FOCUS"

        fun buildRemoteViews(
            context: Context,
            appWidgetId: Int,
            activeState: ActivePomodoroState,
            manager: PomodoroManager,
            defaultDurationMinutes: Int,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_one_tap_focus)
            val isRunning = activeState.status == TimerStatus.RUNNING && activeState.sessionId != null
            val isPaused = activeState.status == TimerStatus.PAUSED && activeState.sessionId != null

            if (isRunning) {
                val snap = manager.snapshotFor(activeState)
                val baseElapsed = SystemClock.elapsedRealtime() + (snap.remainingSeconds * 1000L)
                views.setImageViewResource(R.id.widget_focus_icon, R.drawable.ic_widget_focus_timer)
                views.setViewVisibility(R.id.widget_focus_chronometer, View.VISIBLE)
                views.setChronometerCountDown(R.id.widget_focus_chronometer, true)
                views.setChronometer(R.id.widget_focus_chronometer, baseElapsed, "%s", true)
                views.setTextViewText(R.id.widget_focus_label, "Focusing")

                views.setOnClickPendingIntent(
                    R.id.widget_focus_circle,
                    openTimerPendingIntent(context),
                )
            } else if (isPaused) {
                val snap = manager.snapshotFor(activeState)
                views.setImageViewResource(R.id.widget_focus_icon, R.drawable.ic_widget_focus_timer)
                views.setViewVisibility(R.id.widget_focus_chronometer, View.GONE)
                views.setTextViewText(
                    R.id.widget_focus_label,
                    "Paused ${formatTimerClock(snap.remainingSeconds)}",
                )
                views.setOnClickPendingIntent(
                    R.id.widget_focus_circle,
                    openTimerPendingIntent(context),
                )
            } else {
                views.setImageViewResource(R.id.widget_focus_icon, R.drawable.ic_widget_focus_play)
                views.setViewVisibility(R.id.widget_focus_chronometer, View.GONE)
                views.setTextViewText(R.id.widget_focus_label, "${defaultDurationMinutes}m Focus")

                val startIntent = Intent(context, OneTapFocusWidgetProvider::class.java).apply {
                    action = ACTION_START_FOCUS
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                }
                val startPending = PendingIntent.getBroadcast(
                    context,
                    5200 + appWidgetId,
                    startIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                views.setOnClickPendingIntent(R.id.widget_focus_circle, startPending)
            }

            return views
        }

        private fun openTimerPendingIntent(context: Context): PendingIntent {
            val openIntent = Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_OPEN_POMODORO, true)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context,
                5299,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
