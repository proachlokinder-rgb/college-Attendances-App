package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import java.util.Locale

class ThresholdNotificationManager(private val context: Context) {

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channelId = context.getString(R.string.notification_channel_id)
            val name = context.getString(R.string.notification_channel_name)
            val desc = context.getString(R.string.notification_channel_desc)
            val channel = NotificationChannel(
                channelId,
                name,
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = desc
                enableVibration(true)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showLowAttendanceNotification(
        title: String,
        message: String,
        notificationId: Int = NOTIFICATION_ID_OVERALL,
    ): Boolean {
        ensureChannel()
        if (!hasNotificationPermission()) return false

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val channelId = context.getString(R.string.notification_channel_id)
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_attend)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun formatOverallAlertMessage(
        overallPercentage: Float,
        threshold: Float,
        classesNeeded: Int,
        belowSubjectsCount: Int,
    ): String {
        val pctFormatted = String.format(Locale.US, "%.1f%%", overallPercentage)
        val targetFormatted = String.format(Locale.US, "%.0f%%", threshold)
        return buildString {
            append("Overall attendance is $pctFormatted (below $targetFormatted). ")
            if (classesNeeded > 0 && classesNeeded != Int.MAX_VALUE) {
                append("Attend your next $classesNeeded consecutive ${if (classesNeeded == 1) "class" else "classes"} to recover.")
            }
            if (belowSubjectsCount > 0) {
                append(" $belowSubjectsCount ${if (belowSubjectsCount == 1) "course is" else "courses are"} under $targetFormatted.")
            }
        }
    }

    companion object {
        const val NOTIFICATION_ID_OVERALL = 7501
        const val NOTIFICATION_ID_SUBJECT = 7502
    }
}
