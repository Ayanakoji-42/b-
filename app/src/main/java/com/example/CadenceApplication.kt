package com.example

import android.app.Application
import com.example.data.assistant.AssistantBriefRepository
import com.example.data.assistant.PlaceholderAssistantBriefRepository
import com.example.data.local.CadenceDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.repository.ConsistencyRepository
import com.example.data.usage.PhoneUsageTracker
import com.example.nudge.NudgeScheduler

class CadenceApplication : Application() {
    val database: CadenceDatabase by lazy { CadenceDatabase.getInstance(this) }
    val preferencesRepository: PreferencesRepository by lazy { PreferencesRepository(this) }
    val consistencyRepository: ConsistencyRepository by lazy {
        ConsistencyRepository(database.cadenceDao(), preferencesRepository)
    }
    val phoneUsageTracker: PhoneUsageTracker by lazy { PhoneUsageTracker(this) }
    val assistantBriefRepository: AssistantBriefRepository by lazy {
        PlaceholderAssistantBriefRepository()
    }

    override fun onCreate() {
        super.onCreate()
        NudgeScheduler.ensureChannel(this)
    }
}
