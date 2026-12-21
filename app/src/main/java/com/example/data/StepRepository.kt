package com.example.data

import com.example.data.local.DailyStepEntity
import com.example.data.local.StepDao
import com.example.data.local.UserPreferencesRepository
import com.example.data.local.WalkSessionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.roundToInt

class StepRepository(
    private val stepDao: StepDao,
    private val prefsRepo: UserPreferencesRepository,
) {
    private val writeMutex = Mutex()

    val userSettings: Flow<UserSettings> = prefsRepo.userSettings
    val allDailySteps: Flow<List<DailyStepEntity>> = stepDao.observeAllDays()
    val walkSessions: Flow<List<WalkSessionEntity>> = stepDao.observeWalkSessions()

    fun observeDay(dateKey: String): Flow<DailyStepEntity?> = stepDao.observeDay(dateKey)

    fun observeDaysFrom(fromDateKey: String): Flow<List<DailyStepEntity>> =
        stepDao.observeFromDate(fromDateKey)

    /**
     * Handles hardware TYPE_STEP_COUNTER cumulative step reading since last device boot.
     * Returns the accepted positive step delta added for today (0 if baseline/paused/rollover).
     */
    suspend fun onCumulativeStepCounterReading(currentTotalSinceBoot: Float): Int = writeMutex.withLock {
        val today = StepMetricsCalculator.todayKey()
        val settings = prefsRepo.getSettings()
        val anchor = prefsRepo.getSensorAnchor()

        // Ensure today's row exists before writing any delta
        ensureTodayRowLocked(today, settings.dailyGoal)

        // First reading or day rollover: establish new baseline without dumping previous steps
        if (anchor.trackedDate != today || anchor.lastBootTotal < 0f) {
            prefsRepo.saveSensorAnchor(today, currentTotalSinceBoot)
            return@withLock 0
        }

        val delta = if (currentTotalSinceBoot < anchor.lastBootTotal) {
            // Device rebooted since last reading: count steps since boot
            currentTotalSinceBoot.toInt().coerceAtLeast(0)
        } else {
            (currentTotalSinceBoot - anchor.lastBootTotal).toInt().coerceAtLeast(0)
        }

        prefsRepo.saveSensorAnchor(today, currentTotalSinceBoot)

        if (settings.isTrackingPaused || delta <= 0) {
            return@withLock 0
        }

        incrementSensorStepsLocked(today, delta, settings.dailyGoal)
        return@withLock delta
    }

    /**
     * Handles incremental +1 step events from TYPE_STEP_DETECTOR or accelerometer fallback.
     */
    suspend fun onSingleStepDetected(stepCount: Int = 1): Int = writeMutex.withLock {
        if (stepCount <= 0) return@withLock 0
        val settings = prefsRepo.getSettings()
        if (settings.isTrackingPaused) return@withLock 0

        val today = StepMetricsCalculator.todayKey()
        incrementSensorStepsLocked(today, stepCount, settings.dailyGoal)
        return@withLock stepCount
    }

    suspend fun addManualSteps(stepsToAdd: Int) = writeMutex.withLock {
        if (stepsToAdd <= 0) return@withLock
        val today = StepMetricsCalculator.todayKey()
        val settings = prefsRepo.getSettings()
        val current = stepDao.getDay(today) ?: DailyStepEntity(
            date = today,
            goalSteps = settings.dailyGoal,
        )
        val newManual = current.manualSteps + stepsToAdd
        val newTotal = current.sensorSteps + newManual
        val addedSeconds = (stepsToAdd * 0.58f).roundToInt()
        stepDao.upsertDay(
            current.copy(
                manualSteps = newManual,
                steps = newTotal,
                goalSteps = settings.dailyGoal,
                activeSeconds = current.activeSeconds + addedSeconds,
                updatedAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun setDailyGoal(goal: Int) = writeMutex.withLock {
        prefsRepo.setDailyGoal(goal)
        val today = StepMetricsCalculator.todayKey()
        val existing = stepDao.getDay(today)
        if (existing != null) {
            stepDao.updateDayGoal(today, goal)
        } else {
            stepDao.upsertDay(DailyStepEntity(date = today, goalSteps = goal))
        }
    }

    suspend fun setStrideLengthCm(cm: Int) = prefsRepo.setStrideLengthCm(cm)

    suspend fun setWeightKg(kg: Int) = prefsRepo.setWeightKg(kg)

    suspend fun setThemeMode(mode: ThemeMode) = prefsRepo.setThemeMode(mode)

    suspend fun setTrackingPaused(paused: Boolean) = prefsRepo.setTrackingPaused(paused)

    suspend fun saveLocalProfile(name: String, email: String) =
        prefsRepo.saveLocalProfile(name, email)

    suspend fun clearLocalProfile() = prefsRepo.clearLocalProfile()

    suspend fun setShowInAppMascot(show: Boolean) = prefsRepo.setShowInAppMascot(show)

    suspend fun saveWalkSession(
        startTimeMillis: Long,
        endTimeMillis: Long,
        durationSeconds: Long,
        steps: Int,
        strideLengthCm: Int,
        weightKg: Int,
        routePoints: List<RoutePoint>,
        gpsDistanceKm: Double,
    ): WalkSessionEntity {
        val usedGps = routePoints.size >= 2 && gpsDistanceKm > 0.001
        val distanceKm = if (usedGps) {
            gpsDistanceKm
        } else {
            StepMetricsCalculator.distanceKm(steps, strideLengthCm)
        }
        val calories = (distanceKm * weightKg * 0.62).roundToInt()
        val entity = WalkSessionEntity(
            date = StepMetricsCalculator.todayKey(),
            startTimeMillis = startTimeMillis,
            endTimeMillis = endTimeMillis,
            durationSeconds = durationSeconds,
            steps = steps,
            distanceKm = distanceKm,
            caloriesKcal = calories,
            routeJson = StepMetricsCalculator.encodeRoute(routePoints),
            usedGps = usedGps,
        )
        stepDao.insertWalkSession(entity)
        return entity
    }

    suspend fun deleteWalkSession(id: Long) = stepDao.deleteWalkSession(id)

    suspend fun resetToday() = writeMutex.withLock {
        val today = StepMetricsCalculator.todayKey()
        val settings = prefsRepo.getSettings()
        stepDao.upsertDay(
            DailyStepEntity(
                date = today,
                steps = 0,
                sensorSteps = 0,
                manualSteps = 0,
                goalSteps = settings.dailyGoal,
                activeSeconds = 0,
                updatedAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun clearAllData() = writeMutex.withLock {
        stepDao.clearAllDays()
        stepDao.clearAllSessions()
        prefsRepo.clearSensorAnchor()
    }

    private suspend fun ensureTodayRowLocked(today: String, dailyGoal: Int) {
        if (stepDao.getDay(today) == null) {
            stepDao.upsertDay(DailyStepEntity(date = today, goalSteps = dailyGoal))
        }
    }

    private suspend fun incrementSensorStepsLocked(today: String, delta: Int, dailyGoal: Int) {
        val current = stepDao.getDay(today) ?: DailyStepEntity(
            date = today,
            goalSteps = dailyGoal,
        )
        val newSensor = current.sensorSteps + delta
        val newTotal = newSensor + current.manualSteps
        val addedSeconds = (delta * 0.58f).roundToInt().coerceAtLeast(1)
        stepDao.upsertDay(
            current.copy(
                sensorSteps = newSensor,
                steps = newTotal,
                goalSteps = dailyGoal,
                activeSeconds = current.activeSeconds + addedSeconds,
                updatedAtMillis = System.currentTimeMillis(),
            ),
        )
    }
}
