package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.StepMetricsCalculator
import com.example.data.local.DailyStepEntity
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

@Composable
fun StepProgressRing(
    steps: Int,
    goalSteps: Int,
    progress: Float,
    percentage: Int,
    isGoalReached: Boolean,
    isPaused: Boolean,
    modifier: Modifier = Modifier,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "step_ring_progress",
    )

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val tickColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val startGlow = if (isPaused) {
        MaterialTheme.colorScheme.outline
    } else if (isGoalReached) {
        primaryColor
    } else {
        primaryColor
    }
    val endGlow = if (isPaused) {
        MaterialTheme.colorScheme.outlineVariant
    } else if (isGoalReached) {
        secondaryColor
    } else {
        primaryColor.copy(alpha = 0.72f)
    }

    val ringDescription = stringResource(R.string.cd_step_ring)

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .semantics { contentDescription = "$ringDescription: $steps / $goalSteps" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 22.dp.toPx()
            val inset = strokePx / 2f + 16.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)
            val startAngle = 140f
            val sweepTotal = 260f

            // Subtle watch dial ticks outside the arc
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension / 2f - 4.dp.toPx()
            val innerTickR = outerR - 5.dp.toPx()
            val tickCount = 26
            for (i in 0..tickCount) {
                val frac = i.toFloat() / tickCount.toFloat()
                val angleDeg = startAngle + sweepTotal * frac
                val angleRad = Math.toRadians(angleDeg.toDouble())
                val isMajor = i % 5 == 0
                val rIn = if (isMajor) innerTickR - 3.dp.toPx() else innerTickR
                val p1 = Offset(
                    center.x + (outerR * cos(angleRad)).toFloat(),
                    center.y + (outerR * sin(angleRad)).toFloat(),
                )
                val p2 = Offset(
                    center.x + (rIn * cos(angleRad)).toFloat(),
                    center.y + (rIn * sin(angleRad)).toFloat(),
                )
                drawLine(
                    color = if (frac <= animatedProgress && !isPaused) primaryColor.copy(alpha = 0.8f) else tickColor,
                    start = p1,
                    end = p2,
                    strokeWidth = if (isMajor) 2.5.dp.toPx() else 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Background arc track
            drawArc(
                color = trackColor,
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Active progress arc
            if (animatedProgress > 0.005f) {
                val sweep = sweepTotal * animatedProgress
                drawArc(
                    brush = Brush.sweepGradient(
                        0f to endGlow,
                        0.5f to startGlow,
                        1f to endGlow,
                        center = center,
                    ),
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )

                // Bright indicator knob at tip of progress arc
                val endAngleRad = Math.toRadians((startAngle + sweep).toDouble())
                val arcRadius = arcSize.width / 2f
                val tipCenter = Offset(
                    center.x + (arcRadius * cos(endAngleRad)).toFloat(),
                    center.y + (arcRadius * sin(endAngleRad)).toFloat(),
                )
                drawCircle(
                    color = Color.White,
                    radius = strokePx * 0.24f,
                    center = tipCenter,
                )
            }
        }

        // Center content
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp),
        ) {
            Icon(
                imageVector = if (isGoalReached) Icons.Rounded.CheckCircle else Icons.Rounded.DirectionsWalk,
                contentDescription = null,
                tint = if (isPaused) MaterialTheme.colorScheme.onSurfaceVariant else primaryColor,
                modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = StepMetricsCalculator.formatStepCount(steps),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFeatureSettings = "tnum",
                    fontSize = if (steps >= 100_000) 40.sp else 52.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = stringResource(R.string.today_steps_unit),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = CircleShape,
                color = if (isGoalReached) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
            ) {
                Text(
                    text = "%$percentage",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (isGoalReached) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (isGoalReached) {
                    stringResource(R.string.today_goal_reached)
                } else {
                    stringResource(
                        R.string.today_remaining,
                        StepMetricsCalculator.formatStepCount((goalSteps - steps).coerceAtLeast(0)),
                    )
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (isGoalReached) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun MetricStatCard(
    icon: ImageVector,
    label: String,
    value: String,
    unit: String,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(containerColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    if (unit.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = unit,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun StepBarChart(
    days: List<DailyStepEntity>,
    goalSteps: Int,
    selectedIndex: Int?,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val mutedBar = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
    val trackBar = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    val goalLineColor = MaterialTheme.colorScheme.outline

    val maxSteps = remember(days, goalSteps) {
        val peak = days.maxOfOrNull { it.steps } ?: 0
        max(max(peak, goalSteps), 1_000) * 1.12f
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .pointerInput(days.size) {
                    detectTapGestures { offset ->
                        if (days.isNotEmpty()) {
                            val slotWidth = size.width.toFloat() / days.size.toFloat()
                            val idx = (offset.x / slotWidth).toInt().coerceIn(0, days.lastIndex)
                            onSelectIndex(idx)
                        }
                    }
                },
        ) {
            if (days.isEmpty()) return@Canvas
            val count = days.size
            val slotWidth = size.width / count
            val barWidth = (slotWidth * if (count <= 7) 0.56f else 0.64f).coerceAtLeast(4.dp.toPx())
            val topPad = 10.dp.toPx()
            val bottomPad = 6.dp.toPx()
            val chartHeight = size.height - topPad - bottomPad

            // Dashed goal line
            val goalRatio = (goalSteps.toFloat() / maxSteps).coerceIn(0f, 1f)
            val goalY = topPad + chartHeight * (1f - goalRatio)
            drawLine(
                color = goalLineColor,
                start = Offset(0f, goalY),
                end = Offset(size.width, goalY),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
            )

            days.forEachIndexed { index, entity ->
                val xCenter = slotWidth * index + slotWidth / 2f
                val left = xCenter - barWidth / 2f

                // Subtle background slot bar
                drawRoundRect(
                    color = trackBar,
                    topLeft = Offset(left, topPad),
                    size = Size(barWidth, chartHeight),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )

                if (entity.steps > 0) {
                    val ratio = (entity.steps.toFloat() / maxSteps).coerceIn(0.03f, 1f)
                    val barHeight = chartHeight * ratio
                    val top = topPad + (chartHeight - barHeight)
                    val goalMet = entity.steps >= entity.goalSteps && entity.goalSteps > 0
                    val isSelected = selectedIndex == index
                    val fillColor = when {
                        isSelected -> secondaryColor
                        goalMet -> primaryColor
                        else -> mutedBar
                    }
                    drawRoundRect(
                        color = fillColor,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // X-axis labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (days.size <= 7) {
                days.forEachIndexed { idx, entity ->
                    val isSelected = selectedIndex == idx
                    Text(
                        text = StepMetricsCalculator.formatShortDayLabel(entity.date),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectIndex(idx) }
                            .padding(vertical = 4.dp),
                    )
                }
            } else {
                // Sparse labels for 30-day chart to stay crisp & readable
                val indices = listOf(0, days.size / 4, days.size / 2, (days.size * 3) / 4, days.lastIndex)
                    .distinct()
                indices.forEach { idx ->
                    val entity = days[idx]
                    Text(
                        text = StepMetricsCalculator.formatDayNumber(entity.date),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManualStepsDialog(
    onDismiss: () -> Unit,
    onAddSteps: (Int) -> Unit,
) {
    var inputText by remember { mutableStateOf("1000") }
    var isError by remember { mutableStateOf(false) }
    val presets = listOf(250, 500, 1_000, 2_500)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.manual_dialog_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.manual_dialog_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { raw ->
                        val digitsOnly = raw.filter { it.isDigit() }.take(5)
                        inputText = digitsOnly
                        isError = false
                    },
                    label = { Text(stringResource(R.string.manual_input_label)) },
                    singleLine = true,
                    isError = isError,
                    supportingText = if (isError) {
                        { Text(stringResource(R.string.manual_invalid)) }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_steps_input"),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = inputText == preset.toString(),
                            onClick = {
                                inputText = preset.toString()
                                isError = false
                            },
                            label = { Text("+${StepMetricsCalculator.formatStepCount(preset)}") },
                        )
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = inputText.toIntOrNull()
                    if (value == null || value !in 1..50_000) {
                        isError = true
                    } else {
                        onAddSteps(value)
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("manual_steps_confirm_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
    )
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmText: String,
    isDestructive: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                colors = if (isDestructive) {
                    androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    )
                } else {
                    androidx.compose.material3.ButtonDefaults.buttonColors()
                },
            ) {
                Text(confirmText)
            }
        },
    )
}
