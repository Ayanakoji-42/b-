package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.repository.DayConsistencyPoint
import com.example.ui.theme.LocalConsistencyTokens
import com.example.ui.theme.LocalReducedMotion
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
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
        )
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
            durationMillis = if (reducedMotion) 0 else 580,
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
 * Neutral card surface housing the green-themed 14-day consistency trend graph.
 * Gridlines, axes, and secondary text stay neutral grey; data curves, bars, and markers stay green.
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
            durationMillis = if (reducedMotion) 0 else 650,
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
                    text = "14-Day Consistency Graph",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Productive minutes vs. ${goalMinutes}m goal",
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
                .height(142.dp),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val chartW = size.width
                val chartH = size.height
                val topPad = 10.dp.toPx()
                val bottomPad = 8.dp.toPx()
                val usableH = (chartH - topPad - bottomPad).coerceAtLeast(1f)
                val baselineY = topPad + usableH

                // Subtle neutral grey horizontal gridlines
                listOf(0.25f, 0.5f, 0.75f).forEach { fraction ->
                    val y = topPad + usableH * fraction
                    drawLine(
                        color = consistency.gridLine.copy(alpha = 0.75f),
                        start = Offset(0f, y),
                        end = Offset(chartW, y),
                        strokeWidth = 0.8.dp.toPx(),
                    )
                }

                // Neutral grey baseline axis
                drawLine(
                    color = consistency.gridLine,
                    start = Offset(0f, baselineY),
                    end = Offset(chartW, baselineY),
                    strokeWidth = 1.dp.toPx(),
                )

                // Neutral grey dashed goal line
                val goalY = topPad + usableH * (1f - (goalMinutes.toFloat() / maxScale).coerceIn(0f, 1f))
                drawLine(
                    color = consistency.axisLabel.copy(alpha = 0.6f),
                    start = Offset(0f, goalY),
                    end = Offset(chartW, goalY),
                    strokeWidth = 1.2.dp.toPx(),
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

                    // Restrained green activity bars
                    val barWidth = (stepX * 0.28f).coerceIn(4.dp.toPx(), 10.dp.toPx())
                    points.forEachIndexed { idx, pt ->
                        if (days[idx].minutes > 0) {
                            drawLine(
                                color = consistency.low.copy(alpha = 0.75f),
                                start = Offset(pt.x, baselineY),
                                end = Offset(pt.x, pt.y),
                                strokeWidth = barWidth,
                                cap = StrokeCap.Round,
                            )
                        }
                    }

                    // Smooth natural sage green curve
                    val linePath = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        for (i in 1 until points.size) {
                            val prev = points[i - 1]
                            val curr = points[i]
                            val midX = (prev.x + curr.x) / 2f
                            cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                        }
                    }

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
                                consistency.primaryGreen.copy(alpha = 0.20f),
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
                            width = 2.4.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )

                    // Achievement & activity dots
                    points.forEachIndexed { idx, pt ->
                        val active = days[idx].minutes > 0
                        val metGoal = days[idx].minutes >= goalMinutes
                        drawCircle(
                            color = when {
                                metGoal -> consistency.high
                                active -> consistency.primaryGreen
                                else -> consistency.empty
                            },
                            radius = if (idx == points.lastIndex) 4.5.dp.toPx() else 2.8.dp.toPx(),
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
 * Neutral card surface housing the 28-day green consistency heatmap grid.
 */
@Composable
fun ConsistencyMapCard(
    days: List<DayConsistencyPoint>,
    consistencyPercent: Int,
    consistentDays: Int,
    modifier: Modifier = Modifier,
) {
    val consistency = LocalConsistencyTokens.current

    CalmCard(
        modifier = modifier.testTag("consistency_map_card"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "28-Day Consistency Map",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "$consistentDays of last 14 days consistent",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            CalmTonalBadge(
                text = "$consistencyPercent%",
                containerColor = consistency.subtleGreenSurface,
                contentColor = consistency.high,
            )
        }

        val rows = days.chunked(7)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            rows.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    week.forEach { day ->
                        val cellColor = when {
                            day.minutes <= 0 -> consistency.empty
                            day.ratio < 0.5f -> consistency.low
                            day.ratio < 1f -> consistency.moderate
                            else -> consistency.high
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1.45f)
                                .clip(RoundedCornerShape(5.dp))
                                .background(cellColor),
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MapLegendItem(color = consistency.empty, label = "None")
            MapLegendItem(color = consistency.low, label = "Low")
            MapLegendItem(color = consistency.moderate, label = "Moderate")
            MapLegendItem(color = consistency.high, label = "Goal")
        }
    }
}

@Composable
private fun MapLegendItem(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
