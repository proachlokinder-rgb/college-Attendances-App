package com.example.sync

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import java.util.concurrent.TimeUnit

object BackgroundSyncScheduler {

    private const val JOB_ID_PERIODIC_SYNC = 7500

    fun schedulePeriodicSync(context: Context, intervalHours: Int = 6) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        val intervalMillis = TimeUnit.HOURS.toMillis(intervalHours.coerceIn(1, 24).toLong())
        val component = ComponentName(context, PortalSyncJobService::class.java)
        val jobInfo = JobInfo.Builder(JOB_ID_PERIODIC_SYNC, component)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(intervalMillis)
            .setPersisted(false)
            .build()
        try {
            scheduler.schedule(jobInfo)
        } catch (_: SecurityException) {
            // Fall back to non-network-constrained periodic job if system denies connectivity constraint
            val fallbackJob = JobInfo.Builder(JOB_ID_PERIODIC_SYNC, component)
                .setPeriodic(intervalMillis)
                .setPersisted(false)
                .build()
            scheduler.schedule(fallbackJob)
        }
    }

    fun cancelPeriodicSync(context: Context) {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        scheduler.cancel(JOB_ID_PERIODIC_SYNC)
    }
}
