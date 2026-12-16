package com.example.data.usage

enum class UsageBucket(val label: String) {
    PRODUCTIVE("Productive"),
    NEUTRAL("Utility"),
    DISTRACTION("Distraction"),
}

enum class TimeOfDayWindow(
    val label: String,
    val rangeLabel: String,
) {
    EARLY_MORNING("Early Morning", "5 AM–9 AM"),
    MORNING("Morning", "9 AM–12 PM"),
    AFTERNOON("Afternoon", "12 PM–5 PM"),
    EVENING("Evening", "5 PM–9 PM"),
    NIGHT("Night", "9 PM–5 AM");

    companion object {
        fun fromHour(hour24: Int): TimeOfDayWindow = when (hour24) {
            in 5..8 -> EARLY_MORNING
            in 9..11 -> MORNING
            in 12..16 -> AFTERNOON
            in 17..20 -> EVENING
            else -> NIGHT
        }
    }
}

data class AppUsageItem(
    val packageName: String,
    val appName: String,
    val durationMillis: Long,
    val percentageOfTotal: Float,
    val sessionCount: Int,
    val bucket: UsageBucket,
    val categoryLabel: String,
)

data class TimeOfDayUsageBucket(
    val window: TimeOfDayWindow,
    val todayMillis: Long,
    val weeklyAvgMillis: Long,
)

data class DailyPhoneUsagePoint(
    val dateKey: String,
    val label: String,
    val totalMillis: Long,
)

data class PhoneUsageSummary(
    val hasPermission: Boolean = false,
    val totalScreenMillis: Long = 0L,
    val yesterdayScreenMillis: Long = 0L,
    val sevenDayAvgMillis: Long = 0L,
    val productiveMillis: Long = 0L,
    val neutralMillis: Long = 0L,
    val distractionMillis: Long = 0L,
    val topApps: List<AppUsageItem> = emptyList(),
    val timeOfDayToday: List<TimeOfDayUsageBucket> = emptyList(),
    val weeklyDailyTotals: List<DailyPhoneUsagePoint> = emptyList(),
    val peakWindowToday: TimeOfDayWindow? = null,
    val recurringPeakWindowWeekly: TimeOfDayWindow? = null,
    val trackedDaysCount: Int = 0,
    val lastUpdatedMillis: Long = System.currentTimeMillis(),
)
