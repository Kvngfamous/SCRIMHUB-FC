package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProfileEntity::class,
        LobbyEntity::class,
        MatchEntity::class,
        MatchRatingEntity::class,
        WeeklyLeaderboardEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class ScrimDatabase : RoomDatabase() {
    abstract fun scrimDao(): ScrimDao

    companion object {
        @Volatile
        private var INSTANCE: ScrimDatabase? = null

        fun getInstance(context: Context): ScrimDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ScrimDatabase::class.java,
                    "scrimhub_fc.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
