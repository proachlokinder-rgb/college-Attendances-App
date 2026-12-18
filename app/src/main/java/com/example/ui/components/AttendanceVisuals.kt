package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.SubjectEntity
import com.example.domain.AttendanceCalculator
import com.example.domain.AttendanceStatus
import com.example.domain.OverallMetrics
import com.example.domain.SubjectMetrics
import com.example.ui.theme.LocalAttendanceColors
import java.util.Locale

@Composable
fun statusColorPair(status: AttendanceStatus): Pair<Color, Color> {
    val statusColors = LocalAttendanceColors.current
    return when (status) {
        AttendanceStatus.SAFE -> statusColors.safe to statusColors.safeContainer
        AttendanceStatus.BORDERLINE -> statusColors.warning to statusColors.warningContainer
        AttendanceStatus.CRITICAL -> statusColors.danger to statusColors.dangerContainer
    }
}

@Composable
fun statusTextColor(status: AttendanceStatus): Color {
    val statusColors = LocalAttendanceColors.current
    return when (status) {
        AttendanceStatus.SAFE -> statusColors.onSafeContainer
        AttendanceStatus.BORDERLINE -> statusColors.onWarningContainer
        AttendanceStatus.CRITICAL -> statusColors.onDangerContainer
    }
}

@Composable
fun OverallProgressRing(
    percentage: Float,
    threshold: Float,
    status: AttendanceStatus,
    modifier: Modifier = Modifier,
    ringSize: Dp = 148.dp,
) {
    val (accentColor, _) = statusColorPair(status)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val thresholdColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)

    val animatedProgress by animateFloatAsState(
        targetValue = (percentage / 100f).coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "overall_ring_progress",
    )

    Box(
        modifier = modifier.size(ringSize),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(ringSize)) {
            val strokePx = 14.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)

            // Background track
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )

            // Threshold marker tick on the ring (e.g. 75%)
            val markerAngle = -90f + (threshold.coerceIn(0f, 100f) / 100f) * 360f
            drawArc(
                color = thresholdColor,
                startAngle = markerAngle - 1.5f,
                sweepAngle = 3f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx + 4.dp.toPx(), cap = StrokeCap.Butt),
            )

            // Active progress arc
            if (animatedProgress > 0f) {
                drawArc(
                    color = accentColor,
                    startAngle = -90f,
                    sweepAngle = animatedProgress * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round),
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = String.format(Locale.US, "%.1f%%", percentage),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = when (status) {
                    AttendanceStatus.SAFE -> "On Track"
                    AttendanceStatus.BORDERLINE -> "Near Limit"
                    AttendanceStatus.CRITICAL -> "Below ${threshold.toInt()}%"
                },
                style = MaterialTheme.typography.labelMedium,
                color = accentColor,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun LowAttendanceBanner(
    metrics: OverallMetrics,
    threshold: Float,
    onOpenAlerts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isOverallLow = metrics.totalClasses > 0 && metrics.overallPercentage < threshold
    val lowSubjects = metrics.belowThresholdSubjects
    val visible = isOverallLow || lowSubjects.isNotEmpty()
    val statusColors = LocalAttendanceColors.current

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier,
    ) {
        val bg = if (isOverallLow) statusColors.dangerContainer else statusColors.warningContainer
        val fg = if (isOverallLow) statusColors.onDangerContainer else statusColors.onWarningContainer
        val accent = if (isOverallLow) statusColors.danger else statusColors.warning

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("low_attendance_banner"),
            shape = MaterialTheme.shapes.medium,
            color = bg,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = "Low attendance warning",
                    tint = accent,
                    modifier = Modifier.size(24.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isOverallLow) {
                            "Overall attendance fell below ${threshold.toInt()}%"
                        } else {
                            "${lowSubjects.size} ${if (lowSubjects.size == 1) "course is" else "courses are"} below ${threshold.toInt()}%"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = fg,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    val detailText = if (isOverallLow) {
                        val needed = metrics.classesNeededForTarget
                        val neededLine = if (needed in 1..999) {
                            "Attend your next $needed consecutive ${if (needed == 1) "class" else "classes"} to recover to ${threshold.toInt()}%."
                        } else {
                            "Attendance recovery requires consecutive present marks."
                        }
                        if (lowSubjects.isNotEmpty()) {
                            "$neededLine Lowest: ${lowSubjects.first().subject.name} (${String.format(Locale.US, "%.1f%%", lowSubjects.first().percentage)})."
                        } else {
                            neededLine
                        }
                    } else {
                        val names = lowSubjects.take(2).joinToString(", ") {
                            "${it.subject.name} (${String.format(Locale.US, "%.0f%%", it.percentage)})"
                        }
                        val extra = if (lowSubjects.size > 2) " +${lowSubjects.size - 2} more" else ""
                        "Watch out: $names$extra need recovery classes."
                    }
                    Text(
                        text = detailText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = fg.copy(alpha = 0.9f),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(
                        onClick = onOpenAlerts,
                        modifier = Modifier.testTag("banner_view_alerts_button"),
                    ) {
                        Text(
                            text = "Alert Settings & Log",
                            color = accent,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SubjectStatusCard(
    item: SubjectMetrics,
    threshold: Float,
    onAttendOne: () -> Unit,
    onMissOne: () -> Unit,
    onCardClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (accent, container) = statusColorPair(item.status)
    val onContainer = statusTextColor(item.status)
    val statusColors = LocalAttendanceColors.current
    val animatedBar by animateFloatAsState(
        targetValue = (item.percentage / 100f).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "subject_bar",
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onCardClick)
            .testTag("subject_card_${item.subject.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, statusColors.cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = item.subject.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (item.subject.code.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Text(
                                    text = item.subject.code,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(
                            text = "${item.subject.attendedClasses}/${item.subject.totalClasses} classes",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (item.subject.source == SubjectEntity.SOURCE_PORTAL) {
                            Text(
                                text = "• Portal",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = container,
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1f%%", item.percentage),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = MaterialTheme.typography.displayMedium.fontFamily,
                        ),
                        color = onContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Progress Bar with 75% Target Tick
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                val trackColor = MaterialTheme.colorScheme.surfaceVariant
                val tickColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                ) {
                    drawRect(color = trackColor, size = size)
                    drawRect(
                        color = accent,
                        size = Size(width = size.width * animatedBar, height = size.height),
                    )
                    val tickX = size.width * (threshold / 100f).coerceIn(0.1f, 0.95f)
                    drawLine(
                        color = tickColor,
                        start = Offset(tickX, 0f),
                        end = Offset(tickX, size.height),
                        strokeWidth = 2.dp.toPx(),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val isSafe = item.percentage >= threshold
                    Icon(
                        imageVector = if (isSafe) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp),
                    )
                    val guidance = when {
                        item.subject.totalClasses == 0 -> "No lectures logged yet"
                        !isSafe -> "Attend next ${item.classesNeededForTarget} to hit ${threshold.toInt()}%"
                        item.safeToSkipCount > 0 -> "Safe to miss ${item.safeToSkipCount} ${if (item.safeToSkipCount == 1) "class" else "classes"}"
                        else -> "On the edge — don't miss next"
                    }
                    Text(
                        text = guidance,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isSafe) MaterialTheme.colorScheme.onSurfaceVariant else accent,
                        fontWeight = if (isSafe) FontWeight.Medium else FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(
                        onClick = onAttendOne,
                        modifier = Modifier.testTag("attend_btn_${item.subject.id}"),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = statusColors.safeContainer,
                            contentColor = statusColors.onSafeContainer,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Mark one class attended",
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "Present", style = MaterialTheme.typography.labelMedium)
                    }

                    OutlinedButton(
                        onClick = onMissOne,
                        modifier = Modifier.testTag("miss_btn_${item.subject.id}"),
                        border = BorderStroke(1.dp, statusColors.danger.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = statusColors.danger,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Remove,
                            contentDescription = "Mark one class missed",
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "Missed", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
fun AddEditSubjectDialog(
    initialSubject: SubjectEntity? = null,
    onDismiss: () -> Unit,
    onSave: (id: Long, name: String, code: String, attended: Int, total: Int) -> Unit,
) {
    var name by remember { mutableStateOf(initialSubject?.name ?: "") }
    var code by remember { mutableStateOf(initialSubject?.code ?: "") }
    var attendedStr by remember { mutableStateOf(initialSubject?.attendedClasses?.toString() ?: "") }
    var totalStr by remember { mutableStateOf(initialSubject?.totalClasses?.toString() ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialSubject == null) "Add Course" else "Edit Course",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("Subject Name") },
                    placeholder = { Text("e.g. Data Structures") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("subject_name_input"),
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Course Code (optional)") },
                    placeholder = { Text("e.g. CS201") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = attendedStr,
                        onValueChange = { attendedStr = it.filter { ch -> ch.isDigit() }; errorMsg = null },
                        label = { Text("Attended") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("subject_attended_input"),
                    )
                    OutlinedTextField(
                        value = totalStr,
                        onValueChange = { totalStr = it.filter { ch -> ch.isDigit() }; errorMsg = null },
                        label = { Text("Total") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("subject_total_input"),
                    )
                }
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val att = attendedStr.toIntOrNull()
                    val tot = totalStr.toIntOrNull()
                    when {
                        name.isBlank() -> errorMsg = "Enter a subject name."
                        att == null || tot == null || tot <= 0 -> errorMsg = "Total classes must be greater than 0."
                        att > tot -> errorMsg = "Attended classes cannot exceed total classes."
                        else -> onSave(initialSubject?.id ?: 0L, name.trim(), code.trim(), att, tot)
                    }
                },
                modifier = Modifier.testTag("save_subject_button"),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseDetailWhatIfSheet(
    item: SubjectMetrics,
    threshold: Float,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onApplySimulation: (newAttended: Int, newTotal: Int) -> Unit,
) {
    var extraAttended by remember(item.subject.id) { mutableIntStateOf(0) }
    var extraMissed by remember(item.subject.id) { mutableIntStateOf(0) }

    val simulatedAttended = item.subject.attendedClasses + extraAttended
    val simulatedTotal = item.subject.totalClasses + extraAttended + extraMissed
    val simulatedPct = item.simulate(extraAttended, extraMissed)
    val simulatedStatus = AttendanceCalculator.classifyStatus(simulatedPct, threshold, simulatedTotal)
    val (accent, container) = statusColorPair(simulatedStatus)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.subject.name,
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = "Current: ${item.subject.attendedClasses}/${item.subject.totalClasses} (${String.format(Locale.US, "%.1f%%", item.percentage)})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row {
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_subject_icon")) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit subject")
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_subject_icon")) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Delete subject",
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            HorizontalDivider()

            Text(
                text = "What-If Class Planner",
                style = MaterialTheme.typography.titleMedium,
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = container,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Projected Attendance",
                            style = MaterialTheme.typography.labelLarge,
                            color = statusTextColor(simulatedStatus),
                        )
                        Text(
                            text = "$simulatedAttended / $simulatedTotal classes",
                            style = MaterialTheme.typography.bodyMedium,
                            color = statusTextColor(simulatedStatus).copy(alpha = 0.85f),
                        )
                    }
                    Text(
                        text = String.format(Locale.US, "%.1f%%", simulatedPct),
                        style = MaterialTheme.typography.displayMedium,
                        color = accent,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SimulatorStepper(
                    label = "If I attend",
                    count = extraAttended,
                    onDecrement = { if (extraAttended > 0) extraAttended-- },
                    onIncrement = { extraAttended++ },
                    modifier = Modifier.weight(1f),
                )
                SimulatorStepper(
                    label = "If I miss",
                    count = extraMissed,
                    onDecrement = { if (extraMissed > 0) extraMissed-- },
                    onIncrement = { extraMissed++ },
                    modifier = Modifier.weight(1f),
                )
            }

            if (extraAttended > 0 || extraMissed > 0) {
                Button(
                    onClick = { onApplySimulation(simulatedAttended, simulatedTotal) },
                    modifier = Modifier.fillMaxWidth().testTag("apply_simulation_button"),
                ) {
                    Text("Apply Changes to Saved Record")
                }
            } else {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Done")
                }
            }
        }
    }
}

@Composable
private fun SimulatorStepper(
    label: String,
    count: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text = label, style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(onClick = onDecrement) {
                    Icon(Icons.Filled.Remove, contentDescription = "Decrease $label")
                }
                Text(
                    text = "+$count",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.background(Color.Transparent),
                )
                IconButton(onClick = onIncrement) {
                    Icon(Icons.Filled.Add, contentDescription = "Increase $label")
                }
            }
        }
    }
}
