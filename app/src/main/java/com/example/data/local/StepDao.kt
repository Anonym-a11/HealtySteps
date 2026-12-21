package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StepDao {
    @Query("SELECT * FROM daily_steps WHERE date = :date LIMIT 1")
    fun observeDay(date: String): Flow<DailyStepEntity?>

    @Query("SELECT * FROM daily_steps WHERE date = :date LIMIT 1")
    suspend fun getDay(date: String): DailyStepEntity?

    @Query("SELECT * FROM daily_steps WHERE date >= :fromDate ORDER BY date DESC")
    fun observeFromDate(fromDate: String): Flow<List<DailyStepEntity>>

    @Query("SELECT * FROM daily_steps ORDER BY date DESC")
    fun observeAllDays(): Flow<List<DailyStepEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDay(entity: DailyStepEntity)

    @Query("UPDATE daily_steps SET goalSteps = :goalSteps WHERE date = :date")
    suspend fun updateDayGoal(date: String, goalSteps: Int)

    @Query("DELETE FROM daily_steps")
    suspend fun clearAllDays()

    @Query("SELECT * FROM walk_sessions ORDER BY startTimeMillis DESC")
    fun observeWalkSessions(): Flow<List<WalkSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWalkSession(session: WalkSessionEntity)

    @Query("DELETE FROM walk_sessions WHERE id = :id")
    suspend fun deleteWalkSession(id: Long)

    @Query("DELETE FROM walk_sessions")
    suspend fun clearAllSessions()
}
