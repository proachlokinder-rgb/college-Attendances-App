package com.example.ui.screens

import android.os.Build
import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SubjectEntity
import com.example.domain.SubjectMetrics
import com.example.ui.AttendanceUiState
import com.example.ui.components.AddEditSubjectDialog
import com.example.ui.components.CourseDetailWhatIfSheet
import com.example.ui.components.LowAttendanceBanner
import com.example.ui.components.OverallProgressRing
import com.example.ui.components.SubjectStatusCard
import com.example.ui.theme.LocalAttendanceColors

private enum class CourseFilter {
    ALL,
    BELOW_TARGET,
    SAFE,
}

@Composable
fun DashboardScreen(
    uiState: AttendanceUiState,
    onOpenPortal: () -> Unit,
    onOpenAlerts: () -> Unit,
    onSyncNow: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSaveSubject: (id: Long, name: String, code: String, attended: Int, total: Int, source: String) -> Unit,
    onDeleteSubject: (Long) -> Unit,
    onAttendOne: (SubjectEntity) -> Unit,
    onMissOne: (SubjectEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<SubjectEntity?>(null) }
    var inspectingSubject by remember { mutableStateOf<SubjectMetrics?>(null) }
    var activeFilter by remember { mutableStateOf(CourseFilter.ALL) }

    val metrics = uiState.overallMetrics
    val threshold = uiState.settings.thresholdPercent
    val statusColors = LocalAttendanceColors.current

    val filteredSubjects = remember(metrics.subjects, activeFilter, threshold) {
        when (activeFilter) {
            CourseFilter.ALL -> metrics.subjects
            CourseFilter.BELOW_TARGET -> metrics.subjects.filter { it.percentage < threshold }
            CourseFilter.SAFE -> metrics.subjects.filter { it.percentage >= threshold }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
        ) {
            // Top Academic Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(8.dp).size(22.dp),
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        val syncSub = when {
                            uiState.isBackgroundSyncing -> uiState.syncStep.label
                            uiState.settings.lastSyncTimestamp > 0L -> {
                                val rel = DateUtils.getRelativeTimeSpanString(
                                    uiState.settings.lastSyncTimestamp,
                                    System.currentTimeMillis(),
                                    DateUtils.MINUTE_IN_MILLIS,
                                )
                                "Auto-synced $rel"
                            }
                            uiState.savedPortal.hasCredentials -> "Auto-sync ready"
                            else -> "Encrypted on-device tracker"
                        }
                        Text(
                            text = syncSub,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (uiState.savedPortal.hasCredentials) {
                        IconButton(
                            onClick = onSyncNow,
                            enabled = !uiState.isBackgroundSyncing,
                            modifier = Modifier.testTag("sync_now_top_button"),
                        ) {
                            if (uiState.isBackgroundSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Sync,
                                    contentDescription = "Sync attendance in background",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier.testTag("add_subject_top_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Add course manually",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Live Background Sync Pill
            AnimatedVisibility(
                visible = uiState.isBackgroundSyncing,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 10.dp)
                        .testTag("background_sync_pill"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = uiState.syncStep.label.ifBlank { "Syncing attendance in background..." },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            // Background Sync Error Notice (if portal login failed or needed attention)
            AnimatedVisibility(
                visible = !uiState.isBackgroundSyncing && !uiState.backgroundSyncError.isNullOrBlank(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 10.dp)
                        .testTag("background_sync_error_banner"),
                    shape = MaterialTheme.shapes.medium,
                    color = statusColors.warningContainer,
                    border = BorderStroke(1.dp, statusColors.warning.copy(alpha = 0.4f)),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = null,
                            tint = statusColors.warning,
                        )
                        Text(
                            text = uiState.backgroundSyncError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = statusColors.onWarningContainer,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onOpenPortal) {
                            Text("Fix", color = statusColors.onWarningContainer, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (metrics.subjects.isEmpty()) {
                DashboardEmptyState(
                    hasCredentials = uiState.savedPortal.hasCredentials,
                    isSyncing = uiState.isBackgroundSyncing,
                    onOpenPortal = onOpenPortal,
                    onSyncNow = onSyncNow,
                    onAddManually = { showAddDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !uiState.hasNotificationPermission &&
                        uiState.settings.notificationsEnabled
                    ) {
                        item(key = "notif_prompt") {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.NotificationsActive,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = "Enable notifications for below-${threshold.toInt()}% alerts",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                    TextButton(
                                        onClick = onRequestNotificationPermission,
                                        modifier = Modifier.testTag("enable_notifications_button"),
                                    ) {
                                        Text("Allow")
                                    }
                                }
                            }
                        }
                    }

                    item(key = "overall_hero") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("overall_hero_card"),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, statusColors.cardBorder),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                                ) {
                                    OverallProgressRing(
                                        percentage = metrics.overallPercentage,
                                        threshold = threshold,
                                        status = metrics.status,
                                        ringSize = 136.dp,
                                    )

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = "Overall Attendance",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "${metrics.totalAttended} of ${metrics.totalClasses} classes attended",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )

                                        val summaryBadge = when {
                                            metrics.totalClasses == 0 -> "No classes logged"
                                            metrics.overallPercentage < threshold ->
                                                "Need +${metrics.classesNeededForTarget} classes"
                                            metrics.safeToSkipCount > 0 ->
                                                "Can miss ${metrics.safeToSkipCount} safely"
                                            else -> "At ${threshold.toInt()}% boundary"
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (metrics.overallPercentage < threshold) {
                                                statusColors.dangerContainer
                                            } else {
                                                statusColors.safeContainer
                                            },
                                        ) {
                                            Text(
                                                text = summaryBadge,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (metrics.overallPercentage < threshold) {
                                                    statusColors.onDangerContainer
                                                } else {
                                                    statusColors.onSafeContainer
                                                },
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Button(
                                        onClick = {
                                            if (uiState.savedPortal.hasCredentials) {
                                                onSyncNow()
                                            } else {
                                                onOpenPortal()
                                            }
                                        },
                                        enabled = !uiState.isBackgroundSyncing,
                                        modifier = Modifier.weight(1f).testTag("hero_sync_portal_button"),
                                    ) {
                                        Icon(
                                            imageVector = if (uiState.savedPortal.hasCredentials) {
                                                Icons.Filled.Sync
                                            } else {
                                                Icons.Filled.AutoAwesome
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            if (uiState.savedPortal.hasCredentials) {
                                                if (uiState.isBackgroundSyncing) "Syncing..." else "Sync Now"
                                            } else {
                                                "Auto-Login Setup"
                                            }
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { showAddDialog = true },
                                        modifier = Modifier.weight(1f).testTag("hero_add_course_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Add Course")
                                    }
                                }
                            }
                        }
                    }

                    item(key = "low_banner") {
                        LowAttendanceBanner(
                            metrics = metrics,
                            threshold = threshold,
                            onOpenAlerts = onOpenAlerts,
                        )
                    }

                    item(key = "course_filters") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Courses (${filteredSubjects.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = activeFilter == CourseFilter.ALL,
                                    onClick = { activeFilter = CourseFilter.ALL },
                                    label = { Text("All") },
                                )
                                FilterChip(
                                    selected = activeFilter == CourseFilter.BELOW_TARGET,
                                    onClick = { activeFilter = CourseFilter.BELOW_TARGET },
                                    label = { Text("< ${threshold.toInt()}%") },
                                )
                                FilterChip(
                                    selected = activeFilter == CourseFilter.SAFE,
                                    onClick = { activeFilter = CourseFilter.SAFE },
                                    label = { Text("Safe") },
                                )
                            }
                        }
                    }

                    items(
                        items = filteredSubjects,
                        key = { it.subject.id },
                    ) { subjectMetrics ->
                        SubjectStatusCard(
                            item = subjectMetrics,
                            threshold = threshold,
                            onAttendOne = { onAttendOne(subjectMetrics.subject) },
                            onMissOne = { onMissOne(subjectMetrics.subject) },
                            onCardClick = { inspectingSubject = subjectMetrics },
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddEditSubjectDialog(
            initialSubject = null,
            onDismiss = { showAddDialog = false },
            onSave = { id, name, code, attended, total ->
                onSaveSubject(id, name, code, attended, total, SubjectEntity.SOURCE_MANUAL)
                showAddDialog = false
            },
        )
    }

    editingSubject?.let { target ->
        AddEditSubjectDialog(
            initialSubject = target,
            onDismiss = { editingSubject = null },
            onSave = { id, name, code, attended, total ->
                onSaveSubject(id, name, code, attended, total, target.source)
                editingSubject = null
            },
        )
    }

    inspectingSubject?.let { current ->
        val latest = metrics.subjects.find { it.subject.id == current.subject.id } ?: current
        CourseDetailWhatIfSheet(
            item = latest,
            threshold = threshold,
            onDismiss = { inspectingSubject = null },
            onEdit = {
                editingSubject = latest.subject
                inspectingSubject = null
            },
            onDelete = {
                onDeleteSubject(latest.subject.id)
                inspectingSubject = null
            },
            onApplySimulation = { newAttended, newTotal ->
                onSaveSubject(
                    latest.subject.id,
                    latest.subject.name,
                    latest.subject.code,
                    newAttended,
                    newTotal,
                    latest.subject.source,
                )
                inspectingSubject = null
            },
        )
    }
}

@Composable
private fun DashboardEmptyState(
    hasCredentials: Boolean,
    isSyncing: Boolean,
    onOpenPortal: () -> Unit,
    onSyncNow: () -> Unit,
    onAddManually: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_academic_empty),
            contentDescription = "Illustration of student desk with 75 percent attendance ring",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(MaterialTheme.shapes.large),
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.empty_state_title),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.empty_state_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(24.dp))
        if (hasCredentials) {
            Button(
                onClick = onSyncNow,
                enabled = !isSyncing,
                modifier = Modifier.fillMaxWidth().testTag("empty_sync_now_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Sync,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isSyncing) "Syncing in Background..." else "Fetch Attendance Now")
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenPortal,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Edit Saved Portal Login")
            }
        } else {
            Button(
                onClick = onOpenPortal,
                modifier = Modifier.fillMaxWidth().testTag("empty_connect_portal_button"),
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.connect_portal_cta))
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onAddManually,
            modifier = Modifier.fillMaxWidth().testTag("empty_add_subject_button"),
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.add_subject_cta))
        }
    }
}
