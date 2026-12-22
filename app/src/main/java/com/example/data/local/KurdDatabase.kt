package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ClipboardEntity::class, WordUsageEntity::class],
    version = 1,
    exportSchema = false
)
abstract class KurdDatabase : RoomDatabase() {
    abstract fun clipboardDao(): ClipboardDao
    abstract fun wordUsageDao(): WordUsageDao

    companion object {
        @Volatile
        private var instance: KurdDatabase? = null

        fun getInstance(context: Context): KurdDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    KurdDatabase::class.java,
                    "kurd_keyboard.db"
                ).build().also { instance = it }
            }
        }
    }
}
