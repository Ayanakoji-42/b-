package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.assistant.SmartRecommendation
import com.example.data.repository.AnalyticsPeriod
import com.example.data.repository.ConsistencyAnalyticsSnapshot
import com.example.data.repository.DateKeyHelper
import com.example.data.repository.PeriodComparison
import com.example.ui.CadenceUiState
import com.example.ui.components.CalmCard
import com.example.ui.components.CalmTonalBadge
import com.example.ui.components.InteractiveConsistencyLineChart
import com.example.ui.theme.LocalConsistencyTokens

@Composable
fun ConsistencyScreen(
    uiState: CadenceUiState,
    onSelectPeriod: (AnalyticsPeriod) -> Unit,
    onStepOffset: (Int) -> Unit,
    onResetToCurrent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val analytics = uiState.analytics
    val consistency = LocalConsistencyTokens.current

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .testTag("consistency_lazy_column"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "analytics_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoGraph,
                            contentDescription = null,
                            tint = consistency.primaryGreen,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "Consistency Analytics",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    }

                    // Period selector: 14D, 30D, 3M, 6M, 1Y, All
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AnalyticsPeriod.entries.forEach { period ->
                            val selected = period == uiState.selectedPeriod
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectPeriod(period) },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                label = {
                                    Text(
                                        text = period.shortLabel,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                },
                                modifier = Modifier.testTag("period_chip_${period.shortLabel.lowercase()}"),
                            )
                        }
                    }
                }
            }

            if (analytics != null) {
                item(key = "interactive_chart_card") {
                    ConsistencyChartCard(
                        analytics = analytics,
                        dailyGoalMinutes = uiState.metrics.dailyGoalMinutes,
                        onStepOffset = onStepOffset,
                        onResetToCurrent = onResetToCurrent,
                    )
                }

                item(key = "statistics_grid_card") {
                    ConsistencyStatisticsCard(analytics = analytics)
                }

                analytics.comparison?.let { comp ->
                    item(key = "period_comparison_card") {
                        PeriodComparisonCard(comparison = comp)
                    }
                }

                item(key = "smart_recommendations_card") {
                    SmartRecommendationsCard(
                        recommendations = uiState.smartRecommendations,
                        hasAnyHistory = analytics.hasAnyHistory,
                    )
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun ConsistencyChartCard(
    analytics: ConsistencyAnalyticsSnapshot,
    dailyGoalMinutes: Int,
    onStepOffset: (Int) -> Unit,
    onResetToCurrent: () -> Unit,
) {
    val consistency = LocalConsistencyTokens.current

    CalmCard(modifier = Modifier.testTag("analytics_chart_card")) {
        // Historical Navigation Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = { onStepOffset(-1) },
                enabled = analytics.canGoBack && analytics.period != AnalyticsPeriod.ALL_TIME,
                modifier = Modifier.testTag("history_prev_period_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous period",
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = analytics.periodTitle,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = analytics.aggregationDescription,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            IconButton(
                onClick = { onStepOffset(1) },
                enabled = analytics.canGoForward && analytics.period != AnalyticsPeriod.ALL_TIME,
                modifier = Modifier.testTag("history_next_period_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next period",
                )
            }
        }

        if (analytics.canGoForward) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                TextButton(
                    onClick = onResetToCurrent,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = "Return to Current Period",
                        style = MaterialTheme.typography.labelMedium,
                        color = consistency.primaryGreen,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (!analytics.hasAnyHistory) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "No focus history recorded yet",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = "Complete your first Pomodoro focus session on the Today tab to build your green consistency curve.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            val goalRef = if (analytics.period == AnalyticsPeriod.DAYS_14 || analytics.period == AnalyticsPeriod.DAYS_30) {
                dailyGoalMinutes
            } else {
                null
            }
            InteractiveConsistencyLineChart(
                points = analytics.chartPoints,
                goalReferenceMinutes = goalRef,
            )
        }
    }
}

@Composable
private fun ConsistencyStatisticsCard(
    analytics: ConsistencyAnalyticsSnapshot,
) {
    val consistency = LocalConsistencyTokens.current

    CalmCard(modifier = Modifier.testTag("analytics_stats_card")) {
        Text(
            text = "Historical Statistics",
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatGridCell(
                    label = "Total Focused",
                    value = DateKeyHelper.formatSecondsReadable(analytics.totalFocusedSeconds),
                    accent = true,
                    modifier = Modifier.weight(1f),
                )
                StatGridCell(
                    label = "Avg Daily",
                    value = DateKeyHelper.formatMinutesCompact(analytics.averageDailyMinutes),
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatGridCell(
                    label = "Avg Weekly",
                    value = DateKeyHelper.formatMinutesCompact(analytics.averageWeeklyMinutes),
                    modifier = Modifier.weight(1f),
                )
                StatGridCell(
                    label = "Days with Focus",
                    value = "${analytics.daysWithRecordedFocus}",
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatGridCell(
                    label = "Best Day",
                    value = if (analytics.bestDayMinutes > 0 && analytics.bestDayLabel != null) {
                        "${DateKeyHelper.formatMinutesCompact(analytics.bestDayMinutes)} (${analytics.bestDayLabel})"
                    } else {
                        "—"
                    },
                    modifier = Modifier.weight(1f),
                )
                StatGridCell(
                    label = "Best Month",
                    value = if (analytics.mostProductiveMonthMinutes > 0 && analytics.mostProductiveMonthLabel != null) {
                        "${DateKeyHelper.formatMinutesCompact(analytics.mostProductiveMonthMinutes)} (${analytics.mostProductiveMonthLabel})"
                    } else {
                        "—"
                    },
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatGridCell(
                    label = "Current Streak",
                    value = "${analytics.currentStreakDays}d",
                    accent = analytics.currentStreakDays > 0,
                    modifier = Modifier.weight(1f),
                )
                StatGridCell(
                    label = "Longest Streak",
                    value = "${analytics.longestStreakDays}d",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 12.dp),
            color = MaterialTheme.colorScheme.outline,
        )

        Text(
            text = "Streak rule: ${analytics.streakRuleText}",
            style = MaterialTheme.typography.bodySmall,
            color = consistency.axisLabel,
        )
    }
}

@Composable
private fun StatGridCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    val consistency = LocalConsistencyTokens.current

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (accent) consistency.subtleGreenSurface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = if (accent) consistency.high else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PeriodComparisonCard(
    comparison: PeriodComparison,
) {
    val consistency = LocalConsistencyTokens.current

    CalmCard(modifier = Modifier.testTag("period_comparison_card")) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.CompareArrows,
                contentDescription = null,
                tint = consistency.primaryGreen,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = comparison.title,
                style = MaterialTheme.typography.titleMedium,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (comparison.isSufficientData) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = comparison.currentLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = DateKeyHelper.formatMinutesCompact(comparison.currentMinutes),
                        style = MaterialTheme.typography.titleMedium,
                        color = consistency.primaryGreen,
                    )
                }
                CalmTonalBadge(
                    text = if (comparison.deltaPercent >= 0) "+${comparison.deltaPercent}%" else "${comparison.deltaPercent}%",
                    containerColor = consistency.subtleGreenSurface,
                    contentColor = consistency.high,
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = comparison.previousLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = DateKeyHelper.formatMinutesCompact(comparison.previousMinutes),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        Text(
            text = comparison.note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SmartRecommendationsCard(
    recommendations: List<SmartRecommendation>,
    hasAnyHistory: Boolean,
) {
    val consistency = LocalConsistencyTokens.current

    CalmCard(modifier = Modifier.testTag("smart_recommendations_card")) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Lightbulb,
                contentDescription = null,
                tint = consistency.primaryGreen,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Evidence-Based Recommendations",
                style = MaterialTheme.typography.titleMedium,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (recommendations.isEmpty()) {
            Text(
                text = if (!hasAnyHistory) {
                    "No recommendations yet — record at least 4 focus sessions to uncover evidence-based patterns."
                } else {
                    "Insufficient multi-session history so far. b² only surfaces recommendations when enough recorded evidence exists."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                recommendations.forEach { rec ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CalmTonalBadge(
                                    text = rec.evidenceKind.badgeLabel,
                                    containerColor = consistency.subtleGreenSurface,
                                    contentColor = consistency.high,
                                )
                                Text(
                                    text = rec.basisLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = rec.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = rec.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
