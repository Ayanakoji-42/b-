package com.example.time

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class TimeLeftSnapshot(
    val millisRemaining: Long,
    val totalDayMillis: Long,
    val hours: Int,
    val minutes: Int,
    val seconds: Int,
    val formattedHms: String,
    val formattedHm: String,
    val fractionElapsed: Float,
)

object TimeLeftCalculator {
    fun calculate(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): TimeLeftSnapshot {
        val startOfToday = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val nextMidnight = Calendar.getInstance(timeZone).apply {
            timeInMillis = startOfToday
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val totalDayMillis = (nextMidnight - startOfToday).coerceAtLeast(1L)
        val remainingMillis = (nextMidnight - nowMillis).coerceIn(0L, totalDayMillis)
        val totalSeconds = ((remainingMillis + 999L) / 1000L).coerceAtLeast(0L)
        val hours = (totalSeconds / 3600L).toInt()
        val minutes = ((totalSeconds % 3600L) / 60L).toInt()
        val seconds = (totalSeconds % 60L).toInt()

        val elapsed = (nowMillis - startOfToday).coerceIn(0L, totalDayMillis)
        val fractionElapsed = (elapsed.toFloat() / totalDayMillis.toFloat()).coerceIn(0f, 1f)

        return TimeLeftSnapshot(
            millisRemaining = remainingMillis,
            totalDayMillis = totalDayMillis,
            hours = hours,
            minutes = minutes,
            seconds = seconds,
            formattedHms = String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds),
            formattedHm = String.format(Locale.US, "%dh %02dm", hours, minutes),
            fractionElapsed = fractionElapsed,
        )
    }

    fun nextLocalMidnightMillis(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 1)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}
