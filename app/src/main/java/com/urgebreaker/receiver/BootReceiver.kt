package com.urgebreaker.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.urgebreaker.UrgeApplication
import com.urgebreaker.monitor.UrgeMonitorService
import com.urgebreaker.util.PermissionHelper

/**
 * BootReceiver — Restores Urge Breaker protection after device reboot or app update.
 *
 * Respects Android 12+ (API 31+) foreground service startup restrictions by verifying:
 * 1. User has completed onboarding and explicitly enabled monitoring.
 * 2. Usage Access and Overlay permissions are currently granted.
 *
 * Catches ForegroundServiceStartNotAllowedException gracefully if OEM restrictions apply.
 */
class BootReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "UrgeBootReceiver"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        Log.i(TAG, "Received broadcast action: $action")

        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val app = context.applicationContext as? UrgeApplication
        val prefs = app?.preferencesRepository

        val isOnboarded = prefs?.isOnboardingCompletedSync() ?: false
        val isMonitoringEnabled = prefs?.isMonitoringEnabledSync() ?: false

        if (!isOnboarded || !isMonitoringEnabled) {
            Log.i(TAG, "Monitoring not enabled by user (onboarded=$isOnboarded, enabled=$isMonitoringEnabled). Not restoring service.")
            return
        }

        val hasUsage = PermissionHelper.hasUsageStatsPermission(context)
        val canOverlay = PermissionHelper.canDrawOverlays(context)

        if (!hasUsage || !canOverlay) {
            Log.w(TAG, "Cannot restore UrgeMonitorService on boot: permissions missing (usage=$hasUsage, overlay=$canOverlay).")
            return
        }

        try {
            Log.i(TAG, "Restoring UrgeMonitorService after $action...")
            UrgeMonitorService.startService(context)
            UrgeWatchdogJobService.scheduleWatchdog(context)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start UrgeMonitorService on boot/update", e)
        }
    }
}
