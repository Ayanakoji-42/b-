package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.repository.ConsistencyChartPoint
import com.example.data.repository.DateKeyHelper
import com.example.data.repository.DayConsistencyPoint
import com.example.ui.theme.LocalConsistencyTokens
import com.example.ui.theme.LocalReducedMotion
import kotlin.math.abs
import kotlin.math.max

/**
 * Unified calm card container with warm off-white / muted charcoal fill,
 * restrained corner radius, 1.dp hairline border, and zero heavy drop shadows.
 */
@Composable
fun CalmCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    cornerRadius: Dp = 16.dp,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun CalmPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    content: (@Composable () -> Unit)? = null,
) {
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.98f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "btn_scale",
    )

    Button(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
    ) {
        if (content != null) {
            content()
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
fun CalmSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: (@Composable () -> Unit)? = null,
) {
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && !reducedMotion) 0.98f else 1f,
        animationSpec = tween(durationMillis = 90),
        label = "sec_btn_scale",
    )

    OutlinedButton(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
    ) {
        if (content != null) {
            content()
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@Composable
fun CalmTonalBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        modifier = modifier,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

/**
 * Green daily focus progress ring over a muted neutral track.
 */
@Composable
fun CalmFocusProgressRing(
    progress: Float,
    minutesLogged: Int,
    goalMinutes: Int,
    modifier: Modifier = Modifier,
    ringSize: Dp = 108.dp,
) {
    val consistency = LocalConsistencyTokens.current
    val reducedMotion = LocalReducedMotion.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else 560,
            easing = FastOutSlowInEasing,
        ),
        label = "focus_ring_progress",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(ringSize),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 9.5.dp.toPx()
            drawArc(
                color = consistency.empty,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
            if (animatedProgress > 0f) {
                drawArc(
                    color = consistency.primaryGreen,
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${minutesLogged}m",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "of ${goalMinutes}m",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Smooth flowing green line graph for the Today dashboard (no square grids or heatmaps).
 */
@Composable
fun ConsistencyTrendGraphCard(
    days: List<DayConsistencyPoint>,
    goalMinutes: Int,
    modifier: Modifier = Modifier,
) {
    val consistency = LocalConsistencyTokens.current
    val reducedMotion = LocalReducedMotion.current
    val avgMinutes = if (days.isNotEmpty()) days.sumOf { it.minutes } / days.size else 0
    val peakMinutes = days.maxOfOrNull { it.minutes } ?: 0
    val maxScale = max(goalMinutes, peakMinutes).coerceAtLeast(30).toFloat()

    val reveal by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else 620,
            easing = FastOutSlowInEasing,
        ),
        label = "graph_reveal",
    )

    CalmCard(
        modifier = modifier.testTag("consistency_graph_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "14-Day Consistency",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Recorded focus vs. ${goalMinutes}m daily goal",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Avg ${avgMinutes}m",
                    style = MaterialTheme.typography.labelLarge,
                    color = consistency.primaryGreen,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Peak ${peakMinutes}m",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 8.dp)
                .height(136.dp),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val chartW = size.width
                val chartH = size.height
                val topPad = 10.dp.toPx()
                val bottomPad = 8.dp.toPx()
                val usableH = (chartH - topPad - bottomPad).coerceAtLeast(1f)
                val baselineY = topPad + usableH

                listOf(0.25f, 0.5f, 0.75f).forEach { fraction ->
                    val y = topPad + usableH * fraction
                    drawLine(
                        color = consistency.gridLine.copy(alpha = 0.75f),
                        start = Offset(0f, y),
                        end = Offset(chartW, y),
                        strokeWidth = 0.8.dp.toPx(),
                    )
                }

                drawLine(
                    color = consistency.gridLine,
                    start = Offset(0f, baselineY),
                    end = Offset(chartW, baselineY),
                    strokeWidth = 1.dp.toPx(),
                )

                val goalY = topPad + usableH * (1f - (goalMinutes.toFloat() / maxScale).coerceIn(0f, 1f))
                drawLine(
                    color = consistency.axisLabel.copy(alpha = 0.55f),
                    start = Offset(0f, goalY),
                    end = Offset(chartW, goalY),
                    strokeWidth = 1.1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f),
                )

                if (days.isNotEmpty()) {
                    val stepX = if (days.size > 1) chartW / (days.size - 1) else chartW
                    val points = days.mapIndexed { idx, point ->
                        val x = idx * stepX
                        val ratio = (point.minutes.toFloat() / maxScale).coerceIn(0f, 1f) * reveal
                        val y = topPad + usableH * (1f - ratio)
                        Offset(x, y)
                    }

                    val linePath = buildSmoothSplinePath(points, baselineY)

                    val fillPath = Path().apply {
                        addPath(linePath)
                        lineTo(points.last().x, baselineY)
                        lineTo(points.first().x, baselineY)
                        close()
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                consistency.primaryGreen.copy(alpha = 0.18f),
                                consistency.subtleGreenSurface.copy(alpha = 0.01f),
                            ),
                            startY = topPad,
                            endY = baselineY,
                        ),
                    )

                    drawPath(
                        path = linePath,
                        color = consistency.primaryGreen,
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )

                    points.forEachIndexed { idx, pt ->
                        val active = days[idx].minutes > 0
                        val metGoal = days[idx].minutes >= goalMinutes
                        drawCircle(
                            color = when {
                                metGoal -> consistency.high
                                active -> consistency.primaryGreen
                                else -> consistency.empty
                            },
                            radius = if (idx == points.lastIndex) 4.2.dp.toPx() else 2.6.dp.toPx(),
                            center = pt,
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "14d ago",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "7d ago",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Today",
                style = MaterialTheme.typography.labelSmall,
                color = consistency.primaryGreen,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/**
 * Interactive smooth green line chart for the dedicated Consistency Analytics screen.
 * Supports tapping points to inspect exact date/period and recorded minutes, without distorting values.
 */
@Composable
fun InteractiveConsistencyLineChart(
    points: List<ConsistencyChartPoint>,
    goalReferenceMinutes: Int?,
    modifier: Modifier = Modifier,
) {
    val consistency = LocalConsistencyTokens.current
    val reducedMotion = LocalReducedMotion.current
    var selectedIndex by remember(points) {
        mutableStateOf(
            points.indexOfLast { !it.isBeforeRecordedHistory }.takeIf { it >= 0 },
        )
    }

    val maxMinutes = (points.maxOfOrNull { it.minutes } ?: 0)
        .let { max(it, goalReferenceMinutes ?: 0) }
        .coerceAtLeast(30)

    val reveal by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else 480,
            easing = FastOutSlowInEasing,
        ),
        label = "analytics_reveal",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        val activePoint = selectedIndex?.let { points.getOrNull(it) }
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (activePoint != null) {
                    Column {
                        Text(
                            text = activePoint.detailDateLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = when {
                                activePoint.isBeforeRecordedHistory -> "No tracking history for this earlier period"
                                activePoint.sessionsCount > 0 -> "${activePoint.sessionsCount} session(s) recorded"
                                else -> "0 sessions recorded"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = if (activePoint.isBeforeRecordedHistory) {
                            "—"
                        } else {
                            DateKeyHelper.formatMinutesCompact(activePoint.minutes)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = consistency.primaryGreen,
                        fontWeight = FontWeight.SemiBold,
                    )
                } else {
                    Text(
                        text = "Tap any point along the line to inspect date & focus duration",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(185.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left Y-axis labels
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(end = 8.dp, top = 8.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = DateKeyHelper.formatMinutesCompact(maxMinutes),
                    style = MaterialTheme.typography.labelSmall,
                    color = consistency.axisLabel,
                )
                Text(
                    text = DateKeyHelper.formatMinutesCompact(maxMinutes / 2),
                    style = MaterialTheme.typography.labelSmall,
                    color = consistency.axisLabel,
                )
                Text(
                    text = "0m",
                    style = MaterialTheme.typography.labelSmall,
                    color = consistency.axisLabel,
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(points) {
                            detectTapGestures { offset ->
                                if (points.isEmpty()) return@detectTapGestures
                                val stepX = if (points.size > 1) size.width.toFloat() / (points.size - 1) else size.width.toFloat()
                                var nearestIdx = 0
                                var minDist = Float.MAX_VALUE
                                points.forEachIndexed { idx, _ ->
                                    val x = if (points.size > 1) idx * stepX else size.width / 2f
                                    val dist = abs(offset.x - x)
                                    if (dist < minDist) {
                                        minDist = dist
                                        nearestIdx = idx
                                    }
                                }
                                selectedIndex = nearestIdx
                            }
                        },
                ) {
                    val chartW = size.width
                    val chartH = size.height
                    val topPad = 12.dp.toPx()
                    val bottomPad = 12.dp.toPx()
                    val usableH = (chartH - topPad - bottomPad).coerceAtLeast(1f)
                    val baselineY = topPad + usableH

                    // Subtle grey gridlines
                    listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { fraction ->
                        val y = topPad + usableH * fraction
                        drawLine(
                            color = consistency.gridLine.copy(alpha = if (fraction == 1f) 1f else 0.65f),
                            start = Offset(0f, y),
                            end = Offset(chartW, y),
                            strokeWidth = if (fraction == 1f) 1.dp.toPx() else 0.8.dp.toPx(),
                        )
                    }

                    if (goalReferenceMinutes != null && goalReferenceMinutes > 0 && goalReferenceMinutes <= maxMinutes) {
                        val goalY = topPad + usableH * (1f - (goalReferenceMinutes.toFloat() / maxMinutes.toFloat()))
                        drawLine(
                            color = consistency.axisLabel.copy(alpha = 0.5f),
                            start = Offset(0f, goalY),
                            end = Offset(chartW, goalY),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f),
                        )
                    }

                    if (points.isNotEmpty()) {
                        val stepX = if (points.size > 1) chartW / (points.size - 1) else chartW
                        val offsets = points.mapIndexed { idx, pt ->
                            val x = if (points.size > 1) idx * stepX else chartW / 2f
                            val ratio = (pt.minutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f) * reveal
                            val y = topPad + usableH * (1f - ratio)
                            Offset(x, y)
                        }

                        if (offsets.size >= 2) {
                            val linePath = buildSmoothSplinePath(offsets, baselineY)
                            val fillPath = Path().apply {
                                addPath(linePath)
                                lineTo(offsets.last().x, baselineY)
                                lineTo(offsets.first().x, baselineY)
                                close()
                            }

                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        consistency.primaryGreen.copy(alpha = 0.22f),
                                        consistency.subtleGreenSurface.copy(alpha = 0.02f),
                                    ),
                                    startY = topPad,
                                    endY = baselineY,
                                ),
                            )

                            drawPath(
                                path = linePath,
                                color = consistency.primaryGreen,
                                style = Stroke(
                                    width = 2.6.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round,
                                ),
                            )
                        }

                        val showAllDots = points.size <= 31
                        offsets.forEachIndexed { idx, pt ->
                            val isSelected = idx == selectedIndex
                            val hasActivity = points[idx].minutes > 0
                            if (isSelected) {
                                drawLine(
                                    color = consistency.primaryGreen.copy(alpha = 0.35f),
                                    start = Offset(pt.x, topPad),
                                    end = Offset(pt.x, baselineY),
                                    strokeWidth = 1.2.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
                                )
                                drawCircle(
                                    color = consistency.primaryGreen.copy(alpha = 0.22f),
                                    radius = 9.dp.toPx(),
                                    center = pt,
                                )
                                drawCircle(
                                    color = consistency.high,
                                    radius = 4.6.dp.toPx(),
                                    center = pt,
                                )
                            } else if (showAllDots || hasActivity) {
                                drawCircle(
                                    color = if (hasActivity) consistency.primaryGreen else consistency.empty,
                                    radius = if (hasActivity) 2.8.dp.toPx() else 2.dp.toPx(),
                                    center = pt,
                                )
                            }
                        }
                    }
                }
            }
        }

        // X-axis boundary + midpoint labels
        if (points.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 38.dp, top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = points.first().axisLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = consistency.axisLabel,
                )
                if (points.size >= 3) {
                    Text(
                        text = points[points.size / 2].axisLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = consistency.axisLabel,
                    )
                }
                Text(
                    text = points.last().axisLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = consistency.primaryGreen,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

/**
 * Clamped Catmull-Rom-style smooth cubic Bezier curve that never overshoots below baseline
 * or distorts actual values.
 */
fun buildSmoothSplinePath(
    points: List<Offset>,
    baselineY: Float,
): Path {
    return Path().apply {
        if (points.isEmpty()) return@apply
        moveTo(points.first().x, points.first().y)
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val curr = points[i]
            val midX = (prev.x + curr.x) / 2f
            cubicTo(
                midX,
                prev.y.coerceAtMost(baselineY),
                midX,
                curr.y.coerceAtMost(baselineY),
                curr.x,
                curr.y.coerceAtMost(baselineY),
            )
        }
    }
}

@Composable
fun CalmSegmentedBar(
    productiveRatio: Float,
    neutralRatio: Float,
    distractionRatio: Float,
    modifier: Modifier = Modifier,
) {
    val consistency = LocalConsistencyTokens.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(9.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(consistency.empty),
    ) {
        if (productiveRatio > 0f) {
            Box(
                modifier = Modifier
                    .weight(productiveRatio.coerceAtLeast(0.02f))
                    .fillMaxHeight()
                    .background(consistency.primaryGreen),
            )
        }
        if (neutralRatio > 0f) {
            Box(
                modifier = Modifier
                    .weight(neutralRatio.coerceAtLeast(0.02f))
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)),
            )
        }
        if (distractionRatio > 0f) {
            Box(
                modifier = Modifier
                    .weight(distractionRatio.coerceAtLeast(0.02f))
                    .fillMaxHeight()
                    .background(consistency.distractionTone),
            )
        }
    }
}

@Composable
fun <T> CalmSegmentedSelector(
    options: List<T>,
    selectedOption: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "segment",
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { option ->
                val selected = option == selectedOption
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                Color.Transparent
                            },
                        )
                        .then(
                            if (selected) {
                                Modifier.border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(9.dp),
                                )
                            } else {
                                Modifier
                            },
                        )
                        .clickable { onSelect(option) }
                        .testTag("${testTagPrefix}_${labelFor(option).lowercase().replace(' ', '_')}"),
                ) {
                    Text(
                        text = labelFor(option),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}
