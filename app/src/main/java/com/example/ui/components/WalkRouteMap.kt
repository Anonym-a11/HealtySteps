package com.example.ui.components

import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.drawable.GradientDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.RoutePoint
import com.example.data.StepMetricsCalculator
import com.example.data.local.WalkSessionEntity
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.io.File

private fun ensureOsmdroidConfigured(context: Context) {
    val config = Configuration.getInstance()
    config.userAgentValue = context.packageName
    val baseDir = File(context.cacheDir, "osmdroid")
    val tileCache = File(baseDir, "tiles")
    if (!tileCache.exists()) tileCache.mkdirs()
    config.osmdroidBasePath = baseDir
    config.osmdroidTileCache = tileCache
}

private fun createDotMarkerDrawable(context: Context, fillHex: Int, borderHex: Int): GradientDrawable {
    val density = context.resources.displayMetrics.density
    val sizePx = (18 * density).toInt()
    val strokePx = (3 * density).toInt()
    return GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setSize(sizePx, sizePx)
        setColor(fillHex)
        setStroke(strokePx, borderHex)
    }
}

@Composable
fun WalkRouteMap(
    routePoints: List<RoutePoint>,
    interactive: Boolean = true,
    emptyMessage: String = stringResource(R.string.walk_summary_no_route),
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val startLabel = stringResource(R.string.walk_summary_start_marker)
    val endLabel = stringResource(R.string.walk_summary_end_marker)

    remember {
        ensureOsmdroidConfigured(context.applicationContext)
        true
    }

    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(interactive)
            isClickable = interactive
            controller.setZoom(16.0)
            // Default center (Istanbul) only shown if completely empty
            controller.setCenter(GeoPoint(41.0082, 28.9784))
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    Box(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        AndroidView(
            factory = {
                if (interactive) {
                    mapView.setOnTouchListener { v, event ->
                        when (event.actionMasked) {
                            android.view.MotionEvent.ACTION_DOWN,
                            android.view.MotionEvent.ACTION_MOVE,
                            -> v.parent?.requestDisallowInterceptTouchEvent(true)
                            android.view.MotionEvent.ACTION_UP,
                            android.view.MotionEvent.ACTION_CANCEL,
                            -> v.parent?.requestDisallowInterceptTouchEvent(false)
                        }
                        false
                    }
                }
                mapView
            },
            update = { view ->
                view.setMultiTouchControls(interactive)
                view.overlays.clear()

                val geoPoints = routePoints.map { GeoPoint(it.latitude, it.longitude) }
                if (geoPoints.size >= 2) {
                    // Casing outline for crisp readability against street tiles
                    val casingLine = Polyline(view).apply {
                        setPoints(geoPoints)
                        outlinePaint.color = AndroidColor.WHITE
                        outlinePaint.strokeWidth = 18f
                        outlinePaint.strokeCap = android.graphics.Paint.Cap.ROUND
                        outlinePaint.strokeJoin = android.graphics.Paint.Join.ROUND
                    }
                    // Main kinetic emerald route line
                    val routeLine = Polyline(view).apply {
                        setPoints(geoPoints)
                        outlinePaint.color = AndroidColor.parseColor("#0D9468")
                        outlinePaint.strokeWidth = 11f
                        outlinePaint.strokeCap = android.graphics.Paint.Cap.ROUND
                        outlinePaint.strokeJoin = android.graphics.Paint.Join.ROUND
                    }
                    view.overlays.add(casingLine)
                    view.overlays.add(routeLine)

                    val startMarker = Marker(view).apply {
                        position = geoPoints.first()
                        title = startLabel
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        icon = createDotMarkerDrawable(
                            context,
                            AndroidColor.parseColor("#0D9468"),
                            AndroidColor.WHITE,
                        )
                    }
                    val endMarker = Marker(view).apply {
                        position = geoPoints.last()
                        title = endLabel
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        icon = createDotMarkerDrawable(
                            context,
                            AndroidColor.parseColor("#EA580C"),
                            AndroidColor.WHITE,
                        )
                    }
                    view.overlays.add(startMarker)
                    view.overlays.add(endMarker)

                    view.post {
                        try {
                            val box = BoundingBox.fromGeoPoints(geoPoints)
                            val paddedBox = box.increaseByScale(1.35f)
                            view.zoomToBoundingBox(paddedBox, false, 64)
                        } catch (_: Exception) {
                            view.controller.setCenter(geoPoints.last())
                            view.controller.setZoom(16.0)
                        }
                    }
                } else if (geoPoints.size == 1) {
                    val point = geoPoints.first()
                    val singleMarker = Marker(view).apply {
                        position = point
                        title = startLabel
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        icon = createDotMarkerDrawable(
                            context,
                            AndroidColor.parseColor("#0D9468"),
                            AndroidColor.WHITE,
                        )
                    }
                    view.overlays.add(singleMarker)
                    view.controller.setZoom(17.0)
                    view.controller.setCenter(point)
                }

                view.invalidate()
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (routePoints.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                tonalElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocationOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = emptyMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
fun WalkSummaryDialog(
    session: WalkSessionEntity,
    onDismiss: () -> Unit,
) {
    val routePoints = remember(session.routeJson) {
        StepMetricsCalculator.decodeRoute(session.routeJson)
    }
    val distanceFormatted = StepMetricsCalculator.formatDoubleKm(session.distanceKm)
    val durationFormatted = StepMetricsCalculator.formatDurationHoursMinutes(session.durationSeconds)
    val speedFormatted = StepMetricsCalculator.formatSpeedKmh(
        session.distanceKm,
        session.durationSeconds,
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 28.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 4.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.walk_summary_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = StepMetricsCalculator.formatSessionDateTime(session.startTimeMillis),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("walk_summary_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_cancel),
                        )
                    }
                }

                // Source badge (GPS vs Step estimate)
                Surface(
                    shape = CircleShape,
                    color = if (session.usedGps) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (session.usedGps) Icons.Rounded.GpsFixed else Icons.Rounded.DirectionsWalk,
                            contentDescription = null,
                            tint = if (session.usedGps) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(
                                if (session.usedGps) {
                                    R.string.walk_summary_source_gps
                                } else {
                                    R.string.walk_summary_source_steps
                                },
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (session.usedGps) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                        )
                    }
                }

                // Route Map
                WalkRouteMap(
                    routePoints = routePoints,
                    interactive = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                        .testTag("walk_summary_map"),
                )

                // Legend when route has start/finish markers
                if (routePoints.size >= 2) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                            Text(
                                text = stringResource(R.string.walk_summary_start_marker),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondary),
                            )
                            Text(
                                text = stringResource(R.string.walk_summary_end_marker),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Primary Highlights: Distance (km) & Duration (hours/mins)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SummaryHighlightCard(
                        icon = Icons.Rounded.Route,
                        label = stringResource(R.string.walk_summary_distance),
                        value = "$distanceFormatted km",
                        accentColor = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    SummaryHighlightCard(
                        icon = Icons.Rounded.Timer,
                        label = stringResource(R.string.walk_summary_duration),
                        value = durationFormatted,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                }

                // Secondary Metrics: Steps, Calories, Avg Speed
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SummaryCompactCard(
                        icon = Icons.Rounded.DirectionsWalk,
                        label = stringResource(R.string.walk_summary_steps),
                        value = StepMetricsCalculator.formatStepCount(session.steps),
                        accentColor = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    SummaryCompactCard(
                        icon = Icons.Rounded.LocalFireDepartment,
                        label = stringResource(R.string.walk_summary_calories),
                        value = "${session.caloriesKcal} kcal",
                        accentColor = MaterialTheme.colorScheme.secondary,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    SummaryCompactCard(
                        icon = Icons.Rounded.Speed,
                        label = stringResource(R.string.walk_summary_pace),
                        value = "$speedFormatted km/sa",
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onDismiss,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("walk_summary_done_button"),
                ) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.walk_summary_done))
                }
            }
        }
    }
}

@Composable
private fun SummaryHighlightCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    accentColor: androidx.compose.ui.graphics.Color,
    containerColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(containerColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SummaryCompactCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    accentColor: androidx.compose.ui.graphics.Color,
    containerColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(containerColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
