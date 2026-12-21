package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_steps")
data class DailyStepEntity(
    @PrimaryKey val date: String,
    val steps: Int = 0,
    val sensorSteps: Int = 0,
    val manualSteps: Int = 0,
    val goalSteps: Int = 10_000,
    val activeSeconds: Int = 0,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "walk_sessions")
data class WalkSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val durationSeconds: Long,
    val steps: Int,
    val distanceKm: Double,
    val caloriesKcal: Int,
    val routeJson: String = "",
    val usedGps: Boolean = false,
)
