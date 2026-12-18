package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AlertEventEntity
import com.example.data.local.AppSettingsEntity
import com.example.data.local.AttendDatabase
import com.example.data.local.PortalBookmarkEntity
import com.example.data.local.SubjectEntity
import com.example.data.repository.AttendanceRepository
import com.example.domain.AttendanceCalculator
import com.example.domain.OverallMetrics
import com.example.notifications.ThresholdNotificationManager
import com.example.portal.ExtractedSubjectCandidate
import com.example.portal.SmartTableExtractor
import com.example.portal.SyncProgressStep
import com.example.security.PortalCredentialVault
import com.example.security.PortalCredentials
import com.example.sync.AttendanceSyncCoordinator
import com.example.sync.BackgroundSyncScheduler
import com.example.sync.SyncOutcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

enum class AppDestination {
    DASHBOARD,
    PORTAL,
    ALERTS,
}

data class SavedPortalSummary(
    val hasCredentials: Boolean = false,
    val loginUrl: String = "",
    val attendanceUrl: String = "",
    val studentId: String = "",
)

data class AttendanceUiState(
    val overallMetrics: OverallMetrics = AttendanceCalculator.calculateOverall(emptyList()),
    val settings: AppSettingsEntity = AppSettingsEntity(),
    val bookmarks: List<PortalBookmarkEntity> = emptyList(),
    val alerts: List<AlertEventEntity> = emptyList(),
    val unreadAlertCount: Int = 0,
    val savedPortal: SavedPortalSummary = SavedPortalSummary(),
    val syncStep: SyncProgressStep = SyncProgressStep.IDLE,
    val isBackgroundSyncing: Boolean = false,
    val backgroundSyncError: String? = null,
    val extractedCandidates: List<ExtractedSubjectCandidate>? = null,
    val isExtracting: Boolean = false,
    val extractionPortalUrl: String = "",
    val snackbarMessage: String? = null,
    val hasNotificationPermission: Boolean = true,
)

private data class TransientUiState(
    val savedPortal: SavedPortalSummary = SavedPortalSummary(),
    val syncStep: SyncProgressStep = SyncProgressStep.IDLE,
    val isBackgroundSyncing: Boolean = false,
    val backgroundSyncError: String? = null,
    val extractedCandidates: List<ExtractedSubjectCandidate>? = null,
    val isExtracting: Boolean = false,
    val extractionPortalUrl: String = "",
    val snackbarMessage: String? = null,
    val hasNotificationPermission: Boolean = true,
)

class AttendanceViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val database = AttendDatabase.getInstance(application)
    private val repository = AttendanceRepository(
        subjectDao = database.subjectDao(),
        bookmarkDao = database.portalBookmarkDao(),
        alertDao = database.alertEventDao(),
        settingsDao = database.appSettingsDao(),
    )
    private val vault = PortalCredentialVault(application)
    private val notificationManager = ThresholdNotificationManager(application)
    private val syncCoordinator = AttendanceSyncCoordinator(application)

    private var launchSyncAttempted = false

    private val transientState = MutableStateFlow(
        TransientUiState(
            savedPortal = loadPortalSummary(),
            hasNotificationPermission = notificationManager.hasNotificationPermission(),
        )
    )

    val uiState: StateFlow<AttendanceUiState> = combine(
        repository.subjects,
        repository.settings,
        repository.bookmarks,
        repository.alerts,
        repository.unreadAlertCount,
        transientState,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val subjects = values[0] as List<SubjectEntity>
        val settings = values[1] as AppSettingsEntity
        @Suppress("UNCHECKED_CAST")
        val bookmarks = values[2] as List<PortalBookmarkEntity>
        @Suppress("UNCHECKED_CAST")
        val alerts = values[3] as List<AlertEventEntity>
        val unreadCount = values[4] as Int
        val transient = values[5] as TransientUiState

        val metrics = AttendanceCalculator.calculateOverall(
            subjects = subjects,
            threshold = settings.thresholdPercent,
            weightedOverall = settings.weightedOverall,
        )

        AttendanceUiState(
            overallMetrics = metrics,
            settings = settings,
            bookmarks = bookmarks,
            alerts = alerts,
            unreadAlertCount = unreadCount,
            savedPortal = transient.savedPortal,
            syncStep = transient.syncStep,
            isBackgroundSyncing = transient.isBackgroundSyncing,
            backgroundSyncError = transient.backgroundSyncError,
            extractedCandidates = transient.extractedCandidates,
            isExtracting = transient.isExtracting,
            extractionPortalUrl = transient.extractionPortalUrl,
            snackbarMessage = transient.snackbarMessage,
            hasNotificationPermission = transient.hasNotificationPermission,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AttendanceUiState(
            savedPortal = loadPortalSummary(),
            hasNotificationPermission = notificationManager.hasNotificationPermission(),
        ),
    )

    init {
        notificationManager.ensureChannel()
        viewModelScope.launch {
            val settings = repository.getSettingsOnce()
            if (vault.hasCredentials() && settings.periodicSyncEnabled) {
                BackgroundSyncScheduler.schedulePeriodicSync(appContext, settings.syncIntervalHours)
            }
            triggerLaunchAutoSyncIfNeeded()
        }
    }

    private fun loadPortalSummary(): SavedPortalSummary {
        val creds = vault.loadCredentials()
        return if (creds != null) {
            SavedPortalSummary(
                hasCredentials = true,
                loginUrl = creds.loginUrl,
                attendanceUrl = creds.attendanceUrl,
                studentId = creds.studentId,
            )
        } else {
            SavedPortalSummary()
        }
    }

    fun triggerLaunchAutoSyncIfNeeded() {
        if (launchSyncAttempted) return
        launchSyncAttempted = true
        viewModelScope.launch {
            val settings = repository.getSettingsOnce()
            if (!settings.autoSyncOnLaunch || !vault.hasCredentials()) return@launch
            val elapsedMs = System.currentTimeMillis() - settings.lastSyncTimestamp
            if (elapsedMs >= LAUNCH_SYNC_COOLDOWN_MS || settings.lastSyncTimestamp == 0L) {
                syncNowInBackground(silent = true)
            }
        }
    }

    fun savePortalCredentialsAndSync(
        loginUrl: String,
        attendanceUrl: String,
        studentId: String,
        password: String,
    ) {
        val normalizedLogin = SmartTableExtractor.normalizePortalUrl(loginUrl)
        val normalizedAttendance = if (attendanceUrl.isBlank()) {
            ""
        } else {
            SmartTableExtractor.normalizePortalUrl(attendanceUrl)
        }

        if (normalizedLogin.isBlank() || studentId.isBlank() || password.isBlank()) {
            transientState.update {
                it.copy(snackbarMessage = "Enter your college portal URL, student ID, and password.")
            }
            return
        }

        vault.saveCredentials(
            PortalCredentials(
                loginUrl = normalizedLogin,
                attendanceUrl = normalizedAttendance,
                studentId = studentId.trim(),
                password = password,
            )
        )

        viewModelScope.launch {
            repository.saveOrTouchBookmark(url = normalizedLogin, title = null)
            repository.updateSettings {
                it.copy(activePortalUrl = normalizedLogin)
            }
            val updatedSettings = repository.getSettingsOnce()
            if (updatedSettings.periodicSyncEnabled) {
                BackgroundSyncScheduler.schedulePeriodicSync(appContext, updatedSettings.syncIntervalHours)
            }
            transientState.update {
                it.copy(
                    savedPortal = loadPortalSummary(),
                    backgroundSyncError = null,
                )
            }
            syncNowInBackground(silent = false)
        }
    }

    fun clearSavedCredentials() {
        vault.clearCredentials()
        BackgroundSyncScheduler.cancelPeriodicSync(appContext)
        transientState.update {
            it.copy(
                savedPortal = SavedPortalSummary(),
                syncStep = SyncProgressStep.IDLE,
                backgroundSyncError = null,
                snackbarMessage = "Saved portal credentials cleared from this device.",
            )
        }
    }

    fun syncNowInBackground(silent: Boolean = false) {
        if (transientState.value.isBackgroundSyncing) return
        if (!vault.hasCredentials()) {
            if (!silent) {
                transientState.update {
                    it.copy(snackbarMessage = "Save your college portal login in Portal Setup first.")
                }
            }
            return
        }

        viewModelScope.launch {
            transientState.update {
                it.copy(
                    isBackgroundSyncing = true,
                    syncStep = SyncProgressStep.CONNECTING,
                    backgroundSyncError = null,
                )
            }

            when (
                val outcome = syncCoordinator.performSilentSync { step ->
                    transientState.update { it.copy(syncStep = step) }
                }
            ) {
                is SyncOutcome.Success -> {
                    val pctText = String.format(Locale.US, "%.1f%%", outcome.overallPercentage)
                    transientState.update {
                        it.copy(
                            isBackgroundSyncing = false,
                            syncStep = SyncProgressStep.SUCCESS,
                            backgroundSyncError = null,
                            snackbarMessage = if (!silent) {
                                "Updated ${outcome.syncedCount} courses • Overall $pctText"
                            } else null,
                        )
                    }
                }

                is SyncOutcome.Failure -> {
                    transientState.update {
                        it.copy(
                            isBackgroundSyncing = false,
                            syncStep = SyncProgressStep.ERROR,
                            backgroundSyncError = outcome.message,
                            snackbarMessage = if (!silent) outcome.message else null,
                        )
                    }
                }

                SyncOutcome.NoCredentials -> {
                    transientState.update {
                        it.copy(
                            isBackgroundSyncing = false,
                            syncStep = SyncProgressStep.IDLE,
                        )
                    }
                }
            }
        }
    }

    fun toggleAutoSyncOnLaunch(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(autoSyncOnLaunch = enabled) }
        }
    }

    fun togglePeriodicSync(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(periodicSyncEnabled = enabled) }
            val settings = repository.getSettingsOnce()
            if (enabled && vault.hasCredentials()) {
                BackgroundSyncScheduler.schedulePeriodicSync(appContext, settings.syncIntervalHours)
            } else {
                BackgroundSyncScheduler.cancelPeriodicSync(appContext)
            }
        }
    }

    fun updateSyncIntervalHours(hours: Int) {
        val clamped = hours.coerceIn(1, 24)
        viewModelScope.launch {
            repository.updateSettings { it.copy(syncIntervalHours = clamped) }
            val settings = repository.getSettingsOnce()
            if (settings.periodicSyncEnabled && vault.hasCredentials()) {
                BackgroundSyncScheduler.schedulePeriodicSync(appContext, clamped)
            }
        }
    }

    fun refreshNotificationPermission() {
        transientState.update {
            it.copy(hasNotificationPermission = notificationManager.hasNotificationPermission())
        }
    }

    fun clearSnackbar() {
        transientState.update { it.copy(snackbarMessage = null) }
    }

    fun saveSubject(
        id: Long = 0L,
        name: String,
        code: String,
        attended: Int,
        total: Int,
        source: String = SubjectEntity.SOURCE_MANUAL,
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank() || total <= 0 || attended < 0 || attended > total) {
            transientState.update {
                it.copy(snackbarMessage = "Please enter a valid subject name and lecture counts.")
            }
            return
        }
        viewModelScope.launch {
            val previousOverall = uiState.value.overallMetrics.overallPercentage
            val previousTotal = uiState.value.overallMetrics.totalClasses

            repository.addOrUpdateSubject(
                SubjectEntity(
                    id = id,
                    name = cleanName,
                    code = code.trim(),
                    attendedClasses = attended,
                    totalClasses = total,
                    source = source,
                    lastSyncedAt = System.currentTimeMillis(),
                )
            )
            val currentList = uiState.value.overallMetrics.subjects.map { it.subject }.toMutableList()
            val idx = currentList.indexOfFirst { it.id == id && id != 0L }
            val updatedItem = SubjectEntity(id, cleanName, code.trim(), attended, total, source)
            if (idx >= 0) currentList[idx] = updatedItem else currentList.add(updatedItem)

            evaluateAndAlertThreshold(
                subjects = currentList,
                previousOverall = previousOverall,
                previousTotal = previousTotal,
                forceNotifyIfBelow = id == 0L,
            )
        }
    }

    fun incrementAttended(subject: SubjectEntity) {
        viewModelScope.launch {
            val previousOverall = uiState.value.overallMetrics.overallPercentage
            val previousTotal = uiState.value.overallMetrics.totalClasses
            val updated = subject.copy(
                attendedClasses = subject.attendedClasses + 1,
                totalClasses = subject.totalClasses + 1,
                lastSyncedAt = System.currentTimeMillis(),
            )
            repository.addOrUpdateSubject(updated)
            val nextList = uiState.value.overallMetrics.subjects.map {
                if (it.subject.id == subject.id) updated else it.subject
            }
            evaluateAndAlertThreshold(nextList, previousOverall, previousTotal, forceNotifyIfBelow = false)
        }
    }

    fun incrementMissed(subject: SubjectEntity) {
        viewModelScope.launch {
            val previousOverall = uiState.value.overallMetrics.overallPercentage
            val previousTotal = uiState.value.overallMetrics.totalClasses
            val updated = subject.copy(
                totalClasses = subject.totalClasses + 1,
                lastSyncedAt = System.currentTimeMillis(),
            )
            repository.addOrUpdateSubject(updated)
            val nextList = uiState.value.overallMetrics.subjects.map {
                if (it.subject.id == subject.id) updated else it.subject
            }
            evaluateAndAlertThreshold(nextList, previousOverall, previousTotal, forceNotifyIfBelow = true)
        }
    }

    fun deleteSubject(subjectId: Long) {
        viewModelScope.launch {
            repository.deleteSubject(subjectId)
            transientState.update { it.copy(snackbarMessage = "Subject removed") }
        }
    }

    fun startExtraction() {
        transientState.update { it.copy(isExtracting = true) }
    }

    fun onExtractionCompleted(rawJsResult: String?, portalUrl: String) {
        val candidates = SmartTableExtractor.parseExtractionResult(rawJsResult)
        if (candidates.isEmpty()) {
            transientState.update {
                it.copy(
                    isExtracting = false,
                    extractedCandidates = null,
                    snackbarMessage = "No attendance table detected yet. Open your portal's attendance page and try again.",
                )
            }
        } else {
            transientState.update {
                it.copy(
                    isExtracting = false,
                    extractedCandidates = candidates,
                    extractionPortalUrl = portalUrl,
                )
            }
        }
    }

    fun toggleCandidateSelection(tempId: String) {
        transientState.update { state ->
            state.copy(
                extractedCandidates = state.extractedCandidates?.map {
                    if (it.tempId == tempId) it.copy(selected = !it.selected) else it
                }
            )
        }
    }

    fun updateCandidate(tempId: String, name: String, attended: Int, total: Int) {
        transientState.update { state ->
            state.copy(
                extractedCandidates = state.extractedCandidates?.map {
                    if (it.tempId == tempId) {
                        it.copy(
                            name = name.trim().ifBlank { it.name },
                            attended = attended.coerceIn(0, total.coerceAtLeast(1)),
                            total = total.coerceAtLeast(1),
                        )
                    } else it
                }
            )
        }
    }

    fun dismissExtractionPreview() {
        transientState.update { it.copy(extractedCandidates = null, isExtracting = false) }
    }

    fun confirmImportCandidates(replaceExistingPortal: Boolean) {
        val selected = transientState.value.extractedCandidates
            ?.filter { it.selected && it.total > 0 }
            .orEmpty()
        val portalUrl = transientState.value.extractionPortalUrl
        if (selected.isEmpty()) {
            dismissExtractionPreview()
            return
        }

        viewModelScope.launch {
            val previousOverall = uiState.value.overallMetrics.overallPercentage
            val previousTotal = uiState.value.overallMetrics.totalClasses

            val entities = selected.map {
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
                replaceExistingPortal = replaceExistingPortal,
                portalUrl = portalUrl,
            )

            val mergedSubjects = if (replaceExistingPortal) {
                uiState.value.overallMetrics.subjects
                    .map { it.subject }
                    .filter { it.source != SubjectEntity.SOURCE_PORTAL } + entities
            } else {
                uiState.value.overallMetrics.subjects.map { it.subject } + entities
            }

            transientState.update {
                it.copy(
                    extractedCandidates = null,
                    snackbarMessage = "Synced ${entities.size} courses from college portal.",
                )
            }

            evaluateAndAlertThreshold(
                subjects = mergedSubjects,
                previousOverall = previousOverall,
                previousTotal = previousTotal,
                forceNotifyIfBelow = true,
            )
        }
    }

    fun savePortalBookmark(url: String, title: String? = null) {
        val normalized = SmartTableExtractor.normalizePortalUrl(url)
        if (normalized.isBlank()) return
        viewModelScope.launch {
            repository.saveOrTouchBookmark(url = normalized, title = title)
            repository.updateSettings { it.copy(activePortalUrl = normalized) }
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch {
            repository.deleteBookmark(id)
        }
    }

    fun updateThreshold(newThreshold: Float) {
        val clamped = newThreshold.coerceIn(50f, 95f)
        viewModelScope.launch {
            repository.updateSettings { it.copy(thresholdPercent = clamped) }
        }
    }

    fun toggleNotifications(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(notificationsEnabled = enabled) }
        }
    }

    fun toggleWeightedOverall(weighted: Boolean) {
        viewModelScope.launch {
            repository.updateSettings { it.copy(weightedOverall = weighted) }
        }
    }

    fun markAllAlertsRead() {
        viewModelScope.launch {
            repository.markAllAlertsRead()
        }
    }

    fun clearAlertHistory() {
        viewModelScope.launch {
            repository.clearAlertHistory()
        }
    }

    fun triggerSampleAlertTest() {
        val metrics = uiState.value.overallMetrics
        val threshold = uiState.value.settings.thresholdPercent
        val pct = if (metrics.totalClasses > 0) metrics.overallPercentage else 71.5f
        val needed = if (metrics.totalClasses > 0 && metrics.classesNeededForTarget > 0) {
            metrics.classesNeededForTarget
        } else {
            4
        }
        val msg = notificationManager.formatOverallAlertMessage(
            overallPercentage = pct,
            threshold = threshold,
            classesNeeded = needed,
            belowSubjectsCount = metrics.belowThresholdSubjects.size,
        )
        val delivered = notificationManager.showLowAttendanceNotification(
            title = "Attendance Below ${String.format(Locale.US, "%.0f%%", threshold)}",
            message = msg,
        )
        viewModelScope.launch {
            repository.logAlert(
                AlertEventEntity(
                    title = "Low Attendance Alert Test",
                    message = msg,
                    overallPercentage = pct,
                    thresholdPercentage = threshold,
                )
            )
            transientState.update {
                it.copy(
                    snackbarMessage = if (delivered) {
                        "Alert notification sent to your device."
                    } else {
                        "Notification permission needed to show system alerts."
                    }
                )
            }
        }
    }

    private suspend fun evaluateAndAlertThreshold(
        subjects: List<SubjectEntity>,
        previousOverall: Float,
        previousTotal: Int,
        forceNotifyIfBelow: Boolean,
    ) {
        val settings = repository.getSettingsOnce()
        val metrics = AttendanceCalculator.calculateOverall(
            subjects = subjects,
            threshold = settings.thresholdPercent,
            weightedOverall = settings.weightedOverall,
        )
        AttendanceSyncCoordinator.evaluateThresholdsAndAlert(
            repository = repository,
            notificationManager = notificationManager,
            metricsAfter = metrics,
            previousOverall = previousOverall,
            previousTotal = previousTotal,
            threshold = settings.thresholdPercent,
            notificationsEnabled = settings.notificationsEnabled,
            forceNotifyIfBelow = forceNotifyIfBelow,
        )
    }

    companion object {
        private const val LAUNCH_SYNC_COOLDOWN_MS = 5 * 60 * 1000L
    }
}
