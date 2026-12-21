package com.example.data

import org.json.JSONArray
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class SensorSourceType {
    STEP_COUNTER,
    STEP_DETECTOR,
    ACCELEROMETER,
    UNAVAILABLE,
}

enum class PeriodFilter(val days: Int) {
    WEEK(7),
    MONTH(30),
}

data class UserSettings(
    val dailyGoal: Int = 10_000,
    val strideLengthCm: Int = 72,
    val weightKg: Int = 70,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val isTrackingPaused: Boolean = false,
    val userName: String = "",
    val userEmail: String = "",
    val showInAppMascot: Boolean = true,
) {
    val isRegisteredLocally: Boolean
        get() = userEmail.isNotBlank()
}

data class RoutePoint(
    val latitude: Double,
    val longitude: Double,
)

data class ActiveWalkSessionState(
    val isActive: Boolean = false,
    val startTimeMillis: Long = 0L,
    val startSteps: Int = 0,
    val currentSteps: Int = 0,
    val elapsedSeconds: Long = 0L,
    val routePoints: List<RoutePoint> = emptyList(),
    val gpsDistanceKm: Double = 0.0,
    val isGpsReceiving: Boolean = false,
)

data class HistorySummary(
    val totalSteps: Int = 0,
    val averageSteps: Int = 0,
    val bestDaySteps: Int = 0,
    val bestDayDate: String? = null,
    val streakDays: Int = 0,
    val daysGoalMet: Int = 0,
)

object StepMetricsCalculator {
    private val trLocale = Locale.forLanguageTag("tr-TR")
    private val keyFormatter get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun todayKey(): String = keyFormatter.format(Date())

    fun dateKeyDaysAgo(daysAgo: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return keyFormatter.format(cal.time)
    }

    fun recentDateKeys(days: Int): List<String> {
        val result = ArrayList<String>(days)
        for (i in (days - 1) downTo 0) {
            result.add(dateKeyDaysAgo(i))
        }
        return result
    }

    fun formatStepCount(steps: Int): String {
        return NumberFormat.getIntegerInstance(trLocale).format(steps)
    }

    fun distanceKm(steps: Int, strideLengthCm: Int): Double {
        return (steps * strideLengthCm.toDouble()) / 100_000.0
    }

    fun formatDistanceKm(steps: Int, strideLengthCm: Int): String {
        val km = distanceKm(steps, strideLengthCm)
        return String.format(trLocale, "%.2f", km)
    }

    /**
     * Estimates calories burned from steps and body weight.
     * Walking burns roughly ~0.57 kcal per kg per km, giving ~0.04 kcal per step for 70 kg.
     */
    fun caloriesKcal(steps: Int, strideLengthCm: Int, weightKg: Int): Int {
        val km = distanceKm(steps, strideLengthCm)
        return (km * weightKg * 0.62).roundToInt()
    }

    fun formatCalories(steps: Int, strideLengthCm: Int, weightKg: Int): String {
        return formatStepCount(caloriesKcal(steps, strideLengthCm, weightKg))
    }

    /**
     * Converts active seconds (or estimates from step count at ~100 steps/min) to whole minutes.
     */
    fun activeMinutes(steps: Int, activeSeconds: Int): Int {
        val estimatedSeconds = (steps * 0.6).roundToInt()
        val chosen = max(activeSeconds, estimatedSeconds)
        return if (steps == 0 && activeSeconds == 0) 0 else max(1, chosen / 60)
    }

    fun formatElapsedTimer(totalSeconds: Long): String {
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatHeaderDate(dateKey: String = todayKey()): String {
        val date = runCatching { keyFormatter.parse(dateKey) }.getOrNull() ?: return dateKey
        val fmt = SimpleDateFormat("d MMMM EEEE", trLocale)
        return fmt.format(date)
    }

    fun formatShortDayLabel(dateKey: String): String {
        val date = runCatching { keyFormatter.parse(dateKey) }.getOrNull() ?: return ""
        val fmt = SimpleDateFormat("EEE", trLocale)
        return fmt.format(date).replace(".", "").take(3)
    }

    fun formatDayNumber(dateKey: String): String {
        val date = runCatching { keyFormatter.parse(dateKey) }.getOrNull() ?: return ""
        val fmt = SimpleDateFormat("d", trLocale)
        return fmt.format(date)
    }

    fun formatDisplayDate(dateKey: String): String {
        if (dateKey == todayKey()) return "Bugün"
        if (dateKey == dateKeyDaysAgo(1)) return "Dün"
        val date = runCatching { keyFormatter.parse(dateKey) }.getOrNull() ?: return dateKey
        val fmt = SimpleDateFormat("d MMM yyyy, EEE", trLocale)
        return fmt.format(date)
    }

    fun formatSessionDateTime(timestampMillis: Long): String {
        val fmt = SimpleDateFormat("d MMM, HH:mm", trLocale)
        return fmt.format(Date(timestampMillis))
    }

    fun formatDurationHoursMinutes(totalSeconds: Long): String {
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return when {
            hours > 0 && minutes > 0 -> "$hours sa $minutes dk"
            hours > 0 -> "$hours sa"
            minutes > 0 -> "$minutes dk $seconds sn"
            else -> "$seconds sn"
        }
    }

    fun formatDoubleKm(km: Double): String {
        return String.format(trLocale, "%.2f", km)
    }

    fun formatSpeedKmh(distanceKm: Double, durationSeconds: Long): String {
        if (durationSeconds <= 0L || distanceKm <= 0.0) return "0,0"
        val hours = durationSeconds.toDouble() / 3600.0
        val speed = (distanceKm / hours).coerceAtMost(30.0)
        return String.format(trLocale, "%.1f", speed)
    }

    fun encodeRoute(points: List<RoutePoint>): String {
        if (points.isEmpty()) return ""
        val root = JSONArray()
        for (p in points) {
            val pair = JSONArray()
            pair.put(p.latitude)
            pair.put(p.longitude)
            root.put(pair)
        }
        return root.toString()
    }

    fun decodeRoute(json: String): List<RoutePoint> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            val root = JSONArray(json)
            val result = ArrayList<RoutePoint>(root.length())
            for (i in 0 until root.length()) {
                val pair = root.optJSONArray(i) ?: continue
                if (pair.length() >= 2) {
                    val lat = pair.optDouble(0, Double.NaN)
                    val lng = pair.optDouble(1, Double.NaN)
                    if (!lat.isNaN() && !lng.isNaN()) {
                        result.add(RoutePoint(lat, lng))
                    }
                }
            }
            result
        }.getOrDefault(emptyList())
    }
}
