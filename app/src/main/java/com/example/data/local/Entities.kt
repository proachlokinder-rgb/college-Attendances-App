package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "subjects")
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val code: String = "",
    val attendedClasses: Int,
    val totalClasses: Int,
    val source: String = SOURCE_MANUAL,
    val lastSyncedAt: Long = System.currentTimeMillis(),
) {
    companion object {
        const val SOURCE_PORTAL = "PORTAL"
        const val SOURCE_MANUAL = "MANUAL"
    }
}

@Entity(tableName = "portal_bookmarks")
data class PortalBookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val lastVisitedAt: Long = System.currentTimeMillis(),
    val lastSyncedAt: Long = 0L,
)

@Entity(tableName = "alert_events")
data class AlertEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val message: String,
    val overallPercentage: Float,
    val thresholdPercentage: Float,
    val subjectName: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val thresholdPercent: Float = 75f,
    val notificationsEnabled: Boolean = true,
    val weightedOverall: Boolean = true,
    val activePortalUrl: String = "",
    val lastNotifiedOverallBelow: Boolean = false,
    val lastSyncTimestamp: Long = 0L,
    val autoSyncOnLaunch: Boolean = true,
    val periodicSyncEnabled: Boolean = true,
    val syncIntervalHours: Int = 6,
    val lastSyncStatusMessage: String = "",
    val lastSyncSucceeded: Boolean = false,
)
