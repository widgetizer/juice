package com.juice.battery.widget

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context

/**
 * OS-driven JobService that wakes the widget immediately when charging starts
 * (onStartJob) and immediately when unplugged (onStopJob), with zero polling.
 */
class ChargingMonitorJobService : JobService() {

    override fun onStartJob(params: JobParameters?): Boolean {
        JuiceWidgetProvider.requestUpdate(this)
        // Keep job active while charging so onStopJob fires immediately on unplug
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        JuiceWidgetProvider.requestUpdate(this, forceUnplugged = true)
        schedule(this)
        return false
    }

    companion object {
        private const val JOB_ID = 4201

        fun schedule(context: Context) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            if (scheduler.getPendingJob(JOB_ID) != null) return
            val info = JobInfo.Builder(
                JOB_ID,
                ComponentName(context, ChargingMonitorJobService::class.java)
            )
                .setRequiresCharging(true)
                .build()
            scheduler.schedule(info)
        }
    }
}
