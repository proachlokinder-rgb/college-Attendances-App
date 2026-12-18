package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AppDestination
import com.example.ui.AttendanceViewModel
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.PortalScreen
import com.example.ui.theme.Attend75Theme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Attend75Theme {
                Attend75App()
            }
        }
    }
}

@Composable
fun Attend75App(
    viewModel: AttendanceViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.DASHBOARD) }
    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refreshNotificationPermission()
    }

    val requestNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val alertBadgeCount = if (uiState.unreadAlertCount > 0) {
        uiState.unreadAlertCount
    } else {
        uiState.overallMetrics.belowThresholdSubjects.size
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    DestinationIcon(
                                        destination = dest,
                                        selected = selected,
                                        badgeCount = alertBadgeCount,
                                    )
                                },
                                label = { Text(destinationLabel(dest)) },
                                modifier = Modifier.testTag("nav_${dest.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    DestinationIcon(
                                        destination = dest,
                                        selected = selected,
                                        badgeCount = alertBadgeCount,
                                    )
                                },
                                label = { Text(destinationLabel(dest)) },
                                modifier = Modifier.testTag("rail_${dest.name.lowercase()}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentDestination) {
                        AppDestination.DASHBOARD -> {
                            DashboardScreen(
                                uiState = uiState,
                                onOpenPortal = { currentDestination = AppDestination.PORTAL },
                                onOpenAlerts = { currentDestination = AppDestination.ALERTS },
                                onSyncNow = { viewModel.syncNowInBackground(silent = false) },
                                onRequestNotificationPermission = requestNotificationPermission,
                                onSaveSubject = viewModel::saveSubject,
                                onDeleteSubject = viewModel::deleteSubject,
                                onAttendOne = viewModel::incrementAttended,
                                onMissOne = viewModel::incrementMissed,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        AppDestination.PORTAL -> {
                            PortalScreen(
                                uiState = uiState,
                                onBackToDashboard = { currentDestination = AppDestination.DASHBOARD },
                                onSaveCredentialsAndSync = viewModel::savePortalCredentialsAndSync,
                                onSyncNow = { viewModel.syncNowInBackground(silent = false) },
                                onClearCredentials = viewModel::clearSavedCredentials,
                                onToggleAutoSyncOnLaunch = viewModel::toggleAutoSyncOnLaunch,
                                onTogglePeriodicSync = viewModel::togglePeriodicSync,
                                onUpdateSyncIntervalHours = viewModel::updateSyncIntervalHours,
                                onStartExtraction = viewModel::startExtraction,
                                onExtractionCompleted = viewModel::onExtractionCompleted,
                                onToggleCandidate = viewModel::toggleCandidateSelection,
                                onUpdateCandidate = viewModel::updateCandidate,
                                onDismissExtraction = viewModel::dismissExtractionPreview,
                                onConfirmImport = viewModel::confirmImportCandidates,
                                onSaveBookmark = viewModel::savePortalBookmark,
                                onDeleteBookmark = viewModel::deleteBookmark,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        AppDestination.ALERTS -> {
                            AlertsScreen(
                                uiState = uiState,
                                isActiveTab = true,
                                onBackToDashboard = { currentDestination = AppDestination.DASHBOARD },
                                onThresholdChange = viewModel::updateThreshold,
                                onToggleNotifications = viewModel::toggleNotifications,
                                onToggleWeightedOverall = viewModel::toggleWeightedOverall,
                                onRequestPermission = requestNotificationPermission,
                                onTestNotification = viewModel::triggerSampleAlertTest,
                                onMarkAllRead = viewModel::markAllAlertsRead,
                                onClearHistory = viewModel::clearAlertHistory,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DestinationIcon(
    destination: AppDestination,
    selected: Boolean,
    badgeCount: Int,
) {
    val icon = when (destination) {
        AppDestination.DASHBOARD -> if (selected) Icons.Filled.Dashboard else Icons.Outlined.Dashboard
        AppDestination.PORTAL -> if (selected) Icons.Filled.Language else Icons.Outlined.Language
        AppDestination.ALERTS -> if (selected) Icons.Filled.Notifications else Icons.Outlined.Notifications
    }
    val label = destinationLabel(destination)
    if (destination == AppDestination.ALERTS && badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(if (badgeCount > 9) "9+" else badgeCount.toString())
                }
            },
        ) {
            Icon(imageVector = icon, contentDescription = label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = label)
    }
}

@Composable
private fun destinationLabel(destination: AppDestination): String {
    return when (destination) {
        AppDestination.DASHBOARD -> stringResource(R.string.nav_dashboard)
        AppDestination.PORTAL -> stringResource(R.string.nav_portal)
        AppDestination.ALERTS -> stringResource(R.string.nav_alerts)
    }
}
