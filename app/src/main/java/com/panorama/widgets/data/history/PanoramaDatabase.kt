package com.panorama.widgets.data.history

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [DailyHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class PanoramaDatabase : RoomDatabase() {
    abstract fun dailyHistoryDao(): DailyHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: PanoramaDatabase? = null

        fun getInstance(context: Context): PanoramaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PanoramaDatabase::class.java,
                    "panorama_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
