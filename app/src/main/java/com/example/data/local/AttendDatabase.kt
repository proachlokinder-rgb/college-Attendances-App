package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SubjectEntity::class,
        PortalBookmarkEntity::class,
        AlertEventEntity::class,
        AppSettingsEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class AttendDatabase : RoomDatabase() {
    abstract fun subjectDao(): SubjectDao
    abstract fun portalBookmarkDao(): PortalBookmarkDao
    abstract fun alertEventDao(): AlertEventDao
    abstract fun appSettingsDao(): AppSettingsDao

    companion object {
        @Volatile
        private var INSTANCE: AttendDatabase? = null

        fun getInstance(context: Context): AttendDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AttendDatabase::class.java,
                    "attend75_local.db",
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
