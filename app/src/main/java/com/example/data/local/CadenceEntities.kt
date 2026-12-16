package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_check_ins")
data class DailyCheckInEntity(
    @PrimaryKey val dateKey: String,
    val productiveMinutes: Int,
    val focusInputSummary: String,
    val energyTag: String,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "app_category_rules")
data class AppCategoryRuleEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val bucket: String,
)
