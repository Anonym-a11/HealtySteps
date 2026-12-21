package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SensorSourceType
import com.example.data.StepMetricsCalculator
import com.example.ui.PedometerUiState
import com.example.ui.components.ManualStepsDialog
import com.example.ui.components.MetricStatCard
import com.example.ui.components.StepProgressRing
import com.example.ui.components.WalkRouteMap

@Composable
fun TodayScreen(
    uiState: PedometerUiState,
    onTogglePause: () -> Unit,
    onAddManualSteps: (Int) -> Unit,
    onRequestPermission: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onStartSession: () -> Unit,
    onStopAndSaveSession: () -> Unit,
    onCancelSession: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showManualDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background,
                    ),
                ),
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            item {
                TodayHeader(
                    dateText = StepMetricsCalculator.formatHeaderDate(uiState.todayKey),
                    uiState = uiState,
                )
            }

            // Runtime permission banner (only on API 29+ when not granted)
            item {
                AnimatedVisibility(
                    visible = !uiState.hasActivityPermission,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    PermissionRequestCard(onGrantClick = onRequestPermission)
                }
            }

            // Unavailable sensor info banner
            if (uiState.sensorSource == SensorSourceType.UNAVAILABLE && uiState.hasActivityPermission) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sensors,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                text = stringResource(R.string.sensor_unavailable_tip),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }

            // Hero Step Counter Card
            item {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        StepProgressRing(
                            steps = uiState.todaySteps,
                            goalSteps = uiState.settings.dailyGoal,
                            progress = uiState.goalProgress,
                            percentage = uiState.goalPercentage,
                            isGoalReached = uiState.isGoalReached,
                            isPaused = uiState.settings.isTrackingPaused,
                            modifier = Modifier
                                .widthIn(max = 264.dp)
                                .fillMaxWidth(),
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = stringResource(
                                R.string.today_goal_label,
                                StepMetricsCalculator.formatStepCount(uiState.settings.dailyGoal),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            FilledTonalButton(
                                onClick = onTogglePause,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("toggle_tracking_button"),
                                shape = CircleShape,
                            ) {
                                Icon(
                                    imageVector = if (uiState.settings.isTrackingPaused) {
                                        Icons.Rounded.PlayArrow
                                    } else {
                                        Icons.Rounded.Pause
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(
                                        if (uiState.settings.isTrackingPaused) {
                                            R.string.action_resume
                                        } else {
                                            R.string.action_pause
                                        },
                                    ),
                                    maxLines = 1,
                                )
                            }

                            Button(
                                onClick = { showManualDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("add_manual_steps_button"),
                                shape = CircleShape,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.action_add_steps),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // Three Metric Cards: Distance, Calories, Active Time
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MetricStatCard(
                        icon = Icons.Rounded.Route,
                        label = stringResource(R.string.metric_distance),
                        value = uiState.todayDistanceFormatted,
                        unit = "km",
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    MetricStatCard(
                        icon = Icons.Rounded.LocalFireDepartment,
                        label = stringResource(R.string.metric_calories),
                        value = uiState.todayCaloriesFormatted,
                        unit = "kcal",
                        accentColor = MaterialTheme.colorScheme.secondary,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    MetricStatCard(
                        icon = Icons.Rounded.Timer,
                        label = stringResource(R.string.metric_duration),
                        value = uiState.todayActiveMinutes.toString(),
                        unit = "dk",
                        accentColor = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Timed Walk Session Card
            item {
                WalkSessionCard(
                    uiState = uiState,
                    onRequestLocationPermission = onRequestLocationPermission,
                    onStart = onStartSession,
                    onStopAndSave = onStopAndSaveSession,
                    onCancel = onCancelSession,
                )
            }

            // Mini 7-Day Strip
            item {
                MiniWeekStripCard(
                    uiState = uiState,
                    onSeeAllClick = onOpenHistory,
                )
            }

            item { Spacer(modifier = Modifier.height(76.dp)) }
        }
    }

    if (showManualDialog) {
        ManualStepsDialog(
            onDismiss = { showManualDialog = false },
            onAddSteps = onAddManualSteps,
        )
    }
}

@Composable
private fun TodayHeader(
    dateText: String,
    uiState: PedometerUiState,
) {
    val (statusText, statusBg, statusFg) = when {
        !uiState.hasActivityPermission -> Triple(
            stringResource(R.string.status_sensor_permission),
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
        uiState.settings.isTrackingPaused -> Triple(
            stringResource(R.string.status_sensor_paused),
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        uiState.sensorSource == SensorSourceType.STEP_COUNTER -> Triple(
            stringResource(R.string.status_sensor_active),
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
        uiState.sensorSource == SensorSourceType.STEP_DETECTOR -> Triple(
            stringResource(R.string.status_sensor_detector),
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
        uiState.sensorSource == SensorSourceType.ACCELEROMETER -> Triple(
            stringResource(R.string.status_sensor_accel),
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
        )
        else -> Triple(
            stringResource(R.string.status_sensor_unavailable),
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            val firstName = uiState.settings.userName.trim().substringBefore(" ")
            Text(
                text = if (uiState.settings.isRegisteredLocally && firstName.isNotBlank()) {
                    stringResource(R.string.profile_greeting, firstName)
                } else {
                    stringResource(R.string.today_title)
                },
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = dateText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Surface(
            shape = CircleShape,
            color = statusBg,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusFg),
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = statusFg,
                )
            }
        }
    }
}

@Composable
private fun PermissionRequestCard(onGrantClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = stringResource(R.string.permission_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Text(
                text = stringResource(R.string.permission_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.9f),
            )
            Button(
                onClick = onGrantClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("grant_permission_button"),
            ) {
                Text(stringResource(R.string.permission_grant))
            }
        }
    }
}

@Composable
private fun WalkSessionCard(
    uiState: PedometerUiState,
    onRequestLocationPermission: () -> Unit,
    onStart: () -> Unit,
    onStopAndSave: () -> Unit,
    onCancel: () -> Unit,
) {
    val session = uiState.activeSession

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (!session.isActive) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_walk_banner_1797875989166),
                        contentDescription = stringResource(R.string.cd_walk_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                    ),
                                ),
                            ),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DirectionsRun,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.session_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    if (session.isActive) {
                        val (gpsLabel, gpsBg, gpsFg) = when {
                            !uiState.hasLocationPermission -> Triple(
                                stringResource(R.string.walk_gps_off),
                                MaterialTheme.colorScheme.surfaceVariant,
                                MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            session.isGpsReceiving -> Triple(
                                stringResource(R.string.walk_gps_active),
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            else -> Triple(
                                stringResource(R.string.walk_gps_waiting),
                                MaterialTheme.colorScheme.secondaryContainer,
                                MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = gpsBg,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GpsFixed,
                                    contentDescription = null,
                                    tint = gpsFg,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = gpsLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = gpsFg,
                                )
                            }
                        }
                    }
                }

                if (!session.isActive) {
                    Text(
                        text = stringResource(R.string.location_perm_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    if (!uiState.hasLocationPermission) {
                        OutlinedButton(
                            onClick = onRequestLocationPermission,
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("grant_location_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.location_perm_grant))
                        }
                    }

                    Button(
                        onClick = onStart,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("start_walk_session_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.walk_start_btn))
                    }
                } else {
                    if (uiState.hasLocationPermission) {
                        WalkRouteMap(
                            routePoints = session.routePoints,
                            interactive = false,
                            emptyMessage = stringResource(R.string.walk_gps_waiting),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(156.dp)
                                .testTag("active_walk_map"),
                        )
                    }

                    val liveDistanceKm = if (session.routePoints.size >= 2 && session.gpsDistanceKm > 0.001) {
                        session.gpsDistanceKm
                    } else {
                        StepMetricsCalculator.distanceKm(
                            session.currentSteps,
                            uiState.settings.strideLengthCm,
                        )
                    }
                    val liveCalories = (liveDistanceKm * uiState.settings.weightKg * 0.62).toInt()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column {
                            Text(
                                text = StepMetricsCalculator.formatElapsedTimer(session.elapsedSeconds),
                                style = MaterialTheme.typography.displayMedium.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(
                                    R.string.session_steps_short,
                                    StepMetricsCalculator.formatStepCount(session.currentSteps),
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = stringResource(
                                    R.string.unit_km,
                                    StepMetricsCalculator.formatDoubleKm(liveDistanceKm),
                                ),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.unit_kcal, liveCalories.toString()),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onCancel,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("cancel_walk_session_button"),
                        ) {
                            Text(stringResource(R.string.session_cancel))
                        }
                        Button(
                            onClick = onStopAndSave,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                            ),
                            modifier = Modifier
                                .weight(1.5f)
                                .height(48.dp)
                                .testTag("stop_walk_session_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.walk_finish_btn))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniWeekStripCard(
    uiState: PedometerUiState,
    onSeeAllClick: () -> Unit,
) {
    val week = uiState.lastSevenDays
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSeeAllClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.week_mini_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                TextButton(
                    onClick = onSeeAllClick,
                    modifier = Modifier.testTag("see_all_history_button"),
                ) {
                    Text(stringResource(R.string.week_mini_see_all))
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                week.forEach { day ->
                    val isToday = day.date == uiState.todayKey
                    val ratio = if (day.goalSteps > 0) {
                        (day.steps.toFloat() / day.goalSteps.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    val met = day.steps >= day.goalSteps && day.goalSteps > 0

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(14.dp)
                                .height(48.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            if (ratio > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height((48f * ratio.coerceAtLeast(0.14f)).dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(
                                            when {
                                                met -> MaterialTheme.colorScheme.primary
                                                isToday -> MaterialTheme.colorScheme.secondary
                                                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                            },
                                        ),
                                )
                            }
                        }
                        Text(
                            text = StepMetricsCalculator.formatShortDayLabel(day.date),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (isToday) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
    }
}
