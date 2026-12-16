package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object FocusSessionStatus {
    const val COMPLETED = "COMPLETED"
    const val INTERRUPTED = "INTERRUPTED"
}

object FocusSessionSource {
    const val POMODORO = "POMODORO"
    const val WIDGET = "WIDGET"
    const val LEGACY_CHECKIN = "LEGACY_CHECKIN"
}

@Entity(tableName = "daily_check_ins")
data class DailyCheckInEntity(
    @PrimaryKey val dateKey: String,
    val productiveMinutes: Int,
    val focusInputSummary: String,
    val energyTag: String,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "focus_sessions",
    indices = [
        Index(value = ["dateKey"]),
        Index(value = ["startTimestampMillis"]),
    ],
)
data class FocusSessionEntity(
    @PrimaryKey val id: String,
    val dateKey: String,
    val plannedDurationSeconds: Int,
    val actualFocusedSeconds: Int,
    val startTimestampMillis: Long,
    val endTimestampMillis: Long,
    val taskName: String,
    val category: String,
    val description: String,
    val status: String,
    val source: String,
)

@Entity(tableName = "app_category_rules")
data class AppCategoryRuleEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val bucket: String,
)
