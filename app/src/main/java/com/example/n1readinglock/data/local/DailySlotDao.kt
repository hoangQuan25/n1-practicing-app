package com.example.n1readinglock.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DailySlotDao {

    @Query("SELECT * FROM daily_slot_logs ORDER BY dateString DESC, slot ASC")
    fun observeAllLogs(): Flow<List<DailySlotEntity>>

    @Query("SELECT * FROM daily_slot_logs ORDER BY dateString DESC, slot ASC")
    suspend fun getAllLogs(): List<DailySlotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(log: DailySlotEntity)
}
