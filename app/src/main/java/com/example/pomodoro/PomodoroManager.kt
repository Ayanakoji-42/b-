package com.example.pomodoro

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import com.example.data.local.ActivePomodoroState
import com.example.data.local.CadenceDao
import com.example.data.local.FocusSessionEntity
import com.example.data.local.FocusSessionSource
import com.example.data.local.FocusSessionStatus
import com.example.data.local.PreferencesRepository
import com.example.data.local.TimerStatus
import com.example.data.repository.DateKeyHelper
import com.example.nudge.NudgeScheduler
import com.example.widget.WidgetUpdateDispatcher
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class PomodoroTickSnapshot(
    val activeState: ActivePomodoroState,
    val elapsedSeconds: Int,
    val remainingSeconds: Int,
    val progress: Float,
)

class PomodoroManager(
    private val context: Context,
    private val dao: CadenceDao,
    private val prefsRepo: PreferencesRepository,
) {
    private val mutex = Mutex()

    val activePomodoroFlow: Flow<ActivePomodoroState> = prefsRepo.activePomodoroFlow

    fun computeElapsedSeconds(
        state: ActivePomodoroState,
        nowElapsedRealtimeMs: Long = SystemClock.elapsedRealtime(),
        nowWallMs: Long = System.currentTimeMillis(),
    ): Int {
        if (state.status == TimerStatus.IDLE || state.sessionId == null) return 0
        val extraSeconds = if (state.status == TimerStatus.RUNNING) {
            val deltaMs = if (nowElapsedRealtimeMs >= state.segmentStartElapsedRealtimeMs &&
                state.segmentStartElapsedRealtimeMs > 0L
            ) {
                nowElapsedRealtimeMs - state.segmentStartElapsedRealtimeMs
            } else if (state.segmentStartWallMs > 0L && nowWallMs >= state.segmentStartWallMs) {
                // Fallback if device rebooted while running (elapsedRealtime resets to 0 on reboot)
                nowWallMs - state.segmentStartWallMs
            } else {
                0L
            }
            (deltaMs / 1000L).toInt().coerceAtLeast(0)
        } else {
            0
        }
        return (state.accumulatedFocusedSeconds + extraSeconds).coerceIn(0, state.plannedSeconds)
    }

    fun snapshotFor(
        state: ActivePomodoroState,
        nowElapsedRealtimeMs: Long = SystemClock.elapsedRealtime(),
        nowWallMs: Long = System.currentTimeMillis(),
    ): PomodoroTickSnapshot {
        val elapsed = computeElapsedSeconds(state, nowElapsedRealtimeMs, nowWallMs)
        val remaining = (state.plannedSeconds - elapsed).coerceAtLeast(0)
        val progress = if (state.plannedSeconds > 0) {
            (elapsed.toFloat() / state.plannedSeconds.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        return PomodoroTickSnapshot(
            activeState = state,
            elapsedSeconds = elapsed,
            remainingSeconds = remaining,
            progress = progress,
        )
    }

    suspend fun startSession(
        durationMinutes: Int,
        taskName: String = "",
        category: String = "Deep Work",
        description: String = "",
        source: String = FocusSessionSource.POMODORO,
    ): Boolean = mutex.withLock {
        val current = prefsRepo.getActivePomodoroOnce()
        if (current.status != TimerStatus.IDLE && current.sessionId != null) {
            // Check whether existing session already finished in background before deciding
            val completedExisting = finalizeIfCompleteLocked(current, postNotification = false)
            if (!completedExisting) {
                return@withLock false
            }
        }

        val plannedSeconds = (durationMinutes.coerceIn(1, 240)) * 60
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val newState = ActivePomodoroState(
            sessionId = UUID.randomUUID().toString(),
            status = TimerStatus.RUNNING,
            plannedSeconds = plannedSeconds,
            accumulatedFocusedSeconds = 0,
            segmentStartElapsedRealtimeMs = nowElapsed,
            segmentStartWallMs = nowWall,
            sessionStartWallMs = nowWall,
            taskName = taskName.trim(),
            category = category.trim().ifBlank { "Deep Work" },
            description = description.trim(),
            source = source,
        )
        prefsRepo.saveActivePomodoro(newState)
        scheduleCompletionAlarm(plannedSeconds * 1000L)
        WidgetUpdateDispatcher.refreshAllWidgets(context)
        true
    }

    suspend fun pauseSession(): Boolean = mutex.withLock {
        val current = prefsRepo.getActivePomodoroOnce()
        if (current.status != TimerStatus.RUNNING || current.sessionId == null) return@withLock false

        if (finalizeIfCompleteLocked(current, postNotification = true)) {
            return@withLock false
        }

        val elapsed = computeElapsedSeconds(current)
        val paused = current.copy(
            status = TimerStatus.PAUSED,
            accumulatedFocusedSeconds = elapsed,
            segmentStartElapsedRealtimeMs = 0L,
            segmentStartWallMs = 0L,
        )
        prefsRepo.saveActivePomodoro(paused)
        cancelCompletionAlarm()
        WidgetUpdateDispatcher.refreshFocusWidget(context)
        true
    }

    suspend fun resumeSession(): Boolean = mutex.withLock {
        val current = prefsRepo.getActivePomodoroOnce()
        if (current.status != TimerStatus.PAUSED || current.sessionId == null) return@withLock false

        val remainingSeconds = (current.plannedSeconds - current.accumulatedFocusedSeconds).coerceAtLeast(1)
        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val resumed = current.copy(
            status = TimerStatus.RUNNING,
            segmentStartElapsedRealtimeMs = nowElapsed,
            segmentStartWallMs = nowWall,
        )
        prefsRepo.saveActivePomodoro(resumed)
        scheduleCompletionAlarm(remainingSeconds * 1000L)
        WidgetUpdateDispatcher.refreshFocusWidget(context)
        true
    }

    suspend fun restartSession(): Boolean = mutex.withLock {
        val current = prefsRepo.getActivePomodoroOnce()
        if (current.status == TimerStatus.IDLE || current.sessionId == null) return@withLock false

        val nowWall = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val restarted = current.copy(
            sessionId = UUID.randomUUID().toString(),
            status = TimerStatus.RUNNING,
            accumulatedFocusedSeconds = 0,
            segmentStartElapsedRealtimeMs = nowElapsed,
            segmentStartWallMs = nowWall,
            sessionStartWallMs = nowWall,
        )
        prefsRepo.saveActivePomodoro(restarted)
        scheduleCompletionAlarm(restarted.plannedSeconds * 1000L)
        WidgetUpdateDispatcher.refreshFocusWidget(context)
        true
    }

    /**
     * Ends an active session early. Only genuinely elapsed focus time counts toward productivity.
     * Returns the saved FocusSessionEntity if >= 1 second elapsed, or null if discarded.
     */
    suspend fun endSessionEarly(): FocusSessionEntity? = mutex.withLock {
        val current = prefsRepo.getActivePomodoroOnce()
        val sessionId = current.sessionId ?: return@withLock null
        if (current.status == TimerStatus.IDLE) return@withLock null

        val nowWall = System.currentTimeMillis()
        val elapsedSeconds = computeElapsedSeconds(current, SystemClock.elapsedRealtime(), nowWall)
        val isActuallyComplete = elapsedSeconds >= current.plannedSeconds

        cancelCompletionAlarm()
        prefsRepo.clearActivePomodoro()

        val savedSession = if (elapsedSeconds >= 1) {
            val status = if (isActuallyComplete) FocusSessionStatus.COMPLETED else FocusSessionStatus.INTERRUPTED
            val entity = FocusSessionEntity(
                id = sessionId,
                dateKey = DateKeyHelper.dateKeyForMillis(current.sessionStartWallMs.takeIf { it > 0L } ?: nowWall),
                plannedDurationSeconds = current.plannedSeconds,
                actualFocusedSeconds = elapsedSeconds,
                startTimestampMillis = current.sessionStartWallMs.takeIf { it > 0L } ?: (nowWall - elapsedSeconds * 1000L),
                endTimestampMillis = nowWall,
                taskName = current.taskName,
                category = current.category,
                description = current.description,
                status = status,
                source = current.source,
            )
            val inserted = dao.recordFocusSessionAndSyncDailySummary(entity)
            if (inserted) entity else null
        } else {
            null
        }

        WidgetUpdateDispatcher.refreshAllWidgets(context)
        savedSession
    }

    suspend fun checkAndFinalizeIfComplete(postNotification: Boolean = true): FocusSessionEntity? = mutex.withLock {
        val current = prefsRepo.getActivePomodoroOnce()
        if (current.status != TimerStatus.RUNNING || current.sessionId == null) return@withLock null

        val nowWall = System.currentTimeMillis()
        val elapsed = computeElapsedSeconds(current, SystemClock.elapsedRealtime(), nowWall)
        if (elapsed < current.plannedSeconds) return@withLock null

        val sessionId = current.sessionId
        val startWall = current.sessionStartWallMs.takeIf { it > 0L } ?: (nowWall - current.plannedSeconds * 1000L)
        val entity = FocusSessionEntity(
            id = sessionId,
            dateKey = DateKeyHelper.dateKeyForMillis(startWall),
            plannedDurationSeconds = current.plannedSeconds,
            actualFocusedSeconds = current.plannedSeconds,
            startTimestampMillis = startWall,
            endTimestampMillis = nowWall,
            taskName = current.taskName,
            category = current.category,
            description = current.description,
            status = FocusSessionStatus.COMPLETED,
            source = current.source,
        )

        cancelCompletionAlarm()
        prefsRepo.clearActivePomodoro()
        val inserted = dao.recordFocusSessionAndSyncDailySummary(entity)
        if (inserted && postNotification) {
            val label = entity.taskName.ifBlank { entity.category }
            val mins = (entity.actualFocusedSeconds / 60).coerceAtLeast(1)
            NudgeScheduler.postPomodoroCompleteNotification(
                context = context,
                title = "Focus session complete",
                message = "Recorded ${mins}m on $label. Your daily goal and consistency graph have been updated.",
            )
        }
        WidgetUpdateDispatcher.refreshAllWidgets(context)
        if (inserted) entity else null
    }

    suspend fun restoreAlarmAfterBoot() = mutex.withLock {
        val current = prefsRepo.getActivePomodoroOnce()
        if (current.status == TimerStatus.RUNNING && current.sessionId != null) {
            val elapsed = computeElapsedSeconds(current)
            val remainingSeconds = current.plannedSeconds - elapsed
            if (remainingSeconds <= 0) {
                finalizeIfCompleteLocked(current, postNotification = true)
            } else {
                scheduleCompletionAlarm(remainingSeconds * 1000L)
            }
        }
    }

    private suspend fun finalizeIfCompleteLocked(
        current: ActivePomodoroState,
        postNotification: Boolean,
    ): Boolean {
        val sessionId = current.sessionId ?: return false
        val nowWall = System.currentTimeMillis()
        val elapsed = computeElapsedSeconds(current, SystemClock.elapsedRealtime(), nowWall)
        if (elapsed < current.plannedSeconds) return false

        val startWall = current.sessionStartWallMs.takeIf { it > 0L } ?: (nowWall - current.plannedSeconds * 1000L)
        val entity = FocusSessionEntity(
            id = sessionId,
            dateKey = DateKeyHelper.dateKeyForMillis(startWall),
            plannedDurationSeconds = current.plannedSeconds,
            actualFocusedSeconds = current.plannedSeconds,
            startTimestampMillis = startWall,
            endTimestampMillis = nowWall,
            taskName = current.taskName,
            category = current.category,
            description = current.description,
            status = FocusSessionStatus.COMPLETED,
            source = current.source,
        )
        cancelCompletionAlarm()
        prefsRepo.clearActivePomodoro()
        val inserted = dao.recordFocusSessionAndSyncDailySummary(entity)
        if (inserted && postNotification) {
            val label = entity.taskName.ifBlank { entity.category }
            val mins = (entity.actualFocusedSeconds / 60).coerceAtLeast(1)
            NudgeScheduler.postPomodoroCompleteNotification(
                context = context,
                title = "Focus session complete",
                message = "Recorded ${mins}m on $label. Your daily goal and consistency graph have been updated.",
            )
        }
        WidgetUpdateDispatcher.refreshAllWidgets(context)
        return true
    }

    private fun scheduleCompletionAlarm(delayMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAt = SystemClock.elapsedRealtime() + delayMillis.coerceAtLeast(1000L)
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            triggerAt,
            buildAlarmPendingIntent(),
        )
    }

    private fun cancelCompletionAlarm() {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(buildAlarmPendingIntent())
    }

    private fun buildAlarmPendingIntent(): PendingIntent {
        val intent = Intent(context, PomodoroCompletionReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            POMODORO_ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        private const val POMODORO_ALARM_REQUEST_CODE = 4042
    }
}
