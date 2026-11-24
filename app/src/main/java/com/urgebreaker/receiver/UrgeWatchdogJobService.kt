package com.urgebreaker.receiver

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.util.Log
import com.urgebreaker.UrgeApplication
import com.urgebreaker.monitor.UrgeMonitorService
import com.urgebreaker.util.PermissionHelper

/**
 * Native Android JobService watchdog that ensures UrgeMonitorService remains active
 * if terminated by OEM battery management (e.g. Vivo iManager / Samsung deep sleep).
 *
 * Runs periodically with ZERO external dependencies and zero battery drain.
 */
class UrgeWatchdogJobService : JobService() {

    override fun onStartJob(params: JobParameters?): Boolean {
        Log.i(TAG, "Watchdog execution triggered.")
        val app = applicationContext as? UrgeApplication
        val prefs = app?.preferencesRepository

        val isMonitoringEnabled = prefs?.isMonitoringEnabledSync() ?: false
        val isOnboarded = prefs?.isOnboardingCompletedSync() ?: false
        val hasUsage = PermissionHelper.hasUsageStatsPermission(this)
        val canOverlay = PermissionHelper.canDrawOverlays(this)

        if (isOnboarded && isMonitoringEnabled && hasUsage && canOverlay) {
            if (!UrgeMonitorService.isRunning) {
                Log.w(TAG, "Watchdog detected UrgeMonitorService was stopped! Self-healing and restarting service...")
                try {
                    UrgeMonitorService.startService(this)
                } catch (e: Exception) {
                    Log.e(TAG, "Watchdog failed to restart UrgeMonitorService", e)
                }
            } else {
                Log.i(TAG, "Watchdog verified UrgeMonitorService is healthy and active.")
            }
        }

        jobFinished(params, false)
        return false
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        return true
    }

    companion object {
        private const val TAG = "UrgeWatchdog"
        private const val JOB_ID = 9001
        private const val PERIOD_MS = 15 * 60 * 1000L // 15 minutes (minimum Android periodic interval)

        fun scheduleWatchdog(context: Context) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            val component = ComponentName(context, UrgeWatchdogJobService::class.java)

            val builder = JobInfo.Builder(JOB_ID, component)
                .setPeriodic(PERIOD_MS)
                .setPersisted(true)

            try {
                scheduler.schedule(builder.build())
                Log.i(TAG, "Scheduled watchdog JobScheduler job with 15m period.")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to schedule watchdog job", e)
            }
        }

        fun cancelWatchdog(context: Context) {
            val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            try {
                scheduler.cancel(JOB_ID)
                Log.i(TAG, "Cancelled watchdog job.")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to cancel watchdog job", e)
            }
        }
    }
}
