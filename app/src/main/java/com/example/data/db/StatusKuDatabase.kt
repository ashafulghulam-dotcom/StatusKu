package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [SavedMediaEntity::class, LinkHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class StatusKuDatabase : RoomDatabase() {
    abstract fun statusKuDao(): StatusKuDao

    companion object {
        @Volatile
        private var INSTANCE: StatusKuDatabase? = null

        fun getInstance(context: Context): StatusKuDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StatusKuDatabase::class.java,
                    "statusku_database.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
