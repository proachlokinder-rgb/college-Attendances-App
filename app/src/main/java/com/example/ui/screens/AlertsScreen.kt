package com.example.ui.screens

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AlertEventEntity
import com.example.ui.AttendanceUiState
import com.example.ui.theme.LocalAttendanceColors
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AlertsScreen(
    uiState: AttendanceUiState,
    isActiveTab: Boolean,
    onBackToDashboard: () -> Unit,
    onThresholdChange: (Float) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onToggleWeightedOverall: (Boolean) -> Unit,
    onRequestPermission: () -> Unit,
    onTestNotification: () -> Unit,
    onMarkAllRead: () -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isActiveTab) {
        BackHandler(onBack = onBackToDashboard)
    }

    val settings = uiState.settings
    val statusColors = LocalAttendanceColors.current
    val presets = listOf(70f, 75f, 80f, 85f)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "alerts_header") {
                Text(
                    text = "Alerts & Threshold",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            item(key = "threshold_card") {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, statusColors.cardBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "Minimum Attendance Target",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "Alerts trigger when you fall below this percentage",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = "${settings.thresholdPercent.roundToInt()}%",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }

                        Slider(
                            value = settings.thresholdPercent,
                            onValueChange = { onThresholdChange(it.roundToInt().toFloat()) },
                            valueRange = 50f..95f,
                            steps = 8,
                            modifier = Modifier.testTag("threshold_slider"),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            presets.forEach { preset ->
                                FilterChip(
                                    selected = settings.thresholdPercent.roundToInt() == preset.roundToInt(),
                                    onClick = { onThresholdChange(preset) },
                                    label = { Text("${preset.roundToInt()}%") },
                                )
                            }
                        }
                    }
                }
            }

            item(key = "preferences_card") {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, statusColors.cardBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Device Push Notifications",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = if (uiState.hasNotificationPermission) {
                                        "Send an Android notification when attendance drops below ${settings.thresholdPercent.roundToInt()}%"
                                    } else {
                                        "Permission needed on Android 13+ to show system alerts"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = settings.notificationsEnabled,
                                onCheckedChange = { enabled ->
                                    onToggleNotifications(enabled)
                                    if (enabled && !uiState.hasNotificationPermission) {
                                        onRequestPermission()
                                    }
                                },
                                modifier = Modifier.testTag("notifications_switch"),
                            )
                        }

                        HorizontalDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Weighted Overall Formula",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "Calculate total attended / total conducted classes across all courses",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = settings.weightedOverall,
                                onCheckedChange = onToggleWeightedOverall,
                                modifier = Modifier.testTag("weighted_formula_switch"),
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                if (!uiState.hasNotificationPermission) {
                                    onRequestPermission()
                                }
                                onTestNotification()
                            },
                            modifier = Modifier.fillMaxWidth().testTag("test_alert_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Send Test 75% Alert Notification")
                        }
                    }
                }
            }

            item(key = "history_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Alert History (${uiState.alerts.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (uiState.alerts.isNotEmpty()) {
                        Row {
                            IconButton(
                                onClick = onMarkAllRead,
                                modifier = Modifier.testTag("mark_alerts_read_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MarkEmailRead,
                                    contentDescription = "Mark all alerts as read",
                                )
                            }
                            IconButton(
                                onClick = onClearHistory,
                                modifier = Modifier.testTag("clear_alerts_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteSweep,
                                    contentDescription = "Clear alert history",
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.alerts.isEmpty()) {
                item(key = "alerts_empty") {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = statusColors.safeContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircleOutline,
                                contentDescription = null,
                                tint = statusColors.safe,
                            )
                            Text(
                                text = "No low-attendance alerts triggered yet. Any dip below ${settings.thresholdPercent.roundToInt()}% will appear here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = statusColors.onSafeContainer,
                            )
                        }
                    }
                }
            } else {
                items(uiState.alerts, key = { it.id }) { alert: AlertEventEntity ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (alert.isRead) {
                            MaterialTheme.colorScheme.surface
                        } else {
                            statusColors.dangerContainer.copy(alpha = 0.65f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (alert.isRead) statusColors.cardBorder else statusColors.danger.copy(alpha = 0.35f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.WarningAmber,
                                contentDescription = null,
                                tint = statusColors.danger,
                                modifier = Modifier.size(20.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = alert.title,
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.1f%%", alert.overallPercentage),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColors.danger,
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = alert.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = DateUtils.getRelativeTimeSpanString(
                                        alert.createdAt,
                                        System.currentTimeMillis(),
                                        DateUtils.MINUTE_IN_MILLIS,
                                    ).toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
