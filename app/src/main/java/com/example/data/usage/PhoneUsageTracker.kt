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
            val startOfDay = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            val perAppMillis = computeTodayUsageFromEvents(usageManager, startOfDay, now)
                .ifEmpty { computeFallbackDailyUsage(usageManager, startOfDay, now) }

            val pm = context.packageManager
            val launcherPackages = queryLauncherPackages(pm)

            val items = perAppMillis.entries
                .filter { (pkg, millis) ->
                    millis >= 30_000L &&
                        pkg != context.packageName &&
                        !isSystemNoisePackage(pkg) &&
                        (launcherPackages.isEmpty() || pkg in launcherPackages || isKnownUsefulApp(pm, pkg))
                }
                .map { (pkg, millis) ->
                    val appInfo = getApplicationInfoOrNull(pm, pkg)
                    val appName = appInfo?.let { pm.getApplicationLabel(it).toString() }
                        ?: pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
                    val categoryLabel = resolveCategoryLabel(appInfo)
                    val bucket = customRules[pkg] ?: classifyBucket(pkg, appInfo)
                    AppUsageItem(
                        packageName = pkg,
                        appName = appName,
                        durationMillis = millis,
                        bucket = bucket,
                        categoryLabel = categoryLabel,
                    )
                }
                .sortedByDescending { it.durationMillis }

            val totalMillis = items.sumOf { it.durationMillis }
            val productiveMillis = items.filter { it.bucket == UsageBucket.PRODUCTIVE }.sumOf { it.durationMillis }
            val neutralMillis = items.filter { it.bucket == UsageBucket.NEUTRAL }.sumOf { it.durationMillis }
            val distractionMillis = items.filter { it.bucket == UsageBucket.DISTRACTION }.sumOf { it.durationMillis }

            val sevenDayAvg = computeSevenDayAverage(usageManager, now)

            PhoneUsageSummary(
                hasPermission = true,
                totalScreenMillis = totalMillis,
                productiveMillis = productiveMillis,
                neutralMillis = neutralMillis,
                distractionMillis = distractionMillis,
                topApps = items.take(15),
                sevenDayAvgMillis = sevenDayAvg,
                lastUpdatedMillis = now,
            )
        }

    private fun computeTodayUsageFromEvents(
        usageManager: UsageStatsManager,
        startOfDay: Long,
        now: Long,
    ): Map<String, Long> {
        val events = usageManager.queryEvents(startOfDay, now) ?: return emptyMap()
        val totals = mutableMapOf<String, Long>()
        val activeStart = mutableMapOf<String, Long>()
        val event = UsageEvents.Event()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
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
                activeStart[pkg] = event.timeStamp
            } else if (isPause) {
                val started = activeStart.remove(pkg)
                if (started != null && event.timeStamp > started) {
                    totals[pkg] = (totals[pkg] ?: 0L) + (event.timeStamp - started)
                }
            }
        }

        // Add currently foregrounded app duration up to now (capped reasonably at 2 hours per single session)
        activeStart.forEach { (pkg, started) ->
            if (now > started) {
                val delta = (now - started).coerceAtMost(2 * 60 * 60 * 1000L)
                totals[pkg] = (totals[pkg] ?: 0L) + delta
            }
        }
        return totals
    }

    private fun computeFallbackDailyUsage(
        usageManager: UsageStatsManager,
        startOfDay: Long,
        now: Long,
    ): Map<String, Long> {
        val stats = usageManager.queryAndAggregateUsageStats(startOfDay, now) ?: return emptyMap()
        return stats.mapValues { (_, stat) -> stat.totalTimeInForeground }
            .filterValues { it > 0L }
    }

    private fun computeSevenDayAverage(usageManager: UsageStatsManager, now: Long): Long {
        val sevenDaysAgo = now - 7L * 24 * 60 * 60 * 1000L
        val stats = usageManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, sevenDaysAgo, now)
            ?: return 0L
        val total = stats
            .filter { it.packageName != context.packageName && !isSystemNoisePackage(it.packageName) }
            .sumOf { it.totalTimeInForeground }
        return total / 7L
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

    private fun isKnownUsefulApp(pm: PackageManager, pkg: String): Boolean =
        getApplicationInfoOrNull(pm, pkg) != null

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
