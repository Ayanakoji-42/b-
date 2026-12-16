package com.example.data.usage

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.example.data.repository.DateKeyHelper
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PhoneUsageTracker(private val context: Context) {

    fun hasUsageAccessPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun openUsageAccessSettings() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    suspend fun queryTodayUsage(customRules: Map<String, UsageBucket>): PhoneUsageSummary =
        withContext(Dispatchers.IO) {
            if (!hasUsageAccessPermission()) {
                return@withContext PhoneUsageSummary(hasPermission = false)
            }

            val usageManager =
                context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                    ?: return@withContext PhoneUsageSummary(hasPermission = true)

            val now = System.currentTimeMillis()
            val startOfToday = startOfDayMillis(0)
            val startOfYesterday = startOfDayMillis(1)
            val startOfSevenDaysAgo = startOfDayMillis(6)

            val pm = context.packageManager
            val launcherPackages = queryLauncherPackages(pm)

            val todayParsed = parseEventsWindow(
                usageManager = usageManager,
                startMillis = startOfToday,
                endMillis = now,
                pm = pm,
                launcherPackages = launcherPackages,
            )

            // Fallback to aggregated stats if event stream was empty on device
            val perAppMillis = todayParsed.perAppMillis.ifEmpty {
                computeFallbackDailyUsage(usageManager, startOfToday, now, pm, launcherPackages)
            }

            val rawTotalMillis = perAppMillis.values.sum()
            val items = perAppMillis.entries
                .filter { (_, millis) -> millis >= 10_000L }
                .sortedByDescending { it.value }
                .map { (pkg, millis) ->
                    val appInfo = getApplicationInfoOrNull(pm, pkg)
                    val appName = appInfo?.let { pm.getApplicationLabel(it).toString() }
                        ?: pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
                    val categoryLabel = resolveCategoryLabel(appInfo)
                    val bucket = customRules[pkg] ?: classifyBucket(pkg, appInfo)
                    val pct = if (rawTotalMillis > 0L) {
                        ((millis.toFloat() / rawTotalMillis.toFloat()) * 100f).coerceIn(0f, 100f)
                    } else {
                        0f
                    }
                    AppUsageItem(
                        packageName = pkg,
                        appName = appName,
                        durationMillis = millis,
                        percentageOfTotal = pct,
                        sessionCount = todayParsed.perAppSessions[pkg] ?: 0,
                        bucket = bucket,
                        categoryLabel = categoryLabel,
                    )
                }

            val totalMillis = items.sumOf { it.durationMillis }
            val productiveMillis = items.filter { it.bucket == UsageBucket.PRODUCTIVE }.sumOf { it.durationMillis }
            val neutralMillis = items.filter { it.bucket == UsageBucket.NEUTRAL }.sumOf { it.durationMillis }
            val distractionMillis = items.filter { it.bucket == UsageBucket.DISTRACTION }.sumOf { it.durationMillis }

            // 7-day event & daily breakdown (strictly real events stored locally by Android)
            val weeklyParsed = parseEventsWindow(
                usageManager = usageManager,
                startMillis = startOfSevenDaysAgo,
                endMillis = now,
                pm = pm,
                launcherPackages = launcherPackages,
            )

            val recent7Keys = DateKeyHelper.recentDateKeys(7)
            val weeklyDailyTotals = recent7Keys.map { key ->
                DailyPhoneUsagePoint(
                    dateKey = key,
                    label = DateKeyHelper.formatShortDate(key),
                    totalMillis = weeklyParsed.perDayMillis[key] ?: 0L,
                )
            }
            val trackedDaysCount = weeklyDailyTotals.count { it.totalMillis > 0L }
            val divisor = trackedDaysCount.coerceAtLeast(1)
            val sevenDayAvg = if (trackedDaysCount > 0) {
                weeklyDailyTotals.sumOf { it.totalMillis } / divisor
            } else {
                computeFallbackSevenDayAverage(usageManager, now)
            }

            val yesterdayKey = DateKeyHelper.keyForDaysAgo(1)
            val yesterdayMillis = weeklyParsed.perDayMillis[yesterdayKey]
                ?: computeFallbackDailyUsage(usageManager, startOfYesterday, startOfToday, pm, launcherPackages).values.sum()

            val timeOfDayToday = TimeOfDayWindow.entries.map { window ->
                TimeOfDayUsageBucket(
                    window = window,
                    todayMillis = todayParsed.perWindowMillis[window] ?: 0L,
                    weeklyAvgMillis = (weeklyParsed.perWindowMillis[window] ?: 0L) / divisor,
                )
            }

            val peakToday = timeOfDayToday
                .filter { it.todayMillis > 0L }
                .maxByOrNull { it.todayMillis }
                ?.window

            val recurringWeeklyPeak = if (trackedDaysCount >= 2) {
                timeOfDayToday
                    .filter { it.weeklyAvgMillis > 0L }
                    .maxByOrNull { it.weeklyAvgMillis }
                    ?.window
            } else {
                null
            }

            PhoneUsageSummary(
                hasPermission = true,
                totalScreenMillis = totalMillis,
                yesterdayScreenMillis = yesterdayMillis,
                sevenDayAvgMillis = sevenDayAvg,
                productiveMillis = productiveMillis,
                neutralMillis = neutralMillis,
                distractionMillis = distractionMillis,
                topApps = items.take(25),
                timeOfDayToday = timeOfDayToday,
                weeklyDailyTotals = weeklyDailyTotals,
                peakWindowToday = peakToday,
                recurringPeakWindowWeekly = recurringWeeklyPeak,
                trackedDaysCount = trackedDaysCount,
                lastUpdatedMillis = now,
            )
        }

    private data class ParsedEventsResult(
        val perAppMillis: Map<String, Long>,
        val perAppSessions: Map<String, Int>,
        val perWindowMillis: Map<TimeOfDayWindow, Long>,
        val perDayMillis: Map<String, Long>,
    )

    private fun parseEventsWindow(
        usageManager: UsageStatsManager,
        startMillis: Long,
        endMillis: Long,
        pm: PackageManager,
        launcherPackages: Set<String>,
    ): ParsedEventsResult {
        val events = usageManager.queryEvents(startMillis, endMillis)
            ?: return ParsedEventsResult(emptyMap(), emptyMap(), emptyMap(), emptyMap())

        val appTotals = mutableMapOf<String, Long>()
        val appSessions = mutableMapOf<String, Int>()
        val windowTotals = mutableMapOf<TimeOfDayWindow, Long>()
        val dayTotals = mutableMapOf<String, Long>()

        val activeStart = mutableMapOf<String, Long>()
        val event = UsageEvents.Event()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            if (!isTrackablePackage(pkg, pm, launcherPackages)) continue

            val isResume = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
            } else {
                @Suppress("DEPRECATION")
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            }
            val isPause = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                event.eventType == UsageEvents.Event.ACTIVITY_PAUSED ||
                    event.eventType == UsageEvents.Event.ACTIVITY_STOPPED
            } else {
                @Suppress("DEPRECATION")
                event.eventType == UsageEvents.Event.MOVE_TO_BACKGROUND
            }

            if (isResume) {
                if (!activeStart.containsKey(pkg)) {
                    appSessions[pkg] = (appSessions[pkg] ?: 0) + 1
                    activeStart[pkg] = event.timeStamp
                }
            } else if (isPause) {
                val started = activeStart.remove(pkg)
                if (started != null && event.timeStamp > started) {
                    val clampedEnd = event.timeStamp.coerceAtMost(endMillis)
                    val clampedStart = started.coerceAtLeast(startMillis)
                    if (clampedEnd > clampedStart) {
                        val dur = (clampedEnd - clampedStart).coerceAtMost(4L * 60L * 60L * 1000L)
                        appTotals[pkg] = (appTotals[pkg] ?: 0L) + dur
                        attributeIntervalToBuckets(clampedStart, clampedStart + dur, windowTotals, dayTotals)
                    }
                }
            }
        }

        // Attribute any currently foregrounded app up to endMillis (capped at 2h)
        activeStart.forEach { (pkg, started) ->
            if (endMillis > started) {
                val dur = (endMillis - started).coerceAtMost(2L * 60L * 60L * 1000L)
                appTotals[pkg] = (appTotals[pkg] ?: 0L) + dur
                attributeIntervalToBuckets(started, started + dur, windowTotals, dayTotals)
            }
        }

        return ParsedEventsResult(
            perAppMillis = appTotals,
            perAppSessions = appSessions,
            perWindowMillis = windowTotals,
            perDayMillis = dayTotals,
        )
    }

    /**
     * Splits an interval across local hour boundaries so time-of-day and day attribution stay exact.
     */
    private fun attributeIntervalToBuckets(
        startMs: Long,
        endMs: Long,
        windowTotals: MutableMap<TimeOfDayWindow, Long>,
        dayTotals: MutableMap<String, Long>,
    ) {
        var cursor = startMs
        val cal = Calendar.getInstance()
        while (cursor < endMs) {
            cal.timeInMillis = cursor
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            val window = TimeOfDayWindow.fromHour(hour)
            val dateKey = DateKeyHelper.dateKeyForMillis(cursor)

            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.add(Calendar.HOUR_OF_DAY, 1)
            val nextHourMs = cal.timeInMillis
            val chunkEnd = nextHourMs.coerceAtMost(endMs)
            val chunkDur = (chunkEnd - cursor).coerceAtLeast(0L)

            if (chunkDur > 0L) {
                windowTotals[window] = (windowTotals[window] ?: 0L) + chunkDur
                dayTotals[dateKey] = (dayTotals[dateKey] ?: 0L) + chunkDur
            }
            cursor = chunkEnd.coerceAtLeast(cursor + 1L)
        }
    }

    private fun computeFallbackDailyUsage(
        usageManager: UsageStatsManager,
        startMillis: Long,
        endMillis: Long,
        pm: PackageManager,
        launcherPackages: Set<String>,
    ): Map<String, Long> {
        val stats = usageManager.queryAndAggregateUsageStats(startMillis, endMillis) ?: return emptyMap()
        return stats
            .filterKeys { isTrackablePackage(it, pm, launcherPackages) }
            .mapValues { (_, stat) -> stat.totalTimeInForeground }
            .filterValues { it > 0L }
    }

    private fun computeFallbackSevenDayAverage(usageManager: UsageStatsManager, now: Long): Long {
        val sevenDaysAgo = now - 7L * 24 * 60 * 60 * 1000L
        val stats = usageManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, sevenDaysAgo, now)
            ?: return 0L
        val total = stats
            .filter { it.packageName != context.packageName && !isSystemNoisePackage(it.packageName) }
            .sumOf { it.totalTimeInForeground }
        return total / 7L
    }

    private fun isTrackablePackage(
        pkg: String,
        pm: PackageManager,
        launcherPackages: Set<String>,
    ): Boolean {
        return pkg != context.packageName &&
            !isSystemNoisePackage(pkg) &&
            (launcherPackages.isEmpty() || pkg in launcherPackages || getApplicationInfoOrNull(pm, pkg) != null)
    }

    private fun startOfDayMillis(daysAgo: Int): Long {
        return Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -daysAgo)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun queryLauncherPackages(pm: PackageManager): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolveInfos.mapNotNull { it.activityInfo?.packageName }.toSet()
    }

    private fun getApplicationInfoOrNull(pm: PackageManager, packageName: String): ApplicationInfo? =
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }

    private fun isSystemNoisePackage(pkg: String): Boolean {
        return pkg == "com.android.systemui" ||
            pkg == "android" ||
            pkg.contains("launcher", ignoreCase = true) ||
            pkg.contains("inputmethod", ignoreCase = true) ||
            pkg == "com.android.settings"
    }

    private fun resolveCategoryLabel(appInfo: ApplicationInfo?): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo != null) {
            return when (appInfo.category) {
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productivity"
                ApplicationInfo.CATEGORY_SOCIAL -> "Social"
                ApplicationInfo.CATEGORY_VIDEO -> "Video"
                ApplicationInfo.CATEGORY_GAME -> "Games"
                ApplicationInfo.CATEGORY_AUDIO -> "Audio"
                ApplicationInfo.CATEGORY_NEWS -> "Reading & News"
                ApplicationInfo.CATEGORY_IMAGE -> "Media"
                ApplicationInfo.CATEGORY_MAPS -> "Navigation"
                else -> "General"
            }
        }
        return "General"
    }

    private fun classifyBucket(packageName: String, appInfo: ApplicationInfo?): UsageBucket {
        val lower = packageName.lowercase()
        val distractionKeywords = listOf(
            "instagram", "tiktok", "musically", "youtube", "netflix", "reddit",
            "twitter", "x.android", "snapchat", "facebook", "threads", "twitch",
            "pinterest", "disney", "hulu", "primevideo", "spotify", "game", "clash",
        )
        if (distractionKeywords.any { it in lower }) return UsageBucket.DISTRACTION

        val productiveKeywords = listOf(
            "docs", "sheets", "slides", "notion", "obsidian", "slack", "teams",
            "calendar", "keep", "tasks", "todo", "trello", "asana", "linear",
            "github", "termux", "kindle", "duolingo", "anki", "coursera", "udemy",
            "outlook", "gmail", "drive", "dropbox", "evernote", "onenote", "figma",
        )
        if (productiveKeywords.any { it in lower }) return UsageBucket.PRODUCTIVE

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo != null) {
            return when (appInfo.category) {
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> UsageBucket.PRODUCTIVE
                ApplicationInfo.CATEGORY_SOCIAL,
                ApplicationInfo.CATEGORY_VIDEO,
                ApplicationInfo.CATEGORY_GAME -> UsageBucket.DISTRACTION
                else -> UsageBucket.NEUTRAL
            }
        }
        return UsageBucket.NEUTRAL
    }
}
