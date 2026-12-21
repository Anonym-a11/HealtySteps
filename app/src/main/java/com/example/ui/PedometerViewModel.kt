package com.example.ui

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveWalkSessionState
import com.example.data.HistorySummary
import com.example.data.PeriodFilter
import com.example.data.SensorSourceType
import com.example.data.StepMetricsCalculator
import com.example.data.StepRepository
import com.example.data.ThemeMode
import com.example.data.UserSettings
import com.example.data.local.AppDatabase
import com.example.data.local.DailyStepEntity
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.WalkSessionEntity
import com.example.location.WalkLocationTracker
import com.example.sensor.StepSensorManager
import com.example.widget.MascotWidgetProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PedometerUiState(
    val todayKey: String = StepMetricsCalculator.todayKey(),
    val todaySteps: Int = 0,
    val todaySensorSteps: Int = 0,
    val todayManualSteps: Int = 0,
    val todayActiveSeconds: Int = 0,
    val settings: UserSettings = UserSettings(),
    val allDays: List<DailyStepEntity> = emptyList(),
    val walkSessions: List<WalkSessionEntity> = emptyList(),
    val periodFilter: PeriodFilter = PeriodFilter.WEEK,
    val hasActivityPermission: Boolean = true,
    val hasLocationPermission: Boolean = false,
    val sensorSource: SensorSourceType = SensorSourceType.UNAVAILABLE,
    val isSensorListening: Boolean = false,
    val activeSession: ActiveWalkSessionState = ActiveWalkSessionState(),
    val completedWalkSummary: WalkSessionEntity? = null,
) {
    val goalProgress: Float
        get() = if (settings.dailyGoal <= 0) 0f
        else (todaySteps.toFloat() / settings.dailyGoal.toFloat()).coerceIn(0f, 1f)

    val goalPercentage: Int
        get() = if (settings.dailyGoal <= 0) 0
        else ((todaySteps.toFloat() / settings.dailyGoal.toFloat()) * 100f).toInt()

    val remainingSteps: Int
        get() = (settings.dailyGoal - todaySteps).coerceAtLeast(0)

    val isGoalReached: Boolean
        get() = todaySteps >= settings.dailyGoal && settings.dailyGoal > 0

    val todayDistanceFormatted: String
        get() = StepMetricsCalculator.formatDistanceKm(todaySteps, settings.strideLengthCm)

    val todayCaloriesFormatted: String
        get() = StepMetricsCalculator.formatCalories(
            todaySteps,
            settings.strideLengthCm,
            settings.weightKg,
        )

    val todayActiveMinutes: Int
        get() = StepMetricsCalculator.activeMinutes(todaySteps, todayActiveSeconds)

    val periodDays: List<DailyStepEntity>
        get() {
            val map = allDays.associateBy { it.date }
            return StepMetricsCalculator.recentDateKeys(periodFilter.days).map { dateKey ->
                map[dateKey] ?: DailyStepEntity(
                    date = dateKey,
                    steps = if (dateKey == todayKey) todaySteps else 0,
                    goalSteps = settings.dailyGoal,
                )
            }
        }

    val lastSevenDays: List<DailyStepEntity>
        get() {
            val map = allDays.associateBy { it.date }
            return StepMetricsCalculator.recentDateKeys(7).map { dateKey ->
                map[dateKey] ?: DailyStepEntity(
                    date = dateKey,
                    steps = if (dateKey == todayKey) todaySteps else 0,
                    goalSteps = settings.dailyGoal,
                )
            }
        }

    val hasAnyHistory: Boolean
        get() = allDays.any { it.steps > 0 } || walkSessions.isNotEmpty()

    val periodSummary: HistorySummary
        get() {
            val days = periodDays
            val total = days.sumOf { it.steps }
            val activeDays = days.filter { it.steps > 0 }
            val avg = if (activeDays.isEmpty()) 0 else total / activeDays.size
            val best = days.maxByOrNull { it.steps }
            val goalMetCount = days.count { it.steps >= it.goalSteps && it.goalSteps > 0 }

            // Compute current consecutive streak ending today or yesterday
            val dayMap = allDays.associateBy { it.date }
            var streak = 0
            val todayMet = (dayMap[todayKey]?.let { it.steps >= it.goalSteps && it.goalSteps > 0 }) == true
            val startOffset = if (todayMet) 0 else 1
            for (i in startOffset..365) {
                val key = StepMetricsCalculator.dateKeyDaysAgo(i)
                val entity = dayMap[key]
                if (entity != null && entity.goalSteps > 0 && entity.steps >= entity.goalSteps) {
                    streak++
                } else {
                    break
                }
            }

            return HistorySummary(
                totalSteps = total,
                averageSteps = avg,
                bestDaySteps = best?.steps ?: 0,
                bestDayDate = if ((best?.steps ?: 0) > 0) best?.date else null,
                streakDays = streak,
                daysGoalMet = goalMetCount,
            )
        }
}

class PedometerViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getInstance(application)
    private val prefsRepo = UserPreferencesRepository(application)
    private val repository = StepRepository(database.stepDao(), prefsRepo)

    private val sensorManager = StepSensorManager(
        context = application,
        onCumulativeReading = { totalSinceBoot ->
            viewModelScope.launch {
                repository.onCumulativeStepCounterReading(totalSinceBoot)
            }
        },
        onSingleStep = {
            viewModelScope.launch {
                repository.onSingleStepDetected(1)
            }
        },
    )

    private val locationTracker = WalkLocationTracker(
        context = application,
        onLocationAdded = { point, totalDistanceKm ->
            activeSession.update { state ->
                if (!state.isActive) state
                else state.copy(
                    routePoints = state.routePoints + point,
                    gpsDistanceKm = totalDistanceKm,
                    isGpsReceiving = true,
                )
            }
        },
    )

    private val periodFilter = MutableStateFlow(PeriodFilter.WEEK)
    private val hasActivityPermission = MutableStateFlow(checkActivityPermission())
    private val hasLocationPermission = MutableStateFlow(checkLocationPermission())
    private val activeSession = MutableStateFlow(ActiveWalkSessionState())
    private val completedWalkSummary = MutableStateFlow<WalkSessionEntity?>(null)
    private val todayKeyFlow = MutableStateFlow(StepMetricsCalculator.todayKey())

    private var timerJob: Job? = null
    private var latestTodaySteps = 0

    private val localControlsFlow = combine(
        periodFilter,
        hasActivityPermission,
        hasLocationPermission,
        sensorManager.isListening,
        activeSession,
    ) { filter, actPerm, locPerm, listening, session ->
        LocalControls(filter, actPerm, locPerm, listening, session)
    }

    private val extraControlsFlow = combine(
        todayKeyFlow,
        completedWalkSummary,
    ) { todayKey, summary -> todayKey to summary }

    val uiState: StateFlow<PedometerUiState> = combine(
        repository.userSettings,
        repository.allDailySteps,
        repository.walkSessions,
        localControlsFlow,
        extraControlsFlow,
    ) { settings, allDays, sessions, controls, (todayKey, summary) ->
        val todayEntity = allDays.firstOrNull { it.date == todayKey }
        val stepsToday = todayEntity?.steps ?: 0
        latestTodaySteps = stepsToday

        val updatedSession = if (controls.session.isActive) {
            controls.session.copy(
                currentSteps = (stepsToday - controls.session.startSteps).coerceAtLeast(0),
            )
        } else {
            controls.session
        }

        MascotWidgetProvider.syncStats(getApplication(), stepsToday, settings.dailyGoal)

        PedometerUiState(
            todayKey = todayKey,
            todaySteps = stepsToday,
            todaySensorSteps = todayEntity?.sensorSteps ?: 0,
            todayManualSteps = todayEntity?.manualSteps ?: 0,
            todayActiveSeconds = todayEntity?.activeSeconds ?: 0,
            settings = settings,
            allDays = allDays,
            walkSessions = sessions,
            periodFilter = controls.periodFilter,
            hasActivityPermission = controls.hasPermission,
            hasLocationPermission = controls.hasLocationPermission,
            sensorSource = sensorManager.detectedSource,
            isSensorListening = controls.isListening,
            activeSession = updatedSession,
            completedWalkSummary = summary,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PedometerUiState(
            hasActivityPermission = hasActivityPermission.value,
            hasLocationPermission = hasLocationPermission.value,
            sensorSource = sensorManager.detectedSource,
        ),
    )

    private data class LocalControls(
        val periodFilter: PeriodFilter,
        val hasPermission: Boolean,
        val hasLocationPermission: Boolean,
        val isListening: Boolean,
        val session: ActiveWalkSessionState,
    )

    fun refreshPermissionAndStartSensor() {
        todayKeyFlow.value = StepMetricsCalculator.todayKey()
        val granted = checkActivityPermission()
        hasActivityPermission.value = granted
        hasLocationPermission.value = checkLocationPermission()
        if (granted || sensorManager.detectedSource == SensorSourceType.ACCELEROMETER) {
            sensorManager.start()
        } else {
            sensorManager.stop()
        }
    }

    fun onLocationPermissionResult(granted: Boolean, autoStartWalk: Boolean = false) {
        hasLocationPermission.value = granted || checkLocationPermission()
        if (autoStartWalk) {
            startWalkSession()
        } else if (granted && activeSession.value.isActive) {
            locationTracker.start()
        }
    }

    fun onPermissionResult(granted: Boolean) {
        hasActivityPermission.value = granted || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
        if (hasActivityPermission.value) {
            sensorManager.start()
        } else {
            sensorManager.stop()
        }
    }

    fun stopSensor() {
        sensorManager.stop()
    }

    fun toggleTrackingPaused() {
        viewModelScope.launch {
            val currentPaused = uiState.value.settings.isTrackingPaused
            repository.setTrackingPaused(!currentPaused)
        }
    }

    fun addManualSteps(steps: Int) {
        viewModelScope.launch {
            repository.addManualSteps(steps)
        }
    }

    fun setPeriodFilter(filter: PeriodFilter) {
        periodFilter.value = filter
    }

    fun setDailyGoal(goal: Int) {
        viewModelScope.launch {
            repository.setDailyGoal(goal)
        }
    }

    fun setStrideLengthCm(cm: Int) {
        viewModelScope.launch {
            repository.setStrideLengthCm(cm)
        }
    }

    fun setWeightKg(kg: Int) {
        viewModelScope.launch {
            repository.setWeightKg(kg)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun saveLocalProfile(name: String, email: String) {
        viewModelScope.launch {
            repository.saveLocalProfile(name, email)
        }
    }

    fun clearLocalProfile() {
        viewModelScope.launch {
            repository.clearLocalProfile()
        }
    }

    fun setShowInAppMascot(show: Boolean) {
        viewModelScope.launch {
            repository.setShowInAppMascot(show)
        }
    }

    fun startWalkSession() {
        if (activeSession.value.isActive) return
        val startMillis = System.currentTimeMillis()
        activeSession.value = ActiveWalkSessionState(
            isActive = true,
            startTimeMillis = startMillis,
            startSteps = latestTodaySteps,
            currentSteps = 0,
            elapsedSeconds = 0L,
            routePoints = emptyList(),
            gpsDistanceKm = 0.0,
            isGpsReceiving = false,
        )
        if (checkLocationPermission()) {
            hasLocationPermission.value = true
            locationTracker.start()
        }
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                val current = activeSession.value
                if (!current.isActive) break
                val elapsed = ((System.currentTimeMillis() - current.startTimeMillis) / 1_000L)
                    .coerceAtLeast(0L)
                activeSession.update { state ->
                    if (!state.isActive) state
                    else state.copy(elapsedSeconds = elapsed)
                }
            }
        }
    }

    fun stopAndSaveWalkSession() {
        val current = activeSession.value
        if (!current.isActive) return
        timerJob?.cancel()
        timerJob = null
        locationTracker.stop()

        val endMillis = System.currentTimeMillis()
        val duration = ((endMillis - current.startTimeMillis) / 1_000L).coerceAtLeast(1L)
        val stepsInSession = (latestTodaySteps - current.startSteps).coerceAtLeast(0)
        val settings = uiState.value.settings
        val capturedRoute = current.routePoints
        val capturedDistanceKm = current.gpsDistanceKm
        activeSession.value = ActiveWalkSessionState()

        viewModelScope.launch {
            val saved = repository.saveWalkSession(
                startTimeMillis = current.startTimeMillis,
                endTimeMillis = endMillis,
                durationSeconds = duration,
                steps = stepsInSession,
                strideLengthCm = settings.strideLengthCm,
                weightKg = settings.weightKg,
                routePoints = capturedRoute,
                gpsDistanceKm = capturedDistanceKm,
            )
            completedWalkSummary.value = saved
        }
    }

    fun cancelWalkSession() {
        timerJob?.cancel()
        timerJob = null
        locationTracker.stop()
        activeSession.value = ActiveWalkSessionState()
    }

    fun showWalkSummary(session: WalkSessionEntity) {
        completedWalkSummary.value = session
    }

    fun dismissWalkSummary() {
        completedWalkSummary.value = null
    }

    fun deleteWalkSession(id: Long) {
        viewModelScope.launch {
            repository.deleteWalkSession(id)
        }
    }

    fun resetToday() {
        viewModelScope.launch {
            repository.resetToday()
            if (activeSession.value.isActive) {
                activeSession.update { it.copy(startSteps = 0, currentSteps = 0) }
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
            cancelWalkSession()
        }
    }

    private fun checkActivityPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                getApplication(),
                Manifest.permission.ACTIVITY_RECOGNITION,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun checkLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            getApplication(),
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            getApplication(),
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        locationTracker.stop()
        sensorManager.stop()
    }
}
