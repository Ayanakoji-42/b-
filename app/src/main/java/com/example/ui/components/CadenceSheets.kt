package com.example.ui.components

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.UserPreferences
import com.example.nudge.NudgeScheduler
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.LocalConsistencyTokens
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsNudgeSheet(
    preferences: UserPreferences,
    onDismiss: () -> Unit,
    onUpdateGoal: (Int) -> Unit,
    onUpdateFocusPriority: (String) -> Unit,
    onUpdateThemeMode: (AppThemeMode) -> Unit,
    onUpdateDefaultWidgetFocusMinutes: (Int) -> Unit,
    onUpdateNudgeSettings: (enabled: Boolean, hour: Int, minute: Int) -> Unit,
    onSendTestNudge: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val consistency = LocalConsistencyTokens.current

    var goalSlider by remember(preferences.dailyGoalMinutes) {
        mutableFloatStateOf(preferences.dailyGoalMinutes.toFloat())
    }
    var priorityText by remember(preferences.focusPriorityArea) {
        mutableStateOf(preferences.focusPriorityArea)
    }
    var nudgesEnabled by remember(preferences.nudgesEnabled) {
        mutableStateOf(preferences.nudgesEnabled)
    }
    var nudgeHour by remember(preferences.nudgeHour) { mutableStateOf(preferences.nudgeHour) }
    var nudgeMinute by remember(preferences.nudgeMinute) { mutableStateOf(preferences.nudgeMinute) }
    var hasNotifPerm by remember { mutableStateOf(NudgeScheduler.hasNotificationPermission(context)) }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasNotifPerm = granted
        if (granted) {
            nudgesEnabled = true
            onUpdateNudgeSettings(true, nudgeHour, nudgeMinute)
        }
    }

    val goalOptions = listOf(30, 60, 90, 120, 180, 240)
    val widgetDurations = listOf(15, 25, 30, 45, 60)
    val reminderTimes = listOf(
        17 to 30,
        19 to 0,
        20 to 30,
        21 to 30,
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outline)
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Goals, Focus & Appearance",
                style = MaterialTheme.typography.headlineSmall,
            )

            // Three-Mode Theme Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DarkMode,
                        contentDescription = null,
                        tint = consistency.primaryGreen,
                    )
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                CalmSegmentedSelector(
                    options = AppThemeMode.entries,
                    selectedOption = preferences.themeMode,
                    labelFor = { it.shortLabel },
                    onSelect = onUpdateThemeMode,
                    testTagPrefix = "theme_mode",
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Daily productive target",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "${goalSlider.roundToInt()}m / day",
                        style = MaterialTheme.typography.titleSmall,
                        color = consistency.primaryGreen,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Slider(
                    value = goalSlider,
                    onValueChange = {
                        val snapped = ((it / 15f).roundToInt() * 15).coerceIn(15, 360)
                        goalSlider = snapped.toFloat()
                    },
                    onValueChangeFinished = {
                        onUpdateGoal(goalSlider.roundToInt())
                    },
                    valueRange = 15f..360f,
                    colors = SliderDefaults.colors(
                        thumbColor = consistency.primaryGreen,
                        activeTrackColor = consistency.primaryGreen,
                        inactiveTrackColor = consistency.empty,
                    ),
                    modifier = Modifier.testTag("goal_slider"),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    goalOptions.forEach { mins ->
                        FilterChip(
                            selected = goalSlider.roundToInt() == mins,
                            onClick = {
                                goalSlider = mins.toFloat()
                                onUpdateGoal(mins)
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = calmFilterChipColors(),
                            label = { Text("${mins}m") },
                        )
                    }
                }
                Text(
                    text = "Adjusting your daily goal never alters past session records.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutlinedTextField(
                value = priorityText,
                onValueChange = {
                    priorityText = it
                    onUpdateFocusPriority(it)
                },
                label = { Text("Primary focus area") },
                placeholder = { Text("e.g., Deep Work & Skill Building") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = calmTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("focus_priority_input"),
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            // Widget default focus duration
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = consistency.primaryGreen,
                    )
                    Text(
                        text = "Quick Focus widget duration",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    widgetDurations.forEach { mins ->
                        FilterChip(
                            selected = preferences.defaultWidgetFocusMinutes == mins,
                            onClick = { onUpdateDefaultWidgetFocusMinutes(mins) },
                            shape = RoundedCornerShape(10.dp),
                            colors = calmFilterChipColors(),
                            label = { Text("${mins}m") },
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                ) {
                    Text(
                        text = "Daily consistency nudge",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Notifies only when today's recorded focus is below threshold.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = nudgesEnabled,
                    onCheckedChange = { checked ->
                        if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPerm) {
                            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            nudgesEnabled = checked
                            onUpdateNudgeSettings(checked, nudgeHour, nudgeMinute)
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = consistency.primaryGreen,
                        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                        uncheckedBorderColor = MaterialTheme.colorScheme.outline,
                    ),
                    modifier = Modifier.testTag("nudges_enabled_switch"),
                )
            }

            if (nudgesEnabled) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = consistency.primaryGreen,
                        )
                        Text(
                            text = "Nudge check-in time",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        reminderTimes.forEach { (h, m) ->
                            val selected = nudgeHour == h && nudgeMinute == m
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    nudgeHour = h
                                    nudgeMinute = m
                                    onUpdateNudgeSettings(true, h, m)
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = calmFilterChipColors(),
                                label = { Text(formatTimeLabel(h, m)) },
                            )
                        }
                    }
                }
            }

            CalmSecondaryButton(
                text = "Test Nudge",
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPerm) {
                        notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onSendTestNudge()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("test_nudge_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsActive,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp),
                )
                Text(
                    text = if (!hasNotifPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        "Allow Notifications & Test Nudge"
                    } else {
                        "Send Test Nudge Now"
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            CalmPrimaryButton(
                text = "Done",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun calmFilterChipColors() = FilterChipDefaults.filterChipColors(
    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
)

@Composable
private fun calmTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
)

private fun formatTimeLabel(hour24: Int, minute: Int): String {
    val amPm = if (hour24 >= 12) "PM" else "AM"
    val hour12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    return String.format(Locale.US, "%d:%02d %s", hour12, minute, amPm)
}
