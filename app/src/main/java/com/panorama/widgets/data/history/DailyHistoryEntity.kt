package com.panorama.widgets.data.history

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "daily_history")
data class DailyHistoryEntity(
    @PrimaryKey val dateEpochDay: Long,
    val habitCompleted: Boolean = false,
    val waterMl: Int = 0,
    val moodEmoji: String? = null
)
