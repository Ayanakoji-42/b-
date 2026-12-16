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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.FocusSessionEntity
import com.example.data.local.FocusSessionStatus
import com.example.data.repository.DateKeyHelper
import com.example.ui.CadenceUiState
import com.example.ui.components.CalmCard
import com.example.ui.components.CalmTonalBadge
import com.example.ui.theme.LocalConsistencyTokens

@Composable
fun FocusHistoryScreen(
    uiState: CadenceUiState,
    onSelectDate: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val consistency = LocalConsistencyTokens.current
    val allSessions = uiState.allSessions

    val distinctDates = remember(allSessions) {
        allSessions.map { it.dateKey }.distinct()
    }
    val selectedDate = uiState.selectedHistoryDateKey
    val displayedSessions = remember(allSessions, selectedDate) {
        if (selectedDate == null) {
            allSessions
        } else {
            allSessions.filter { it.dateKey == selectedDate }
        }
    }
    val displayedSeconds = remember(displayedSessions) {
        displayedSessions.sumOf { it.actualFocusedSeconds }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .testTag("history_lazy_column"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "history_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = consistency.primaryGreen,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "Focus History",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    }

                    if (distinctDates.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = selectedDate == null,
                                onClick = { onSelectDate(null) },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                label = { Text("All (${allSessions.size})") },
                                modifier = Modifier.testTag("history_filter_all"),
                            )
                            distinctDates.forEach { dateKey ->
                                FilterChip(
                                    selected = selectedDate == dateKey,
                                    onClick = { onSelectDate(dateKey) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    ),
                                    label = {
                                        Text(
                                            if (dateKey == uiState.metrics.todayKey) {
                                                "Today"
                                            } else {
                                                DateKeyHelper.formatShortDate(dateKey)
                                            },
                                        )
                                    },
                                    modifier = Modifier.testTag("history_filter_$dateKey"),
                                )
                            }
                        }
                    }

                    if (displayedSessions.isNotEmpty()) {
                        CalmCard(contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = selectedDate?.let { DateKeyHelper.formatReadableDate(it) }
                                            ?: "All Recorded Sessions",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${displayedSessions.size} session(s) · ${displayedSessions.count { it.status == FocusSessionStatus.COMPLETED }} completed",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = DateKeyHelper.formatSecondsReadable(displayedSeconds),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = consistency.primaryGreen,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            if (displayedSessions.isEmpty()) {
                item(key = "history_empty") {
                    CalmCard {
                        Text(
                            text = "No focus sessions recorded yet",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Start a Pomodoro focus session from the Today screen or Quick Focus widget. Every completed or ended session appears here with exact timestamps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(
                    items = displayedSessions,
                    key = { it.id },
                ) { session ->
                    FocusSessionHistoryRow(session = session)
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun FocusSessionHistoryRow(
    session: FocusSessionEntity,
) {
    val consistency = LocalConsistencyTokens.current
    val isCompleted = session.status == FocusSessionStatus.COMPLETED

    CalmCard(
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.testTag("history_session_card_${session.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "${DateKeyHelper.formatReadableDate(session.dateKey)} · ${DateKeyHelper.formatTimeOfDay(session.startTimestampMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = session.taskName.ifBlank { session.category.ifBlank { "Focus Session" } },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (session.description.isNotBlank()) {
                    Text(
                        text = session.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = DateKeyHelper.formatSecondsReadable(session.actualFocusedSeconds),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isCompleted) consistency.primaryGreen else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
                if (!isCompleted) {
                    Text(
                        text = "of ${session.plannedDurationSeconds / 60}m plan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            ) {
                Text(
                    text = session.category.ifBlank { "Deep Work" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            CalmTonalBadge(
                text = if (isCompleted) "Completed" else "Interrupted",
                containerColor = if (isCompleted) {
                    consistency.subtleGreenSurface
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                contentColor = if (isCompleted) {
                    consistency.high
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
            )
        }
    }
}
