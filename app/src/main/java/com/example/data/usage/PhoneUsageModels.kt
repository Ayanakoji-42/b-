package com.example.data.usage

enum class UsageBucket(val label: String) {
    PRODUCTIVE("Productive"),
    NEUTRAL("Utility"),
    DISTRACTION("Distraction"),
}

data class AppUsageItem(
    val packageName: String,
    val appName: String,
    val durationMillis: Long,
    val bucket: UsageBucket,
    val categoryLabel: String,
)

data class PhoneUsageSummary(
    val hasPermission: Boolean = false,
    val totalScreenMillis: Long = 0L,
    val productiveMillis: Long = 0L,
    val neutralMillis: Long = 0L,
    val distractionMillis: Long = 0L,
    val topApps: List<AppUsageItem> = emptyList(),
    val sevenDayAvgMillis: Long = 0L,
    val lastUpdatedMillis: Long = System.currentTimeMillis(),
)
