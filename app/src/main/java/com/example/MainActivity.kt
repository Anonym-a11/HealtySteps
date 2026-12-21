package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ThemeMode
import com.example.ui.PedometerViewModel
import com.example.ui.components.InteractiveMascotOverlay
import com.example.ui.components.WalkSummaryDialog
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.AdimSayarTheme

private enum class AppDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    TODAY(
        route = "today",
        labelRes = R.string.nav_today,
        selectedIcon = Icons.Rounded.DirectionsWalk,
        unselectedIcon = Icons.Outlined.DirectionsWalk,
        testTag = "nav_today_tab",
    ),
    HISTORY(
        route = "history",
        labelRes = R.string.nav_history,
        selectedIcon = Icons.Rounded.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "nav_history_tab",
    ),
    SETTINGS(
        route = "settings",
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings_tab",
    ),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: PedometerViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            val darkTheme = when (uiState.settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            AdimSayarTheme(darkTheme = darkTheme) {
                AdimSayarApp(viewModel = viewModel, uiState = uiState)
            }
        }
    }
}

@Composable
private fun AdimSayarApp(
    viewModel: PedometerViewModel,
    uiState: com.example.ui.PedometerUiState,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppDestination.TODAY.route
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.onPermissionResult(granted)
    }

    val requestActivityPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            permissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
        } else {
            viewModel.onPermissionResult(true)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.refreshPermissionAndStartSensor()
                Lifecycle.Event.ON_PAUSE -> viewModel.stopSensor()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val navigateTo: (AppDestination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    var pendingStartWalkAfterLocation by remember { mutableStateOf(false) }
    val locationDeniedMsg = stringResource(R.string.location_perm_denied_toast)

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (!granted && pendingStartWalkAfterLocation) {
            Toast.makeText(context, locationDeniedMsg, Toast.LENGTH_LONG).show()
        }
        val shouldAutoStart = pendingStartWalkAfterLocation
        pendingStartWalkAfterLocation = false
        viewModel.onLocationPermissionResult(granted, autoStartWalk = shouldAutoStart)
    }

    val requestLocationPermission: (Boolean) -> Unit = { startAfter ->
        pendingStartWalkAfterLocation = startAfter
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
        )
    }

    val savedToastMsg = stringResource(R.string.session_saved_toast)
    val mascotRemovedMsg = stringResource(R.string.mascot_removed_toast)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = AppDestination.TODAY.route,
                    ) {
                        composable(AppDestination.TODAY.route) {
                            TodayScreen(
                                uiState = uiState,
                                onTogglePause = viewModel::toggleTrackingPaused,
                                onAddManualSteps = viewModel::addManualSteps,
                                onRequestPermission = requestActivityPermission,
                                onRequestLocationPermission = { requestLocationPermission(false) },
                                onStartSession = {
                                    if (uiState.hasLocationPermission) {
                                        viewModel.startWalkSession()
                                    } else {
                                        requestLocationPermission(true)
                                    }
                                },
                                onStopAndSaveSession = {
                                    viewModel.stopAndSaveWalkSession()
                                    Toast.makeText(context, savedToastMsg, Toast.LENGTH_SHORT).show()
                                },
                                onCancelSession = viewModel::cancelWalkSession,
                                onOpenHistory = { navigateTo(AppDestination.HISTORY) },
                            )
                        }

                        composable(AppDestination.HISTORY.route) {
                            HistoryScreen(
                                uiState = uiState,
                                onSelectPeriod = viewModel::setPeriodFilter,
                                onOpenSession = viewModel::showWalkSummary,
                                onDeleteSession = viewModel::deleteWalkSession,
                            )
                        }

                        composable(AppDestination.SETTINGS.route) {
                            SettingsScreen(
                                uiState = uiState,
                                onSetDailyGoal = viewModel::setDailyGoal,
                                onSetStrideLengthCm = viewModel::setStrideLengthCm,
                                onSetWeightKg = viewModel::setWeightKg,
                                onSetThemeMode = viewModel::setThemeMode,
                                onSaveProfile = viewModel::saveLocalProfile,
                                onClearProfile = viewModel::clearLocalProfile,
                                onSetShowMascot = viewModel::setShowInAppMascot,
                                onRequestPermission = requestActivityPermission,
                                onRequestLocationPermission = { requestLocationPermission(false) },
                                onResetToday = viewModel::resetToday,
                                onClearAllData = viewModel::clearAllData,
                            )
                        }
                    }

                    if (uiState.settings.showInAppMascot) {
                        InteractiveMascotOverlay(
                            steps = uiState.todaySteps,
                            goalSteps = uiState.settings.dailyGoal,
                            onRemoveMascot = {
                                viewModel.setShowInAppMascot(false)
                                Toast.makeText(context, mascotRemovedMsg, Toast.LENGTH_LONG).show()
                            },
                            modifier = Modifier.align(Alignment.BottomEnd),
                        )
                    }
                }
            }
        }
    }

    uiState.completedWalkSummary?.let { completedSession ->
        WalkSummaryDialog(
            session = completedSession,
            onDismiss = viewModel::dismissWalkSummary,
        )
    }
}
