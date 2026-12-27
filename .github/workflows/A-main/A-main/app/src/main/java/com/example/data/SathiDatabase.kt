package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ChatMessageEntity::class, TaskItemEntity::class],
    version = 1,
    exportSchema = false
)
abstract class SathiDatabase : RoomDatabase() {
    abstract fun sathiDao(): SathiDao

    companion object {
        @Volatile
        private var INSTANCE: SathiDatabase? = null

        fun getInstance(context: Context): SathiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SathiDatabase::class.java,
                    "sathi_ai_database"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
