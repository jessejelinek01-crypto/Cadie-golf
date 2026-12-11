package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [GolfClubEntity::class, ShotLogEntity::class, SwingClipEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun golfClubDao(): GolfClubDao
    abstract fun shotLogDao(): ShotLogDao
    abstract fun swingClipDao(): SwingClipDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "caddielab_db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
