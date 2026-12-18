package com.example.sync

import android.content.Context
import com.example.data.local.AlertEventEntity
import com.example.data.local.AttendDatabase
import com.example.data.local.SubjectEntity
import com.example.data.repository.AttendanceRepository
import com.example.domain.AttendanceCalculator
import com.example.notifications.ThresholdNotificationManager
import com.example.portal.HeadlessPortalSyncEngine
import com.example.portal.HeadlessSyncResult
import com.example.portal.SyncProgressStep
import com.example.security.PortalCredentialVault
import kotlinx.coroutines.flow.first
import java.util.Locale

sealed class SyncOutcome {
    data class Success(
        val syncedCount: Int,
        val overallPercentage: Float,
        val belowThreshold: Boolean,
    ) : SyncOutcome()

    data class Failure(val message: String) : SyncOutcome()
    data object NoCredentials : SyncOutcome()
}

class AttendanceSyncCoordinator(private val context: Context) {

    private val database = AttendDatabase.getInstance(context)
    private val repository = AttendanceRepository(
        subjectDao = database.subjectDao(),
        bookmarkDao = database.portalBookmarkDao(),
        alertDao = database.alertEventDao(),
        settingsDao = database.appSettingsDao(),
    )
    private val vault = PortalCredentialVault(context)
    private val notificationManager = ThresholdNotificationManager(context)
    private val headlessEngine = HeadlessPortalSyncEngine(context)

    suspend fun performSilentSync(
        onStep: (SyncProgressStep) -> Unit = {},
    ): SyncOutcome {
        val credentials = vault.loadCredentials() ?: return SyncOutcome.NoCredentials
        val existingSubjects = repository.subjects.first()
        val settingsBefore = repository.getSettingsOnce()
        val metricsBefore = AttendanceCalculator.calculateOverall(
            subjects = existingSubjects,
            threshold = settingsBefore.thresholdPercent,
            weightedOverall = settingsBefore.weightedOverall,
        )

        return when (val syncResult = headlessEngine.sync(credentials, onStep)) {
            is HeadlessSyncResult.Success -> {
                val entities = syncResult.subjects.map {
                    SubjectEntity(
                        name = it.name,
                        code = it.code,
                        attendedClasses = it.attended,
                        totalClasses = it.total,
                        source = SubjectEntity.SOURCE_PORTAL,
                    )
                }
                repository.syncPortalSubjects(
                    importedSubjects = entities,
                    replaceExistingPortal = true,
                    portalUrl = syncResult.resolvedUrl,
                )

                val mergedSubjects = existingSubjects.filter {
                    it.source != SubjectEntity.SOURCE_PORTAL
                } + entities

                val settingsAfter = repository.getSettingsOnce()
                val metricsAfter = AttendanceCalculator.calculateOverall(
                    subjects = mergedSubjects,
                    threshold = settingsAfter.thresholdPercent,
                    weightedOverall = settingsAfter.weightedOverall,
                )

                repository.updateSettings {
                    it.copy(
                        lastSyncStatusMessage = "Synced ${entities.size} courses automatically",
                        lastSyncSucceeded = true,
                    )
                }

                evaluateThresholdsAndAlert(
                    repository = repository,
                    notificationManager = notificationManager,
                    metricsAfter = metricsAfter,
                    previousOverall = metricsBefore.overallPercentage,
                    previousTotal = metricsBefore.totalClasses,
                    threshold = settingsAfter.thresholdPercent,
                    notificationsEnabled = settingsAfter.notificationsEnabled,
                    forceNotifyIfBelow = true,
                )

                SyncOutcome.Success(
                    syncedCount = entities.size,
                    overallPercentage = metricsAfter.overallPercentage,
                    belowThreshold = metricsAfter.overallPercentage < settingsAfter.thresholdPercent,
                )
            }

            is HeadlessSyncResult.Failure -> {
                repository.updateSettings {
                    it.copy(
                        lastSyncStatusMessage = syncResult.reason,
                        lastSyncSucceeded = false,
                    )
                }
                SyncOutcome.Failure(syncResult.reason)
            }
        }
    }

    companion object {
        suspend fun evaluateThresholdsAndAlert(
            repository: AttendanceRepository,
            notificationManager: ThresholdNotificationManager,
            metricsAfter: com.example.domain.OverallMetrics,
            previousOverall: Float,
            previousTotal: Int,
            threshold: Float,
            notificationsEnabled: Boolean,
            forceNotifyIfBelow: Boolean,
        ) {
            if (metricsAfter.totalClasses <= 0) return

            val overallBelow = metricsAfter.overallPercentage < threshold
            val crossedBelow = (previousTotal == 0 || previousOverall >= threshold) && overallBelow
            val worsenedBelow = overallBelow && metricsAfter.overallPercentage < previousOverall

            if (overallBelow && (crossedBelow || worsenedBelow || forceNotifyIfBelow)) {
                val message = notificationManager.formatOverallAlertMessage(
                    overallPercentage = metricsAfter.overallPercentage,
                    threshold = threshold,
                    classesNeeded = metricsAfter.classesNeededForTarget,
                    belowSubjectsCount = metricsAfter.belowThresholdSubjects.size,
                )
                val title = "Attendance Alert: ${String.format(Locale.US, "%.1f%%", metricsAfter.overallPercentage)}"
                repository.logAlert(
                    AlertEventEntity(
                        title = title,
                        message = message,
                        overallPercentage = metricsAfter.overallPercentage,
                        thresholdPercentage = threshold,
                    )
                )
                if (notificationsEnabled) {
                    notificationManager.showLowAttendanceNotification(
                        title = title,
                        message = message,
                        notificationId = ThresholdNotificationManager.NOTIFICATION_ID_OVERALL,
                    )
                }
                repository.updateSettings { it.copy(lastNotifiedOverallBelow = true) }
            } else if (!overallBelow) {
                repository.updateSettings { it.copy(lastNotifiedOverallBelow = false) }
                val worstSubject = metricsAfter.belowThresholdSubjects.firstOrNull()
                if (worstSubject != null && forceNotifyIfBelow) {
                    val subPct = String.format(Locale.US, "%.1f%%", worstSubject.percentage)
                    val targetStr = String.format(Locale.US, "%.0f%%", threshold)
                    val msg = "${worstSubject.subject.name} is at $subPct (below $targetStr). Attend next ${worstSubject.classesNeededForTarget} classes to recover."
                    repository.logAlert(
                        AlertEventEntity(
                            title = "${worstSubject.subject.name} Low Attendance",
                            message = msg,
                            overallPercentage = metricsAfter.overallPercentage,
                            thresholdPercentage = threshold,
                            subjectName = worstSubject.subject.name,
                        )
                    )
                    if (notificationsEnabled) {
                        notificationManager.showLowAttendanceNotification(
                            title = "Course Warning: ${worstSubject.subject.name}",
                            message = msg,
                            notificationId = ThresholdNotificationManager.NOTIFICATION_ID_SUBJECT,
                        )
                    }
                }
            }
        }
    }
}
