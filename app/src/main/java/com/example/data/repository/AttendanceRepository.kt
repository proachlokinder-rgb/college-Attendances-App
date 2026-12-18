package com.example.data.repository

import com.example.data.local.AlertEventDao
import com.example.data.local.AlertEventEntity
import com.example.data.local.AppSettingsDao
import com.example.data.local.AppSettingsEntity
import com.example.data.local.PortalBookmarkDao
import com.example.data.local.PortalBookmarkEntity
import com.example.data.local.SubjectDao
import com.example.data.local.SubjectEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class AttendanceRepository(
    private val subjectDao: SubjectDao,
    private val bookmarkDao: PortalBookmarkDao,
    private val alertDao: AlertEventDao,
    private val settingsDao: AppSettingsDao,
) {
    val subjects: Flow<List<SubjectEntity>> = subjectDao.observeAllSubjects()
    val bookmarks: Flow<List<PortalBookmarkEntity>> = bookmarkDao.observeBookmarks()
    val alerts: Flow<List<AlertEventEntity>> = alertDao.observeAlerts()
    val unreadAlertCount: Flow<Int> = alertDao.observeUnreadCount()
    val settings: Flow<AppSettingsEntity> = settingsDao.observeSettings().map { it ?: AppSettingsEntity() }

    suspend fun getSettingsOnce(): AppSettingsEntity {
        return settingsDao.getSettingsOnce() ?: AppSettingsEntity().also {
            settingsDao.upsertSettings(it)
        }
    }

    suspend fun updateSettings(transform: (AppSettingsEntity) -> AppSettingsEntity) {
        val current = getSettingsOnce()
        settingsDao.upsertSettings(transform(current))
    }

    suspend fun addOrUpdateSubject(subject: SubjectEntity) {
        if (subject.id == 0L) {
            subjectDao.insertSubject(subject)
        } else {
            subjectDao.updateSubject(subject)
        }
    }

    suspend fun deleteSubject(id: Long) {
        subjectDao.deleteSubjectById(id)
    }

    suspend fun syncPortalSubjects(
        importedSubjects: List<SubjectEntity>,
        replaceExistingPortal: Boolean,
        portalUrl: String,
    ) {
        val now = System.currentTimeMillis()
        val tagged = importedSubjects.map {
            it.copy(
                id = 0L,
                source = SubjectEntity.SOURCE_PORTAL,
                lastSyncedAt = now,
            )
        }
        if (replaceExistingPortal) {
            subjectDao.replacePortalSubjects(tagged)
        } else {
            subjectDao.insertAll(tagged)
        }
        updateSettings {
            it.copy(
                activePortalUrl = portalUrl.ifBlank { it.activePortalUrl },
                lastSyncTimestamp = now,
            )
        }
        if (portalUrl.isNotBlank()) {
            saveOrTouchBookmark(url = portalUrl, syncedAt = now)
        }
    }

    suspend fun saveOrTouchBookmark(
        url: String,
        title: String? = null,
        syncedAt: Long? = null,
    ) {
        val normalized = url.trim()
        if (normalized.isBlank()) return
        val existing = bookmarkDao.findByUrl(normalized)
        val now = System.currentTimeMillis()
        if (existing != null) {
            bookmarkDao.upsertBookmark(
                existing.copy(
                    title = title?.takeIf { it.isNotBlank() } ?: existing.title,
                    lastVisitedAt = now,
                    lastSyncedAt = syncedAt ?: existing.lastSyncedAt,
                )
            )
        } else {
            val inferredTitle = title?.takeIf { it.isNotBlank() } ?: inferHostTitle(normalized)
            bookmarkDao.upsertBookmark(
                PortalBookmarkEntity(
                    title = inferredTitle,
                    url = normalized,
                    lastVisitedAt = now,
                    lastSyncedAt = syncedAt ?: 0L,
                )
            )
        }
    }

    suspend fun deleteBookmark(id: Long) {
        bookmarkDao.deleteBookmarkById(id)
    }

    suspend fun logAlert(alert: AlertEventEntity) {
        alertDao.insertAlert(alert)
    }

    suspend fun markAllAlertsRead() {
        alertDao.markAllAsRead()
    }

    suspend fun clearAlertHistory() {
        alertDao.clearAllAlerts()
    }

    private fun inferHostTitle(url: String): String {
        val stripped = url
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .removePrefix("www.")
        return stripped.ifBlank { "College Portal" }
    }
}
