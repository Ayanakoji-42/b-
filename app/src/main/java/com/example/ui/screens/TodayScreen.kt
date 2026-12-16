package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.assistant.AssistantBrief
import com.example.data.local.DailyCheckInEntity
import com.example.data.repository.ConsistencyMetrics
import com.example.data.repository.DateKeyHelper
import com.example.ui.CadenceUiState
import com.example.ui.components.CalmCard
import com.example.ui.components.CalmFocusProgressRing
import com.example.ui.components.CalmPrimaryButton
import com.example.ui.components.CalmSecondaryButton
import com.example.ui.components.CalmTonalBadge
import com.example.ui.components.ConsistencyMapCard
import com.example.ui.components.ConsistencyTrendGraphCard
import com.example.ui.theme.LocalConsistencyTokens
import com.example.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TodayScreen(
    uiState: CadenceUiState,
    entranceActive: Boolean = true,
    onAddQuickMinutes: (Int) -> Unit,
    onOpenCheckInEditor: () -> Unit,
    onOpenPhoneTime: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val metrics = uiState.metrics
    val consistencyThreshold = (metrics.dailyGoalMinutes * 0.5f).toInt().coerceAtLeast(15)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .testTag("today_lazy_column"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "hero_consistency") {
                StaggeredEntrance(index = 0, active = entranceActive) {
                    DailyFocusSummaryCard(
                        metrics = metrics,
                        focusPriority = uiState.preferences.focusPriorityArea,
                    )
                }
            }

            if (metrics.todayMinutes < consistencyThreshold) {
                item(key = "gentle_nudge") {
                    StaggeredEntrance(index = 1, active = entranceActive) {
                        GentleNudgeCard(
                            missedYesterday = metrics.missedYesterday,
                            todayMinutes = metrics.todayMinutes,
                            streakDays = metrics.currentStreakDays,
                            onQuickStart = { onAddQuickMinutes(15) },
                        )
                    }
                }
            }

            item(key = "quick_checkin") {
                StaggeredEntrance(index = 2, active = entranceActive) {
                    DailyWorkInputCard(
                        metrics = metrics,
                        onAddQuickMinutes = onAddQuickMinutes,
                        onOpenCheckInEditor = onOpenCheckInEditor,
                    )
                }
            }

            item(key = "consistency_graph") {
                StaggeredEntrance(index = 3, active = entranceActive) {
                    ConsistencyTrendGraphCard(
                        days = metrics.recent28Days.takeLast(14),
                        goalMinutes = metrics.dailyGoalMinutes,
                    )
                }
            }

            item(key = "rhythm_grid") {
                StaggeredEntrance(index = 4, active = entranceActive) {
                    ConsistencyMapCard(
                        days = metrics.recent28Days,
                        consistencyPercent = metrics.consistencyPercent14,
                        consistentDays = metrics.consistentDaysLast14,
                    )
                }
            }

            uiState.assistantBrief?.let { brief ->
                item(key = "assistant_brief") {
                    StaggeredEntrance(index = 5, active = entranceActive) {
                        PersonalAssistantBriefCard(
                            brief = brief,
                            hasUsagePermission = uiState.usageSummary.hasPermission,
                            onOpenPhoneTime = onOpenPhoneTime,
                        )
                    }
                }
            }

            if (uiState.recentHistory.isNotEmpty()) {
                item(key = "history_header") {
                    Text(
                        text = "Recent Daily Inputs",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 4.dp, start = 2.dp),
                    )
                }
                items(
                    items = uiState.recentHistory,
                    key = { it.dateKey },
                ) { entry ->
                    RecentCheckInRow(entry = entry, goalMinutes = metrics.dailyGoalMinutes)
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun StaggeredEntrance(
    index: Int,
    active: Boolean,
    content: @Composable () -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val alpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val offsetY = remember { Animatable(if (reducedMotion) 0f else 16f) }

    LaunchedEffect(active, reducedMotion) {
        if (reducedMotion) {
            alpha.snapTo(1f)
            offsetY.snapTo(0f)
        } else if (active) {
            delay(index * 45L)
            launch {
                alpha.animateTo(1f, animationSpec = tween(300, easing = FastOutSlowInEasing))
            }
            launch {
                offsetY.animateTo(0f, animationSpec = tween(340, easing = FastOutSlowInEasing))
            }
        }
    }

    Box(
        modifier = Modifier.graphicsLayer {
            this.alpha = alpha.value
            this.translationY = offsetY.value
        },
    ) {
        content()
    }
}

@Composable
private fun DailyFocusSummaryCard(
    metrics: ConsistencyMetrics,
    focusPriority: String,
) {
    val consistency = LocalConsistencyTokens.current
    val targetProgress = if (metrics.dailyGoalMinutes > 0) {
        (metrics.todayMinutes.toFloat() / metrics.dailyGoalMinutes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    CalmCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = DateKeyHelper.formatReadableDate(metrics.todayKey),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = focusPriority,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (metrics.currentStreakDays > 0) {
                    consistency.subtleGreenSurface
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = "Current streak",
                        tint = if (metrics.currentStreakDays > 0) {
                            consistency.primaryGreen
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "${metrics.currentStreakDays}d streak",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (metrics.currentStreakDays > 0) {
                            consistency.high
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 16.dp),
            color = MaterialTheme.colorScheme.outline,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            CalmFocusProgressRing(
                progress = targetProgress,
                minutesLogged = metrics.todayMinutes,
                goalMinutes = metrics.dailyGoalMinutes,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                val percentDone = (targetProgress * 100).toInt()
                Text(
                    text = if (metrics.todayMinutes >= metrics.dailyGoalMinutes) {
                        "Daily Goal Complete"
                    } else {
                        "$percentDone% of Daily Focus"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (metrics.todayMinutes >= metrics.dailyGoalMinutes) {
                        consistency.primaryGreen
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
                Text(
                    text = if (metrics.todayMinutes >= metrics.dailyGoalMinutes) {
                        "Your daily focus target is locked in."
                    } else {
                        val left = (metrics.dailyGoalMinutes - metrics.todayMinutes).coerceAtLeast(0)
                        "$left min remaining toward your ${metrics.dailyGoalMinutes}m goal."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CalmTonalBadge(
                    text = "14-day rhythm: ${metrics.consistencyPercent14}% (${metrics.consistentDaysLast14}/14d)",
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun GentleNudgeCard(
    missedYesterday: Boolean,
    todayMinutes: Int,
    streakDays: Int,
    onQuickStart: () -> Unit,
) {
    CalmCard(
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f),
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsNone,
                    contentDescription = "Gentle nudge",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = if (missedYesterday && todayMinutes == 0) {
                        "Gentle Nudge — Fresh Start"
                    } else if (streakDays > 0) {
                        "Keep Your ${streakDays}-Day Streak"
                    } else {
                        "Begin With 15 Focused Minutes"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = if (todayMinutes == 0) {
                        "No productive work logged yet today. One brief block keeps your rhythm steady."
                    } else {
                        "A quick +15m input brings you past today's consistency threshold."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.82f),
                )
            }

            CalmPrimaryButton(
                text = "+15m",
                onClick = onQuickStart,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("nudge_quick_log_button"),
            )
        }
    }
}

@Composable
private fun DailyWorkInputCard(
    metrics: ConsistencyMetrics,
    onAddQuickMinutes: (Int) -> Unit,
    onOpenCheckInEditor: () -> Unit,
) {
    val consistency = LocalConsistencyTokens.current

    CalmCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Daily Work Input",
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "Record focused sessions as you progress",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            FilledTonalButton(
                onClick = onOpenCheckInEditor,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("edit_checkin_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    modifier = Modifier
                        .size(16.dp)
                        .padding(end = 4.dp),
                )
                Text(
                    text = "Details",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            listOf(15, 30, 60).forEach { mins ->
                CalmSecondaryButton(
                    text = "+${mins}m",
                    onClick = { onAddQuickMinutes(mins) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_add_${mins}_button"),
                )
            }
        }

        AnimatedVisibility(visible = metrics.todayNote.isNotBlank() || metrics.isCheckedInToday) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = consistency.primaryGreen,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Energy: ${metrics.todayEnergy}",
                            style = MaterialTheme.typography.labelMedium,
                            color = consistency.primaryGreen,
                        )
                        Text(
                            text = metrics.todayNote.ifBlank {
                                "Tap Details to record what you accomplished today."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonalAssistantBriefCard(
    brief: AssistantBrief,
    hasUsagePermission: Boolean,
    onOpenPhoneTime: () -> Unit,
) {
    val consistency = LocalConsistencyTokens.current

    CalmCard(
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(consistency.primaryGreen),
            )
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "Personal Assistant",
                tint = consistency.primaryGreen,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Personal Assistant Brief",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = brief.headline,
            style = MaterialTheme.typography.titleSmall,
            color = consistency.primaryGreen,
        )

        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BriefSection(
                label = "Where your time is going",
                body = brief.whereTimeIsGoing,
            )
            BriefSection(
                label = "Where you should spend the most time",
                body = brief.whereToFocusMost,
            )
            BriefSection(
                label = "Nudge",
                body = brief.gentleNudge,
            )
        }

        if (!hasUsagePermission) {
            Spacer(modifier = Modifier.height(12.dp))
            CalmSecondaryButton(
                text = "Connect Phone-Wide Usage",
                onClick = onOpenPhoneTime,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("assistant_enable_usage_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    modifier = Modifier
                        .size(18.dp)
                        .padding(end = 6.dp),
                )
                Text(
                    text = "Connect Phone-Wide Usage",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        if (brief.isSamplePlaceholder) {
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
private fun BriefSection(
    label: String,
    body: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun RecentCheckInRow(
    entry: DailyCheckInEntity,
    goalMinutes: Int,
) {
    val consistency = LocalConsistencyTokens.current
    val metGoal = entry.productiveMinutes >= goalMinutes

    CalmCard(
        cornerRadius = 12.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = if (metGoal) {
                    consistency.primaryGreen
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                },
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = DateKeyHelper.formatReadableDate(entry.dateKey),
                    style = MaterialTheme.typography.titleSmall,
                )
                if (entry.focusInputSummary.isNotBlank()) {
                    Text(
                        text = entry.focusInputSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${entry.productiveMinutes}m",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (metGoal) consistency.primaryGreen else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = entry.energyTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
