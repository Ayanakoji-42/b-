package com.example

import android.app.Application
import com.example.data.assistant.InsightsEngine
import com.example.data.local.CadenceDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.repository.ConsistencyRepository
import com.example.data.usage.PhoneUsageTracker
import com.example.nudge.NudgeScheduler
import com.example.pomodoro.PomodoroManager
import com.example.time.MidnightScheduler

class CadenceApplication : Application() {
    val database: CadenceDatabase by lazy { CadenceDatabase.getInstance(this) }
    val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(this) }
    val consistencyRepository: ConsistencyRepository by lazy {
        ConsistencyRepository(database.cadenceDao(), preferencesRepository)
    }
    val phoneUsageTracker: PhoneUsageTracker by lazy { PhoneUsageTracker(this) }
    val pomodoroManager: PomodoroManager by lazy {
        PomodoroManager(
            context = this,
            dao = database.cadenceDao(),
            prefsRepo = preferencesRepository,
        )
    }
    val insightsEngine: InsightsEngine by lazy { InsightsEngine() }

    override fun onCreate() {
        super.onCreate()
        NudgeScheduler.ensureChannel(this)
        MidnightScheduler.scheduleNextMidnight(this)
    }
}
