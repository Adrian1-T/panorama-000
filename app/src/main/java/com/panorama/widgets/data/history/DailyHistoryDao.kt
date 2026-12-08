package com.panorama.widgets.data.history

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyHistoryDao {
    @Query("SELECT * FROM daily_history ORDER BY dateEpochDay ASC")
    fun observeAll(): Flow<List<DailyHistoryEntity>>

    @Query("SELECT * FROM daily_history WHERE dateEpochDay = :epochDay LIMIT 1")
    suspend fun getByDate(epochDay: Long): DailyHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: DailyHistoryEntity)
}
