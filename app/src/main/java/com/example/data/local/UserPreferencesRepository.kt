package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.ThemeMode
import com.example.data.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "adim_sayar_prefs",
)

data class SensorAnchor(
    val trackedDate: String = "",
    val lastBootTotal: Float = -1f,
)

class UserPreferencesRepository(context: Context) {
    private val dataStore = context.applicationContext.userPreferencesDataStore

    private object Keys {
        val DAILY_GOAL = intPreferencesKey("daily_goal")
        val STRIDE_CM = intPreferencesKey("stride_cm")
        val WEIGHT_KG = intPreferencesKey("weight_kg")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val IS_PAUSED = booleanPreferencesKey("is_tracking_paused")
        val TRACKED_DATE = stringPreferencesKey("sensor_tracked_date")
        val LAST_BOOT_TOTAL = floatPreferencesKey("sensor_last_boot_total")
        val USER_NAME = stringPreferencesKey("local_user_name")
        val USER_EMAIL = stringPreferencesKey("local_user_email")
        val SHOW_MASCOT = booleanPreferencesKey("show_in_app_mascot")
    }

    val userSettings: Flow<UserSettings> = dataStore.data.map { prefs ->
        UserSettings(
            dailyGoal = prefs[Keys.DAILY_GOAL] ?: 10_000,
            strideLengthCm = prefs[Keys.STRIDE_CM] ?: 72,
            weightKg = prefs[Keys.WEIGHT_KG] ?: 70,
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            isTrackingPaused = prefs[Keys.IS_PAUSED] ?: false,
            userName = prefs[Keys.USER_NAME] ?: "",
            userEmail = prefs[Keys.USER_EMAIL] ?: "",
            showInAppMascot = prefs[Keys.SHOW_MASCOT] ?: true,
        )
    }

    suspend fun getSettings(): UserSettings = userSettings.first()

    suspend fun getSensorAnchor(): SensorAnchor {
        val prefs = dataStore.data.first()
        return SensorAnchor(
            trackedDate = prefs[Keys.TRACKED_DATE] ?: "",
            lastBootTotal = prefs[Keys.LAST_BOOT_TOTAL] ?: -1f,
        )
    }

    suspend fun saveSensorAnchor(trackedDate: String, lastBootTotal: Float) {
        dataStore.edit { prefs ->
            prefs[Keys.TRACKED_DATE] = trackedDate
            prefs[Keys.LAST_BOOT_TOTAL] = lastBootTotal
        }
    }

    suspend fun clearSensorAnchor() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.TRACKED_DATE)
            prefs.remove(Keys.LAST_BOOT_TOTAL)
        }
    }

    suspend fun setDailyGoal(goal: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.DAILY_GOAL] = goal.coerceIn(1_000, 50_000)
        }
    }

    suspend fun setStrideLengthCm(cm: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.STRIDE_CM] = cm.coerceIn(40, 120)
        }
    }

    suspend fun setWeightKg(kg: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.WEIGHT_KG] = kg.coerceIn(30, 200)
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.key
        }
    }

    suspend fun setTrackingPaused(paused: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.IS_PAUSED] = paused
        }
    }

    suspend fun saveLocalProfile(name: String, email: String) {
        dataStore.edit { prefs ->
            prefs[Keys.USER_NAME] = name.trim()
            prefs[Keys.USER_EMAIL] = email.trim()
        }
    }

    suspend fun clearLocalProfile() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.USER_NAME)
            prefs.remove(Keys.USER_EMAIL)
        }
    }

    suspend fun setShowInAppMascot(show: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SHOW_MASCOT] = show
        }
    }
}
