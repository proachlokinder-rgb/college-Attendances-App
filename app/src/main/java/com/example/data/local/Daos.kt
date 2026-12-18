package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SubjectDao {
    @Query("SELECT * FROM subjects ORDER BY name COLLATE NOCASE ASC")
    fun observeAllSubjects(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllSubjectsOnce(): List<SubjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubject(subject: SubjectEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(subjects: List<SubjectEntity>)

    @Update
    suspend fun updateSubject(subject: SubjectEntity)

    @Query("DELETE FROM subjects WHERE id = :id")
    suspend fun deleteSubjectById(id: Long)

    @Query("DELETE FROM subjects WHERE source = :source")
    suspend fun deleteBySource(source: String)

    @Query("DELETE FROM subjects")
    suspend fun deleteAllSubjects()

    @Transaction
    suspend fun replacePortalSubjects(subjects: List<SubjectEntity>) {
        deleteBySource(SubjectEntity.SOURCE_PORTAL)
        if (subjects.isNotEmpty()) {
            insertAll(subjects)
        }
    }
}

@Dao
interface PortalBookmarkDao {
    @Query("SELECT * FROM portal_bookmarks ORDER BY lastVisitedAt DESC")
    fun observeBookmarks(): Flow<List<PortalBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(bookmark: PortalBookmarkEntity): Long

    @Query("SELECT * FROM portal_bookmarks WHERE url = :url LIMIT 1")
    suspend fun findByUrl(url: String): PortalBookmarkEntity?

    @Query("DELETE FROM portal_bookmarks WHERE id = :id")
    suspend fun deleteBookmarkById(id: Long)
}

@Dao
interface AlertEventDao {
    @Query("SELECT * FROM alert_events ORDER BY createdAt DESC LIMIT 100")
    fun observeAlerts(): Flow<List<AlertEventEntity>>

    @Query("SELECT COUNT(*) FROM alert_events WHERE isRead = 0")
    fun observeUnreadCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: AlertEventEntity): Long

    @Query("UPDATE alert_events SET isRead = 1")
    suspend fun markAllAsRead()

    @Query("DELETE FROM alert_events")
    suspend fun clearAllAlerts()
}

@Dao
interface AppSettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun getSettingsOnce(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: AppSettingsEntity)
}
