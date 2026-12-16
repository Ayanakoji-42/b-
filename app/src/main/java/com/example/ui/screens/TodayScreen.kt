package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.assistant.DailyProductivityReport
import com.example.data.local.TimerStatus
import com.example.data.repository.ConsistencyMetrics
import com.example.data.repository.DateKeyHelper
import com.example.data.usage.PhoneUsageSummary
import com.example.pomodoro.PomodoroTickSnapshot
import com.example.time.TimeLeftSnapshot
import com.example.ui.CadenceUiState
import com.example.ui.components.CalmCard
import com.example.ui.components.CalmFocusProgressRing
import com.example.ui.components.CalmPrimaryButton
import com.example.ui.components.CalmSecondaryButton
import com.example.ui.components.CalmSegmentedBar
import com.example.ui.components.CalmTonalBadge
import com.example.ui.components.ConsistencyTrendGraphCard
import com.example.ui.theme.LocalConsistencyTokens
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.OutfitFontFamily
import java.util.Calendar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TodayScreen(
    uiState: CadenceUiState,
    entranceActive: Boolean = true,
    onStartPomodoro: (minutes: Int, taskName: String, category: String, description: String) -> Unit,
    onOpenFullTimer: () -> Unit,
    onOpenPhoneTime: () -> Unit,
    onOpenConsistency: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val metrics = uiState.metrics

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
            // 1. Header with date and appropriate greeting
            item(key = "today_greeting_header") {
                StaggeredEntrance(index = 0, active = entranceActive) {
                    TodayGreetingHeader(
                        dateKey = metrics.todayKey,
                        streakDays = metrics.currentStreakDays,
                    )
                }
            }

            // 2 & 3. Deep Work & Skill Building Daily Goal + Daily Focus Progress
            item(key = "daily_goal_progress") {
                StaggeredEntrance(index = 1, active = entranceActive) {
                    DailyGoalAndProgressCard(
                        metrics = metrics,
                        focusPriority = uiState.preferences.focusPriorityArea,
                        onAdjustGoal = onOpenSettings,
                    )
                }
            }

            // 4. Pomodoro Focus Session Launcher (or Active Session Banner)
            item(key = "pomodoro_launcher") {
                StaggeredEntrance(index = 2, active = entranceActive) {
                    PomodoroLauncherCard(
                        pomodoroSnapshot = uiState.pomodoroSnapshot,
                        defaultFocusPriority = uiState.preferences.focusPriorityArea,
                        onStartPomodoro = onStartPomodoro,
                        onOpenFullTimer = onOpenFullTimer,
                    )
                }
            }

            // 5. Compact Time Left Today
            item(key = "time_left_today") {
                StaggeredEntrance(index = 3, active = entranceActive) {
                    TimeLeftTodayCard(timeLeft = uiState.timeLeft)
                }
            }

            // 6. Daily Productivity Insights
            uiState.dailyReport?.let { report ->
                item(key = "daily_insights") {
                    StaggeredEntrance(index = 4, active = entranceActive) {
                        DailyProductivityInsightsCard(
                            report = report,
                            hasUsagePermission = uiState.usageSummary.hasPermission,
                            onOpenPhoneTime = onOpenPhoneTime,
                        )
                    }
                }
            }

            // 7. Compact 14-day Consistency Line Graph (smooth green line, no grids)
            item(key = "consistency_graph") {
                StaggeredEntrance(index = 5, active = entranceActive) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ConsistencyTrendGraphCard(
                            days = metrics.recent14Days,
                            goalMinutes = metrics.dailyGoalMinutes,
                            modifier = Modifier.clickable(onClick = onOpenConsistency),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(
                                onClick = onOpenConsistency,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(
                                    text = "View Full Analytics (14D – All Time)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = LocalConsistencyTokens.current.primaryGreen,
                                )
                            }
                        }
                    }
                }
            }

            // 8. Small Phone Usage Summary
            item(key = "phone_usage_summary") {
                StaggeredEntrance(index = 6, active = entranceActive) {
                    CompactPhoneUsageCard(
                        usage = uiState.usageSummary,
                        onOpenPhoneTime = onOpenPhoneTime,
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
private fun TodayGreetingHeader(
    dateKey: String,
    streakDays: Int,
) {
    val consistency = LocalConsistencyTokens.current
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val greeting = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = greeting,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = DateKeyHelper.formatReadableDate(dateKey),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (streakDays > 0) consistency.subtleGreenSurface else MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = "Current streak",
                    tint = if (streakDays > 0) consistency.primaryGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "${streakDays}d streak",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (streakDays > 0) consistency.high else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DailyGoalAndProgressCard(
    metrics: ConsistencyMetrics,
    focusPriority: String,
    onAdjustGoal: () -> Unit,
) {
    val consistency = LocalConsistencyTokens.current
    val targetProgress = if (metrics.dailyGoalMinutes > 0) {
        (metrics.todayMinutes.toFloat() / metrics.dailyGoalMinutes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val percentDone = if (metrics.dailyGoalMinutes > 0) {
        ((metrics.todayMinutes.toFloat() / metrics.dailyGoalMinutes.toFloat()) * 100f).toInt().coerceAtLeast(0)
    } else {
        0
    }

    CalmCard(modifier = Modifier.testTag("daily_goal_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "DAILY FOCUS GOAL",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = focusPriority,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(
                onClick = onAdjustGoal,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("adjust_goal_button"),
            ) {
                Text(
                    text = "Edit Goal",
                    style = MaterialTheme.typography.labelMedium,
                    color = consistency.primaryGreen,
                )
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 12.dp),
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
                Text(
                    text = if (metrics.todayMinutes >= metrics.dailyGoalMinutes) {
                        "Goal Complete · $percentDone%"
                    } else {
                        "$percentDone% of Daily Goal"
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
                        "Recorded from ${metrics.todayCompletedSessions} completed session(s)."
                    } else {
                        val left = (metrics.dailyGoalMinutes - metrics.todayMinutes).coerceAtLeast(0)
                        "$left min remaining · updates automatically from focus sessions."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CalmTonalBadge(
                    text = "14d consistency: ${metrics.consistencyPercent14}% (${metrics.consistentDaysLast14}/14d)",
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PomodoroLauncherCard(
    pomodoroSnapshot: PomodoroTickSnapshot?,
    defaultFocusPriority: String,
    onStartPomodoro: (minutes: Int, taskName: String, category: String, description: String) -> Unit,
    onOpenFullTimer: () -> Unit,
) {
    val consistency = LocalConsistencyTokens.current
    val active = pomodoroSnapshot?.activeState
    val isActiveSession = active != null && active.status != TimerStatus.IDLE && active.sessionId != null

    val presets = listOf(25, 30, 45, 60)
    val categories = listOf("Deep Work", "Skill Building", "Study", "Writing", "Code")

    var selectedMinutes by rememberSaveable { mutableIntStateOf(25) }
    var useCustomDuration by rememberSaveable { mutableStateOf(false) }
    var customMinutesText by rememberSaveable { mutableStateOf("50") }
    var showOptionalDetails by rememberSaveable { mutableStateOf(false) }
    var taskName by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf(categories.first()) }
    var description by rememberSaveable { mutableStateOf("") }

    CalmCard(modifier = Modifier.testTag("pomodoro_launcher_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(consistency.subtleGreenSurface),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = consistency.primaryGreen,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column {
                    Text(
                        text = "Pomodoro Focus Session",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = if (isActiveSession) {
                            "Session in progress"
                        } else {
                            "Genuine elapsed focus is recorded automatically"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (pomodoroSnapshot != null && active != null && active.status != TimerStatus.IDLE && active.sessionId != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = consistency.subtleGreenSurface,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (active.status == TimerStatus.PAUSED) "Paused" else "Focusing Now",
                            style = MaterialTheme.typography.labelMedium,
                            color = consistency.high,
                        )
                        Text(
                            text = formatTimerClock(pomodoroSnapshot.remainingSeconds),
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = active.taskName.ifBlank { active.category },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    CalmPrimaryButton(
                        text = "Open Timer",
                        onClick = onOpenFullTimer,
                        modifier = Modifier.testTag("open_active_timer_button"),
                    )
                }
            }
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { mins ->
                    FilterChip(
                        selected = !useCustomDuration && selectedMinutes == mins,
                        onClick = {
                            useCustomDuration = false
                            selectedMinutes = mins
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        label = { Text("${mins}m") },
                        modifier = Modifier.testTag("preset_${mins}_chip"),
                    )
                }
                FilterChip(
                    selected = useCustomDuration,
                    onClick = { useCustomDuration = true },
                    shape = RoundedCornerShape(10.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    label = { Text("Custom") },
                    modifier = Modifier.testTag("preset_custom_chip"),
                )
            }

            AnimatedVisibility(visible = useCustomDuration) {
                OutlinedTextField(
                    value = customMinutesText,
                    onValueChange = { input ->
                        customMinutesText = input.filter { it.isDigit() }.take(3)
                    },
                    label = { Text("Custom duration (minutes, 1–240)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .testTag("custom_duration_input"),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { showOptionalDetails = !showOptionalDetails },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("toggle_session_details_button"),
                ) {
                    Text(
                        text = if (showOptionalDetails) "Hide task & category" else "Add task, category or note",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Icon(
                        imageVector = if (showOptionalDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            AnimatedVisibility(visible = showOptionalDetails) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(bottom = 10.dp),
                ) {
                    OutlinedTextField(
                        value = taskName,
                        onValueChange = { taskName = it },
                        label = { Text("Task name (optional)") },
                        placeholder = { Text("e.g., $defaultFocusPriority") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pomodoro_task_input"),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                shape = RoundedCornerShape(10.dp),
                                label = { Text(cat) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Session description (optional)") },
                        maxLines = 2,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pomodoro_desc_input"),
                    )
                }
            }

            val resolvedMinutes = if (useCustomDuration) {
                (customMinutesText.toIntOrNull() ?: 25).coerceIn(1, 240)
            } else {
                selectedMinutes
            }

            CalmPrimaryButton(
                text = "Start ${resolvedMinutes}m Focus",
                onClick = {
                    onStartPomodoro(resolvedMinutes, taskName, selectedCategory, description)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("start_pomodoro_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Start ${resolvedMinutes}m Focus",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun TimeLeftTodayCard(
    timeLeft: TimeLeftSnapshot,
) {
    val consistency = LocalConsistencyTokens.current

    CalmCard(
        modifier = Modifier.testTag("time_left_today_card"),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.NightsStay,
                    contentDescription = null,
                    tint = consistency.primaryGreen,
                    modifier = Modifier.size(20.dp),
                )
                Column {
                    Text(
                        text = "Time Left Today",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Resets at local midnight",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Text(
                text = timeLeft.formattedHms,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.titleLarge,
                color = consistency.primaryGreen,
                modifier = Modifier.testTag("time_left_hms_text"),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        LinearProgressIndicator(
            progress = { (1f - timeLeft.fractionElapsed).coerceIn(0f, 1f) },
            color = consistency.primaryGreen,
            trackColor = consistency.empty,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
        )
    }
}

@Composable
private fun DailyProductivityInsightsCard(
    report: DailyProductivityReport,
    hasUsagePermission: Boolean,
    onOpenPhoneTime: () -> Unit,
) {
    val consistency = LocalConsistencyTokens.current

    CalmCard(modifier = Modifier.testTag("daily_insights_card")) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Assessment,
                contentDescription = null,
                tint = consistency.primaryGreen,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Daily Productivity Insights",
                style = MaterialTheme.typography.titleMedium,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Measured metrics row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InsightMetricTile(
                label = "Focused",
                value = DateKeyHelper.formatSecondsReadable(report.totalFocusedSeconds),
                modifier = Modifier.weight(1f),
            )
            InsightMetricTile(
                label = "Target",
                value = "${report.goalCompletionPercent}% (${report.dailyTargetMinutes}m)",
                modifier = Modifier.weight(1f),
            )
            InsightMetricTile(
                label = "Completed",
                value = "${report.completedSessionsCount} session${if (report.completedSessionsCount == 1) "" else "s"}",
                modifier = Modifier.weight(1f),
            )
        }

        if (hasUsagePermission && report.phoneScreenTimeMillis != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = "Phone screen time today: ${formatDuration(report.phoneScreenTimeMillis)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (report.topUsedApps.isNotEmpty()) {
                        val topText = report.topUsedApps.joinToString(" · ") {
                            "${it.appName} (${formatDuration(it.durationMillis)})"
                        }
                        Text(
                            text = "Most used: $topText",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        } else {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Phone screen time unavailable — grant Usage Access in Phone Time if you want app context included.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 12.dp),
            color = MaterialTheme.colorScheme.outline,
        )

        if (report.observations.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                report.observations.forEach { obs ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        CalmTonalBadge(
                            text = obs.kind.badgeLabel,
                            containerColor = consistency.subtleGreenSurface,
                            contentColor = consistency.high,
                        )
                        Text(
                            text = obs.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        } else if (report.insufficientDataNote != null) {
            Text(
                text = report.insufficientDataNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (!hasUsagePermission) {
            Spacer(modifier = Modifier.height(10.dp))
            CalmSecondaryButton(
                text = "Review Usage Access",
                onClick = onOpenPhoneTime,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun InsightMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CompactPhoneUsageCard(
    usage: PhoneUsageSummary,
    onOpenPhoneTime: () -> Unit,
) {
    val consistency = LocalConsistencyTokens.current

    CalmCard(
        modifier = Modifier
            .clickable(onClick = onOpenPhoneTime)
            .testTag("compact_phone_usage_card"),
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhoneAndroid,
                    contentDescription = null,
                    tint = consistency.primaryGreen,
                    modifier = Modifier.size(20.dp),
                )
                Column {
                    Text(
                        text = "Phone Usage Summary",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = if (usage.hasPermission) {
                            "${formatDuration(usage.totalScreenMillis)} tracked today · tap for breakdown"
                        } else {
                            "Usage Access not granted · tap to configure"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (usage.hasPermission && usage.totalScreenMillis > 0L) {
            Spacer(modifier = Modifier.height(10.dp))
            val total = usage.totalScreenMillis.coerceAtLeast(1L).toFloat()
            CalmSegmentedBar(
                productiveRatio = usage.productiveMillis / total,
                neutralRatio = usage.neutralMillis / total,
                distractionRatio = usage.distractionMillis / total,
            )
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
    val offsetY = remember { Animatable(if (reducedMotion) 0f else 12f) }

    LaunchedEffect(active, reducedMotion) {
        if (reducedMotion) {
            alpha.snapTo(1f)
            offsetY.snapTo(0f)
        } else if (active) {
            delay(index * 35L)
            launch {
                alpha.animateTo(1f, animationSpec = tween(260, easing = FastOutSlowInEasing))
            }
            launch {
                offsetY.animateTo(0f, animationSpec = tween(300, easing = FastOutSlowInEasing))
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
