package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.TimerStatus
import com.example.data.repository.DateKeyHelper
import com.example.pomodoro.PomodoroTickSnapshot
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PomodoroFocusBackground
import com.example.ui.theme.PomodoroFocusCream
import com.example.ui.theme.PomodoroFocusGreen
import com.example.ui.theme.PomodoroFocusMuted
import com.example.ui.theme.PomodoroFocusSurface
import com.example.ui.theme.PomodoroFocusTrack
import java.util.Locale

@Composable
fun PomodoroScreen(
    snapshot: PomodoroTickSnapshot,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onEndSession: () -> Unit,
    onMinimize: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onMinimize)

    val active = snapshot.activeState
    val reducedMotion = LocalReducedMotion.current
    var showRestartConfirm by remember { mutableStateOf(false) }
    var showEndConfirm by remember { mutableStateOf(false) }

    val animatedProgress by animateFloatAsState(
        targetValue = snapshot.progress.coerceIn(0f, 1f),
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else 450,
            easing = FastOutSlowInEasing,
        ),
        label = "pomodoro_ring_progress",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PomodoroFocusBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("pomodoro_full_screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Minimal Distraction-Free Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onMinimize,
                    modifier = Modifier.testTag("pomodoro_minimize_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Minimize focus timer",
                        tint = PomodoroFocusCream,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PomodoroFocusSurface,
                    border = BorderStroke(1.dp, PomodoroFocusTrack),
                ) {
                    Text(
                        text = if (active.status == TimerStatus.PAUSED) "PAUSED" else active.category.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active.status == TimerStatus.PAUSED) PomodoroFocusMuted else PomodoroFocusGreen,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }

                IconButton(
                    onClick = { showRestartConfirm = true },
                    modifier = Modifier.testTag("pomodoro_restart_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Restart session",
                        tint = PomodoroFocusMuted,
                    )
                }
            }

            // Centerpiece: Large Cream Countdown + Subtle Green Progress Ring
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                if (active.taskName.isNotBlank()) {
                    Text(
                        text = active.taskName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = PomodoroFocusCream,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(264.dp),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 7.dp.toPx()
                        drawArc(
                            color = PomodoroFocusTrack,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                        if (animatedProgress > 0f) {
                            drawArc(
                                color = PomodoroFocusGreen,
                                startAngle = -90f,
                                sweepAngle = animatedProgress * 360f,
                                useCenter = false,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round),
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = formatTimerClock(snapshot.remainingSeconds),
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 54.sp,
                            letterSpacing = (-1).sp,
                            color = PomodoroFocusCream,
                            modifier = Modifier.testTag("pomodoro_countdown_text"),
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${DateKeyHelper.formatSecondsReadable(snapshot.elapsedSeconds)} focused · ${active.plannedSeconds / 60}m plan",
                            style = MaterialTheme.typography.bodySmall,
                            color = PomodoroFocusMuted,
                        )
                    }
                }

                if (active.description.isNotBlank()) {
                    Text(
                        text = active.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PomodoroFocusMuted,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }

            // Minimal Controls Row
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (active.status == TimerStatus.RUNNING) {
                        Button(
                            onClick = onPause,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PomodoroFocusGreen,
                                contentColor = PomodoroFocusBackground,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .testTag("pomodoro_pause_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Pause,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Pause",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    } else {
                        Button(
                            onClick = onResume,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PomodoroFocusGreen,
                                contentColor = PomodoroFocusBackground,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .testTag("pomodoro_resume_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Resume",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { showEndConfirm = true },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, PomodoroFocusTrack),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = PomodoroFocusSurface,
                            contentColor = PomodoroFocusCream,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp)
                            .testTag("pomodoro_end_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "End Session",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }

                Text(
                    text = "Timer stays accurate in the background and while your screen is locked.",
                    style = MaterialTheme.typography.labelSmall,
                    color = PomodoroFocusMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showRestartConfirm) {
        AlertDialog(
            onDismissRequest = { showRestartConfirm = false },
            containerColor = PomodoroFocusSurface,
            titleContentColor = PomodoroFocusCream,
            textContentColor = PomodoroFocusMuted,
            title = { Text("Restart focus session?") },
            text = { Text("Your current timer will reset to the beginning of the ${active.plannedSeconds / 60}m block without saving the partial elapsed time.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRestartConfirm = false
                        onRestart()
                    },
                    modifier = Modifier.testTag("confirm_restart_button"),
                ) {
                    Text("Restart", color = PomodoroFocusGreen)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestartConfirm = false }) {
                    Text("Cancel", color = PomodoroFocusCream)
                }
            },
        )
    }

    if (showEndConfirm) {
        AlertDialog(
            onDismissRequest = { showEndConfirm = false },
            containerColor = PomodoroFocusSurface,
            titleContentColor = PomodoroFocusCream,
            textContentColor = PomodoroFocusMuted,
            title = { Text("End session early?") },
            text = {
                val elapsedText = DateKeyHelper.formatSecondsReadable(snapshot.elapsedSeconds)
                Text(
                    if (snapshot.elapsedSeconds >= 1) {
                        "Only your actual elapsed focus time ($elapsedText) will be recorded as an interrupted session."
                    } else {
                        "Less than 1 second has elapsed, so ending now will discard this session."
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showEndConfirm = false
                        onEndSession()
                    },
                    modifier = Modifier.testTag("confirm_end_session_button"),
                ) {
                    Text("End & Record", color = PomodoroFocusGreen)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndConfirm = false }) {
                    Text("Keep Focusing", color = PomodoroFocusCream)
                }
            },
        )
    }
}

fun formatTimerClock(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val hrs = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return if (hrs > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}
