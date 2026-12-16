package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.usage.AppUsageItem
import com.example.data.usage.PhoneUsageSummary
import com.example.data.usage.TimeOfDayUsageBucket
import com.example.data.usage.UsageBucket
import com.example.ui.CadenceUiState
import com.example.ui.components.CalmCard
import com.example.ui.components.CalmPrimaryButton
import com.example.ui.components.CalmSecondaryButton
import com.example.ui.components.CalmSegmentedBar
import com.example.ui.components.CalmTonalBadge
import com.example.ui.theme.LocalConsistencyTokens
import java.util.Locale

@Composable
fun PhoneTimeScreen(
    uiState: CadenceUiState,
    onGrantUsageAccess: () -> Unit,
    onRefreshUsage: () -> Unit,
    onCycleAppBucket: (AppUsageItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val usage = uiState.usageSummary

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .testTag("phone_time_lazy_column"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!usage.hasPermission) {
                item(key = "usage_permission_card") {
                    UsagePermissionCard(
                        onGrantUsageAccess = onGrantUsageAccess,
                        onRefreshUsage = onRefreshUsage,
                    )
                }
            } else {
                item(key = "usage_summary_card") {
                    PhoneUsageOverviewCard(
                        usage = usage,
                        isRefreshing = uiState.isRefreshingUsage,
                        onRefresh = onRefreshUsage,
                    )
                }

                if (usage.timeOfDayToday.isNotEmpty()) {
                    item(key = "time_of_day_card") {
                        TimeOfDayAnalysisCard(usage = usage)
                    }
                }

                if (usage.weeklyDailyTotals.any { it.totalMillis > 0L }) {
                    item(key = "weekly_pattern_card") {
                        WeeklyPatternCard(usage = usage)
                    }
                }

                item(key = "apps_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "Applications by Usage Duration",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Sorted by foreground time · tap any tag to adjust category",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (usage.topApps.isEmpty()) {
                    item(key = "empty_apps") {
                        EmptyUsageStateCard(onRefresh = onRefreshUsage)
                    }
                } else {
                    items(
                        items = usage.topApps,
                        key = { it.packageName },
                    ) { item ->
                        AppUsageRow(
                            item = item,
                            onCycleBucket = { onCycleAppBucket(item) },
                        )
                    }
                }

                item(key = "usage_limitations_card") {
                    UsagePrivacyAndLimitationsCard()
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun UsagePermissionCard(
    onGrantUsageAccess: () -> Unit,
    onRefreshUsage: () -> Unit,
) {
    val consistency = LocalConsistencyTokens.current

    CalmCard(contentPadding = PaddingValues(22.dp)) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(consistency.subtleGreenSurface),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PhoneAndroid,
                contentDescription = "Phone-wide screen time detection",
                tint = consistency.primaryGreen,
                modifier = Modifier.size(24.dp),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "Phone Usage Intelligence",
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Grant Android Usage Access so b² can summarize local screen time per application and time of day—without guessing or fabricating usage data.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(14.dp))

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = null,
                    tint = consistency.primaryGreen,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Reads foreground app durations locally only. No messages, passwords, keystrokes, or in-app content are ever inspected or sent off your phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        CalmPrimaryButton(
            text = "Allow Usage Access in Settings",
            onClick = onGrantUsageAccess,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("grant_usage_access_button"),
        )

        Spacer(modifier = Modifier.height(10.dp))

        CalmSecondaryButton(
            text = "I Enabled It — Refresh",
            onClick = onRefreshUsage,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("refresh_usage_permission_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = null,
                modifier = Modifier
                    .size(18.dp)
                    .padding(end = 6.dp),
            )
            Text(
                text = "I Enabled It — Refresh",
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun PhoneUsageOverviewCard(
    usage: PhoneUsageSummary,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
) {
    val consistency = LocalConsistencyTokens.current
    val total = usage.totalScreenMillis.coerceAtLeast(1L)
    val prodRatio = usage.productiveMillis.toFloat() / total.toFloat()
    val neutralRatio = usage.neutralMillis.toFloat() / total.toFloat()
    val distRatio = usage.distractionMillis.toFloat() / total.toFloat()

    CalmCard(modifier = Modifier.testTag("phone_usage_overview_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Phone Time Today",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = formatDuration(usage.totalScreenMillis),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                )
                val comparisonParts = buildList {
                    if (usage.yesterdayScreenMillis > 0L) {
                        add("Yesterday: ${formatDuration(usage.yesterdayScreenMillis)}")
                    }
                    if (usage.sevenDayAvgMillis > 0L) {
                        add("7d avg: ${formatDuration(usage.sevenDayAvgMillis)}")
                    }
                }
                if (comparisonParts.isNotEmpty()) {
                    Text(
                        text = comparisonParts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (isRefreshing) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = consistency.primaryGreen,
                    )
                }
            } else {
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("refresh_usage_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh phone usage",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        CalmSegmentedBar(
            productiveRatio = if (usage.totalScreenMillis > 0L) prodRatio else 0f,
            neutralRatio = if (usage.totalScreenMillis > 0L) neutralRatio else 0f,
            distractionRatio = if (usage.totalScreenMillis > 0L) distRatio else 0f,
        )

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 14.dp),
            color = MaterialTheme.colorScheme.outline,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            BucketStatPill(
                label = "Productive",
                millis = usage.productiveMillis,
                color = consistency.primaryGreen,
            )
            BucketStatPill(
                label = "Utility",
                millis = usage.neutralMillis,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
            )
            BucketStatPill(
                label = "Distraction",
                millis = usage.distractionMillis,
                color = consistency.distractionTone,
            )
        }
    }
}

@Composable
private fun TimeOfDayAnalysisCard(
    usage: PhoneUsageSummary,
) {
    val consistency = LocalConsistencyTokens.current
    val maxBucketMillis = usage.timeOfDayToday.maxOfOrNull {
        maxOf(it.todayMillis, it.weeklyAvgMillis)
    }?.coerceAtLeast(60_000L) ?: 60_000L

    CalmCard(modifier = Modifier.testTag("time_of_day_card")) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Schedule,
                contentDescription = null,
                tint = consistency.primaryGreen,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Time-of-Day Breakdown",
                style = MaterialTheme.typography.titleMedium,
            )
        }

        if (usage.peakWindowToday != null || usage.recurringPeakWindowWeekly != null) {
            Spacer(modifier = Modifier.height(6.dp))
            val summaryText = buildList {
                usage.peakWindowToday?.let { add("Peak today: ${it.label} (${it.rangeLabel})") }
                usage.recurringPeakWindowWeekly?.let { add("7d recurring peak: ${it.label}") }
            }.joinToString(" · ")
            Text(
                text = summaryText,
                style = MaterialTheme.typography.bodySmall,
                color = consistency.primaryGreen,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            usage.timeOfDayToday.forEach { bucket: TimeOfDayUsageBucket ->
                val isPeak = bucket.window == usage.peakWindowToday && bucket.todayMillis > 0L
                val fraction = (bucket.todayMillis.toFloat() / maxBucketMillis.toFloat()).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = bucket.window.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isPeak) consistency.primaryGreen else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = bucket.window.rangeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = formatDuration(bucket.todayMillis),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            if (bucket.weeklyAvgMillis > 0L) {
                                Text(
                                    text = "7d avg ${formatDuration(bucket.weeklyAvgMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    LinearProgressIndicator(
                        progress = { fraction },
                        color = if (isPeak) consistency.primaryGreen else consistency.secondaryGreen.copy(alpha = 0.7f),
                        trackColor = consistency.empty,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklyPatternCard(
    usage: PhoneUsageSummary,
) {
    val consistency = LocalConsistencyTokens.current
    val maxDayMillis = usage.weeklyDailyTotals.maxOfOrNull { it.totalMillis }?.coerceAtLeast(60_000L) ?: 60_000L

    CalmCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "7-Day Screen Time Pattern",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "${usage.trackedDaysCount} day(s) of local OS usage events available",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (usage.sevenDayAvgMillis > 0L) {
                CalmTonalBadge(
                    text = "Avg ${formatDuration(usage.sevenDayAvgMillis)}",
                    containerColor = consistency.subtleGreenSurface,
                    contentColor = consistency.high,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            usage.weeklyDailyTotals.forEach { day ->
                val ratio = (day.totalMillis.toFloat() / maxDayMillis.toFloat()).coerceIn(0f, 1f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = day.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(52.dp),
                    )
                    LinearProgressIndicator(
                        progress = { ratio },
                        color = consistency.primaryGreen,
                        trackColor = consistency.empty,
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                    )
                    Text(
                        text = if (day.totalMillis > 0L) formatDuration(day.totalMillis) else "—",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.width(48.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun BucketStatPill(
    label: String,
    millis: Long,
    color: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color),
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = formatDuration(millis),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
private fun AppUsageRow(
    item: AppUsageItem,
    onCycleBucket: () -> Unit,
) {
    val consistency = LocalConsistencyTokens.current
    val bucketColor = when (item.bucket) {
        UsageBucket.PRODUCTIVE -> consistency.primaryGreen
        UsageBucket.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
        UsageBucket.DISTRACTION -> consistency.distractionTone
    }
    val bucketContainer = when (item.bucket) {
        UsageBucket.PRODUCTIVE -> consistency.subtleGreenSurface
        UsageBucket.NEUTRAL -> MaterialTheme.colorScheme.surfaceVariant
        UsageBucket.DISTRACTION -> consistency.distractionTone.copy(alpha = 0.14f)
    }

    CalmCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.appName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val metaParts = buildList {
                    add(item.categoryLabel)
                    add(String.format(Locale.US, "%.0f%% of tracked", item.percentageOfTotal))
                    if (item.sessionCount > 0) {
                        add("${item.sessionCount} session${if (item.sessionCount == 1) "" else "s"}")
                    }
                }
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = formatDuration(item.durationMillis),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = bucketContainer,
                    border = BorderStroke(1.dp, bucketColor.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onCycleBucket),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 10.dp),
                    ) {
                        Text(
                            text = item.bucket.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = bucketColor,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UsagePrivacyAndLimitationsCard() {
    CalmCard(
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Privacy & UsageStats Limitations",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Android UsageStatsManager provides app foreground event timestamps only (typically retained ~7 days by the OS) and does not reveal in-app content, messages, keystrokes, or whether usage inside an app was productive or distracting. All analysis runs locally on your phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyUsageStateCard(onRefresh: () -> Unit) {
    CalmCard {
        Text(
            text = "No foreground app activity detected yet today",
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Once you open apps on your device, b² summarizes local foreground durations and time-of-day patterns here.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(12.dp))
        CalmSecondaryButton(
            text = "Refresh Usage",
            onClick = onRefresh,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

fun formatDuration(millis: Long): String {
    val totalMinutes = (millis / 60_000L).toInt()
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
        hours > 0 -> "${hours}h"
        totalMinutes > 0 -> "${totalMinutes}m"
        millis > 0L -> "<1m"
        else -> "0m"
    }
}
