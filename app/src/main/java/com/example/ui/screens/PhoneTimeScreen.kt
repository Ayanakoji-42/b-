package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.usage.AppUsageItem
import com.example.data.usage.PhoneUsageSummary
import com.example.data.usage.UsageBucket
import com.example.ui.CadenceUiState
import com.example.ui.components.CalmCard
import com.example.ui.components.CalmPrimaryButton
import com.example.ui.components.CalmSecondaryButton
import com.example.ui.components.CalmSegmentedBar
import com.example.ui.theme.LocalConsistencyTokens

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
                .fillMaxSize(),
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

                uiState.assistantBrief?.let { brief ->
                    item(key = "usage_assistant_focus") {
                        FocusRecommendationCard(
                            whereTimeIsGoing = brief.whereTimeIsGoing,
                            whereToFocusMost = brief.whereToFocusMost,
                            isSamplePlaceholder = brief.isSamplePlaceholder,
                        )
                    }
                }

                item(key = "apps_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "Detected Phone Activity",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = "Tap any app's tag to reclassify it",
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
                            totalMillis = usage.totalScreenMillis,
                            onCycleBucket = { onCycleAppBucket(item) },
                        )
                    }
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
            text = "Detect Where Your Phone Time Goes",
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Grant Android Usage Access so b² can summarize time spent across every app on your phone and show where you should focus most.",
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
                    text = "Stays 100% private on your phone. b² only reads foreground app durations.",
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

    CalmCard {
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
                if (usage.sevenDayAvgMillis > 0L) {
                    Text(
                        text = "7-day daily avg: ${formatDuration(usage.sevenDayAvgMillis)}",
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
private fun FocusRecommendationCard(
    whereTimeIsGoing: String,
    whereToFocusMost: String,
    isSamplePlaceholder: Boolean,
) {
    val consistency = LocalConsistencyTokens.current

    CalmCard {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(consistency.primaryGreen),
            )
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = consistency.primaryGreen,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Where You Should Focus",
                style = MaterialTheme.typography.titleMedium,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = whereTimeIsGoing,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = whereToFocusMost,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = consistency.primaryGreen,
        )

        if (isSamplePlaceholder) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.assistant_firebase_notice),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AppUsageRow(
    item: AppUsageItem,
    totalMillis: Long,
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
    val sharePct = if (totalMillis > 0L) {
        ((item.durationMillis.toFloat() / totalMillis.toFloat()) * 100f).toInt()
    } else {
        0
    }

    CalmCard(
        cornerRadius = 12.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bucketContainer),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = item.appName.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = bucketColor,
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.appName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${formatDuration(item.durationMillis)} • $sharePct% • ${item.categoryLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Surface(
                onClick = onCycleBucket,
                shape = RoundedCornerShape(10.dp),
                color = bucketContainer,
                border = BorderStroke(1.dp, bucketColor.copy(alpha = 0.25f)),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("app_bucket_${item.packageName}"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = item.bucket.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = bucketColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyUsageStateCard(onRefresh: () -> Unit) {
    CalmCard(contentPadding = PaddingValues(24.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.PhoneAndroid,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp),
            )
            Text(
                text = "No significant app usage recorded yet today",
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                text = "As you use apps across your phone today, b² will automatically categorize and summarize them here.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            CalmSecondaryButton(
                text = "Refresh",
                onClick = onRefresh,
            )
        }
    }
}

private fun formatDuration(millis: Long): String {
    val totalMinutes = (millis / 60_000L).toInt()
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    return when {
        hours > 0 -> "${hours}h ${mins}m"
        totalMinutes > 0 -> "${mins}m"
        else -> "0m"
    }
}
