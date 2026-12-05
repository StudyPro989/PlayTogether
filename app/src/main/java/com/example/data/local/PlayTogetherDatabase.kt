package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ControllerProfileEntity::class, ControlElementEntity::class],
    version = 1,
    exportSchema = false
)
abstract class PlayTogetherDatabase : RoomDatabase() {
    abstract fun controllerProfileDao(): ControllerProfileDao

    companion object {
        @Volatile
        private var instance: PlayTogetherDatabase? = null

        fun getInstance(context: Context): PlayTogetherDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PlayTogetherDatabase::class.java,
                    "playtogether_local.db"
                ).build().also { instance = it }
            }
        }
    }
}
