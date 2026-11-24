package com.urgebreaker.monitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.inputmethod.InputMethodManager
import androidx.core.app.NotificationCompat
import com.urgebreaker.MainActivity
import com.urgebreaker.R
import com.urgebreaker.UrgeApplication
import com.urgebreaker.data.PreferencesRepository
import com.urgebreaker.model.InterruptionReason
import com.urgebreaker.model.UrgeOutcome
import com.urgebreaker.overlay.UrgeOverlayManager
import com.urgebreaker.util.PermissionHelper
import com.urgebreaker.util.SystemSafetyFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * UrgeMonitorService — Standalone UsageStatsManager-based Foreground Monitoring Engine.
 *
 * Exclusively handles foreground app detection and distraction pauses without AccessibilityService.
 * Completely eliminates UPI, Google Pay, PhonePe, and banking app security blocks by operating
 * via standard Android Usage Access.
 */
class UrgeMonitorService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val mainHandler = Handler(Looper.getMainLooper())
    private var pollingJob: Job? = null

    // Session and Interception state
    @Volatile
    private var approvedPackage: String? = null

    @Volatile
    private var interceptingPackage: String? = null

    @Volatile
    private var interceptingReason: InterruptionReason? = null

    @Volatile
    private var currentForegroundPackage: String? = null

    // In-memory cache of protected packages and countdown duration
    @Volatile
    private var protectedPackagesCache: Set<String> = PreferencesRepository.DEFAULT_PROTECTED_PACKAGES

    @Volatile
    private var countdownDurationCache: Int = 60

    // Payment Safety Mode (Manual)
    @Volatile
    private var isPaymentSafetyMode: Boolean = false

    // Automatic Payment Safety
    @Volatile
    private var isAutoPaymentSafetyEnabled: Boolean = true

    @Volatile
    private var paymentPackagesCache: Set<String> = PreferencesRepository.DEFAULT_PAYMENT_PACKAGES

    @Volatile
    private var isAutoPausedForPayment: Boolean = false

    @Volatile
    private var activePaymentPackage: String? = null

    // Caches of launcher, IME, and launchable package names
    private var launcherPackagesCache: Set<String> = emptySet()
    private var imePackagesCache: Set<String> = emptySet()
    private val launchablePackagesCache = ConcurrentHashMap<String, Boolean>()

    // --- Periodic Usage Tracking ---
    private val usagePrefs by lazy {
        getSharedPreferences("urge_usage_prefs", Context.MODE_PRIVATE)
    }
    private val accumulatedUsageMap = ConcurrentHashMap<String, Long>()
    private val sessionNextThresholdMinutesMap = ConcurrentHashMap<String, Int>()
    private val approvedPackagesSet = ConcurrentHashMap.newKeySet<String>()

    private val reusableEvent = UsageEvents.Event()

    @Volatile
    private var activeTrackingPackage: String? = null

    @Volatile
    private var trackingStartRealtime: Long? = null

    @Volatile
    private var isScreenOn: Boolean = true

    private val periodicTimerRunnable = Runnable {
        checkPeriodicThreshold()
    }

    // UsageStats tracking timestamps
    private var lastProcessedEventTimestamp: Long = 0L

    // Screen State Receiver
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    Log.i(TAG, "[ScreenOff] Screen turned off. Resetting session and usage tracking.")
                    isScreenOn = false
                    val oldPkg = approvedPackage ?: activeTrackingPackage
                    if (oldPkg != null) {
                        resetAccumulatedUsage(oldPkg)
                        approvedPackagesSet.remove(oldPkg)
                    }
                    stopUsageTracking()

                    if (UrgeOverlayManager.isShowing() && interceptingPackage != null) {
                        val pkg = interceptingPackage ?: return
                        val appName = (application as? UrgeApplication)?.appDiscoveryRepository?.getAppDisplayName(pkg) ?: pkg
                        val reason = interceptingReason ?: InterruptionReason.INITIAL_LAUNCH
                        val id = UrgeOverlayManager.currentInterceptionId ?: java.util.UUID.randomUUID().toString()
                        val actualSeconds = UrgeOverlayManager.currentElapsedPauseSeconds
                        recordOutcomeAsync(id, pkg, appName, actualSeconds, UrgeOutcome.RESISTED, reason)
                        resetAccumulatedUsage(pkg)
                        UrgeOverlayManager.dismissOverlay(this@UrgeMonitorService, force = true)
                    }
                    resetSession("screen turned off")
                    stopPollingLoop()
                }
                Intent.ACTION_SCREEN_ON -> {
                    Log.i(TAG, "[ScreenOn] Screen turned on. Resuming polling loop.")
                    isScreenOn = true
                    startPollingLoop()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "UrgeMonitorService created (UsageStatsManager Engine).")
        isRunning = true
        instance = this
        isCurrentlyAutoPaused = false
        notifyMetricsChanged()

        val app = application as? UrgeApplication
        isPaymentSafetyMode = app?.preferencesRepository?.isPaymentSafetyModeSync() ?: false
        isAutoPaymentSafetyEnabled = app?.preferencesRepository?.isAutoPaymentSafetyEnabledSync() ?: true
        paymentPackagesCache = app?.preferencesRepository?.getPaymentPackagesSync() ?: PreferencesRepository.DEFAULT_PAYMENT_PACKAGES

        refreshLauncherPackages()
        refreshImePackages()

        createNotificationChannel()
        startAsForeground()

        // Register screen receiver
        try {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            registerReceiver(screenReceiver, filter)
            Log.i(TAG, "Registered screenReceiver.")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register screenReceiver", e)
        }

        // Subscribe to preferences updates
        if (app != null) {
            serviceScope.launch {
                app.preferencesRepository.protectedPackagesFlow.collect { set ->
                    protectedPackagesCache = set
                    Log.i(TAG, "[Cache] Protected packages updated (${set.size} apps): $set")
                }
            }
            serviceScope.launch {
                app.preferencesRepository.countdownDurationFlow.collect { duration ->
                    countdownDurationCache = duration
                    Log.i(TAG, "[Cache] Countdown duration updated: ${duration}s")
                }
            }
            serviceScope.launch {
                app.preferencesRepository.paymentSafetyModeFlow.collect { enabled ->
                    isPaymentSafetyMode = enabled
                    Log.i(TAG, "[PaymentSafety] Manual Payment Safety Mode updated: $enabled")
                    if (enabled) {
                        pauseUsageTracking()
                        UrgeOverlayManager.dismissOverlay(this@UrgeMonitorService, force = true)
                        resetSession("Payment Safety Mode enabled")
                    }
                    updateNotification()
                }
            }
            serviceScope.launch {
                app.preferencesRepository.autoPaymentSafetyEnabledFlow.collect { enabled ->
                    isAutoPaymentSafetyEnabled = enabled
                    Log.i(TAG, "[PaymentSafety] Automatic Payment Safety updated: $enabled")
                    if (!enabled && isAutoPausedForPayment) {
                        isAutoPausedForPayment = false
                        activePaymentPackage = null
                        isCurrentlyAutoPaused = false
                        updateNotification()
                    }
                }
            }
            serviceScope.launch {
                app.preferencesRepository.paymentPackagesFlow.collect { set ->
                    paymentPackagesCache = set
                    Log.i(TAG, "[PaymentSafety] Configured payment packages updated (${set.size} apps)")
                }
            }
        }

        // Initialize timestamp to current time - 1 second to catch immediate launches
        lastProcessedEventTimestamp = System.currentTimeMillis() - 1000L

        startPollingLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_MONITORING) {
            Log.i(TAG, "UrgeMonitorService received ACTION_STOP_MONITORING from notification.")
            val app = application as? UrgeApplication
            app?.preferencesRepository?.setMonitoringEnabledSync(false)
            serviceScope.launch {
                app?.preferencesRepository?.setMonitoringEnabled(false)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
            stopSelf()
            return START_NOT_STICKY
        }

        if (intent != null) {
            val testSec = intent.getIntExtra("DEV_TEST_INTERVAL_SECONDS", -1)
            if (testSec > 0) {
                DEV_TEST_INTERVAL_SECONDS = testSec
                Log.i(TAG, "[TestMode] DEV_TEST_INTERVAL_SECONDS set to $testSec seconds.")
            } else if (intent.getBooleanExtra("RESET_DEV_TEST_INTERVAL", false)) {
                DEV_TEST_INTERVAL_SECONDS = null
                Log.i(TAG, "[TestMode] DEV_TEST_INTERVAL_SECONDS reset to null.")
            }

            val testCountdown = intent.getIntExtra("DEV_TEST_COUNTDOWN_SECONDS", -1)
            if (testCountdown > 0) {
                countdownDurationCache = testCountdown
                Log.i(TAG, "[TestMode] countdownDurationCache set to $testCountdown seconds.")
            }
        }

        Log.i(TAG, "UrgeMonitorService onStartCommand.")
        isRunning = true
        startAsForeground()
        startPollingLoop()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "Urge Breaker Protection Engine",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Monitors foreground applications mindfully via UsageStatsManager"
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(customStatusText: String? = null): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = Intent(this, UrgeMonitorService::class.java).apply {
            action = ACTION_STOP_MONITORING
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val statusText = customStatusText ?: when {
            isPaymentSafetyMode -> "Protection paused (Manual safety mode)"
            isAutoPausedForPayment -> "Protection paused for ${activePaymentPackage ?: "payment app"}"
            else -> "Mindful focus protection active (UPI & Banking Safe)"
        }

        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Urge Breaker")
            .setContentText(statusText)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .addAction(
                R.drawable.ic_launcher_foreground,
                "Stop Protection",
                stopPendingIntent
            )
            .build()
    }

    private fun startAsForeground() {
        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, 0)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            Log.i(TAG, "Foreground service started successfully with specialUse type.")
        } catch (e: Exception) {
            Log.e(TAG, "Error calling startForeground", e)
        }
    }

    private fun updateNotification(customStatusText: String? = null) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        try {
            nm.notify(NOTIFICATION_ID, buildNotification(customStatusText))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update notification", e)
        }
    }

    private fun startPollingLoop() {
        if (pollingJob?.isActive == true) return

        val usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        if (usageStatsManager == null) {
            Log.e(TAG, "UsageStatsManager not available on this device!")
            return
        }

        pollingJob = serviceScope.launch {
            Log.i(TAG, "[PollingLoop] Started adaptive foreground monitoring loop (base interval: ${POLL_INTERVAL_NORMAL_MS}ms).")
            while (isActive) {
                if (!isScreenOn) {
                    delay(1000)
                    continue
                }

                // Check permissions dynamically — handle runtime revocations gracefully
                if (!PermissionHelper.hasUsageStatsPermission(this@UrgeMonitorService) ||
                    !PermissionHelper.canDrawOverlays(this@UrgeMonitorService)
                ) {
                    Log.w(TAG, "[PollingLoop] Required permissions revoked. Halting monitoring loop.")
                    withContext(Dispatchers.Main) {
                        updateNotification("Permissions required — Protection paused")
                    }
                    delay(2000)
                    continue
                }

                try {
                    pollUsageStats(usageStatsManager)
                } catch (e: Exception) {
                    Log.e(TAG, "Error in pollUsageStats", e)
                }

                // Adaptive delay calculation:
                // Normal: 400ms. In active approved app: 600ms (saves 60% battery). Near threshold: 300ms.
                val nextDelay = when {
                    activeTrackingPackage != null -> {
                        val currentPkg = activeTrackingPackage
                        val start = trackingStartRealtime
                        if (currentPkg != null && start != null) {
                            val elapsed = SystemClock.elapsedRealtime() - start
                            val total = getAccumulatedUsage(currentPkg) + elapsed
                            val threshold = getNextThresholdMs(currentPkg)
                            val remaining = threshold - total
                            if (remaining <= 30_000L || remaining <= (DEV_TEST_INTERVAL_SECONDS?.times(1000L) ?: 30_000L)) {
                                POLL_INTERVAL_NEAR_LIMIT_MS
                            } else {
                                POLL_INTERVAL_IN_APP_MS
                            }
                        } else {
                            POLL_INTERVAL_NORMAL_MS
                        }
                    }
                    else -> POLL_INTERVAL_NORMAL_MS
                }

                delay(nextDelay)
            }
        }
    }

    private fun stopPollingLoop() {
        pollingJob?.cancel()
        pollingJob = null
        Log.i(TAG, "[PollingLoop] Stopped monitoring loop.")
    }

    private suspend fun pollUsageStats(usageStatsManager: UsageStatsManager) {
        val now = System.currentTimeMillis()
        totalPollQueries++

        // Query a window spanning slightly before last processed event up to now
        val beginTime = (lastProcessedEventTimestamp - 1000L).coerceAtLeast(now - 10_000L)

        val queryStartNs = System.nanoTime()
        val events = try {
            usageStatsManager.queryEvents(beginTime, now)
        } catch (e: Exception) {
            Log.e(TAG, "Exception querying UsageEvents", e)
            null
        } ?: return

        val queryDurationUs = (System.nanoTime() - queryStartNs) / 1000
        lastQueryDurationUs = queryDurationUs

        var latestResumedPkg: String? = null
        var latestResumedClass: String? = null
        var latestResumedTimestamp: Long = 0L

        try {
            while (events.hasNextEvent()) {
                events.getNextEvent(reusableEvent)
                if (reusableEvent.eventType == UsageEvents.Event.ACTIVITY_RESUMED &&
                    reusableEvent.timeStamp > lastProcessedEventTimestamp
                ) {
                    latestResumedPkg = reusableEvent.packageName
                    latestResumedClass = reusableEvent.className
                    latestResumedTimestamp = reusableEvent.timeStamp
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Exception iterating UsageEvents", e)
        }

        if (latestResumedPkg != null) {
            val latency = (now - latestResumedTimestamp).coerceAtLeast(0L)
            updateLatencyStats(latency)
            lastProcessedEventTimestamp = latestResumedTimestamp

            Log.i(TAG, "[UsageStats] Resumed '$latestResumedPkg' ($latestResumedClass) latency: ${latency}ms (query took ${queryDurationUs}µs)")

            withContext(Dispatchers.Main) {
                handleForegroundEvent(latestResumedPkg, latestResumedClass)
            }
        }

        // Active tracking inline threshold safeguard
        val currentTracking = activeTrackingPackage
        val start = trackingStartRealtime
        if (currentTracking != null && start != null && isScreenOn) {
            val elapsed = SystemClock.elapsedRealtime() - start
            val total = getAccumulatedUsage(currentTracking) + elapsed
            if (total >= getNextThresholdMs(currentTracking)) {
                withContext(Dispatchers.Main) {
                    checkPeriodicThreshold()
                }
            }
        }
    }

    private fun updateLatencyStats(latencyMs: Long) {
        lastDetectedLatencyMs = latencyMs
        totalEventsCount++
        sumLatencyMs += latencyMs
        averageLatencyMs = sumLatencyMs / totalEventsCount
        if (latencyMs < minLatencyMs) minLatencyMs = latencyMs
        if (latencyMs > maxLatencyMs) maxLatencyMs = latencyMs
        notifyMetricsChanged()
    }

    private fun handleForegroundEvent(packageName: String, className: String?) {
        // If Manual Payment Safety Mode is active, drop all events
        if (isPaymentSafetyMode) {
            return
        }

        // 1. Ignore Urge Breaker itself
        if (SystemSafetyFilter.isUrgeBreaker(packageName) || packageName == applicationContext.packageName) {
            if (isAutoPausedForPayment) {
                handleLeavingPaymentApp(packageName)
            }
            return
        }

        // 2. Ignore transient system packages (keyboards, volume popups, status bar, autofill, etc.)
        if (isTransientPackage(packageName)) {
            return
        }

        // 3. Automatic Payment Safety Check
        if (isAutoPaymentSafetyEnabled) {
            val isPaymentApp = paymentPackagesCache.contains(packageName)
            if (isPaymentApp) {
                handleEnteringPaymentApp(packageName)
                return
            } else if (isAutoPausedForPayment) {
                if (isPaymentAppAuthOrHelper(packageName, className)) {
                    Log.i(TAG, "[PaymentSafety] Auth/credential activity '$packageName' ($className). Protection remains paused.")
                    return
                }
                handleLeavingPaymentApp(packageName)
            }
        }

        // 4. Foreground package transition
        if (packageName != currentForegroundPackage) {
            Log.i(TAG, "[ForegroundChange] From '${currentForegroundPackage ?: "none"}' to '$packageName'")
            currentForegroundPackage = packageName
        }

        // 5. Interception and Session Decision
        evaluatePackageEvent(packageName)
    }

    private fun handleEnteringPaymentApp(packageName: String) {
        if (!isAutoPausedForPayment) {
            Log.i(TAG, "[PaymentSafety] Entered configured payment app '$packageName'. Automatically pausing protection.")
            isAutoPausedForPayment = true
            activePaymentPackage = packageName
            isCurrentlyAutoPaused = true

            UrgeOverlayManager.dismissOverlay(this, force = true)
            val oldPkg = approvedPackage ?: activeTrackingPackage
            if (oldPkg != null) {
                Log.i(TAG, "[SessionReset] User entered payment app. Resetting session timer for '$oldPkg'.")
                resetAccumulatedUsage(oldPkg)
                approvedPackagesSet.remove(oldPkg)
                approvedPackage = null
            }
            stopUsageTracking()
            interceptingPackage = null
            interceptingReason = null

            updateNotification()
        } else {
            if (activePaymentPackage != packageName) {
                Log.i(TAG, "[PaymentSafety] Switched payment apps: '$activePaymentPackage' -> '$packageName'. Protection remains paused.")
                activePaymentPackage = packageName
                updateNotification()
            }
        }
    }

    private fun handleLeavingPaymentApp(newPackageName: String) {
        Log.i(TAG, "[PaymentSafety] Left payment app '${activePaymentPackage ?: "unknown"}' -> navigated to '$newPackageName'. Automatically resuming protection.")
        isAutoPausedForPayment = false
        activePaymentPackage = null
        isCurrentlyAutoPaused = false
        updateNotification()
    }

    private fun isPaymentAppAuthOrHelper(packageName: String, className: String?): Boolean {
        if (isTransientPackage(packageName)) return true

        val lowerPkg = packageName.lowercase()
        val lowerClass = className?.lowercase() ?: ""

        if (lowerPkg.contains("settings")) {
            return lowerClass.contains("credential") ||
                    lowerClass.contains("password") ||
                    lowerClass.contains("confirm") ||
                    lowerClass.contains("pin") ||
                    lowerClass.contains("pattern") ||
                    lowerClass.contains("lock") ||
                    lowerClass.contains("fingerprint") ||
                    lowerClass.contains("biometric")
        }

        return lowerPkg.contains("credential") ||
                lowerPkg.contains("biometric") ||
                lowerPkg.contains("fingerprint") ||
                lowerPkg.contains("authenticator") ||
                lowerClass.contains("credential") ||
                lowerClass.contains("biometric") ||
                lowerClass.contains("auth")
    }

    private fun evaluatePackageEvent(packageName: String) {
        // Case 1: Package is currently the actively approved foreground package
        if (packageName == approvedPackage) {
            Log.i(TAG, "[InterceptionDecision] Package '$packageName' is approved for active session. Allowing uninterrupted access.")
            resumeUsageTracking(packageName)
            return
        }

        // Case 2: Package is currently undergoing an active urge interception overlay
        if (packageName == interceptingPackage && UrgeOverlayManager.isShowing()) {
            Log.i(TAG, "[InterceptionDecision] Overlay already active for '$packageName'. Skipping duplicate trigger.")
            return
        }

        // Case 3: Package is in the protected applications list
        val isProtected = protectedPackagesCache.contains(packageName)
        if (isProtected) {
            // If switching from another protected app, reset the old app's session immediately
            if (approvedPackage != null && approvedPackage != packageName) {
                val oldPkg = approvedPackage!!
                Log.i(TAG, "[SessionReset] Switched from protected app '$oldPkg' to '$packageName'. Resetting '$oldPkg' session.")
                resetAccumulatedUsage(oldPkg)
                approvedPackagesSet.remove(oldPkg)
                approvedPackage = null
                stopUsageTracking()
            }

            // Entering or returning to a protected app starts a fresh session
            interceptProtectedApp(packageName, InterruptionReason.INITIAL_LAUNCH)
            return
        }

        // Case 4: Package is NOT protected (e.g. Launcher, Home, or non-protected app)
        handleNonProtectedPackage(packageName)
    }

    private fun interceptProtectedApp(
        packageName: String,
        reason: InterruptionReason,
        intervalMinutes: Int = getPeriodicIntervalMinutes()
    ) {
        if (!PermissionHelper.canDrawOverlays(this)) {
            Log.w(TAG, "[InterceptionDecision] Cannot draw overlay for '$packageName' - overlay permission missing.")
            return
        }

        pauseUsageTracking()

        val app = application as? UrgeApplication
        val appName = app?.appDiscoveryRepository?.getAppDisplayName(packageName) ?: packageName
        val duration = countdownDurationCache

        Log.i(TAG, "[InterceptionDecision] Intercepting protected app ($reason): $appName ($packageName) with ${duration}s pause [Interval: ${intervalMinutes}m].")
        interceptingPackage = packageName
        interceptingReason = reason

        if (reason == InterruptionReason.PERIODIC_USAGE) {
            approvedPackage = null
        }

        UrgeOverlayManager.showOverlay(
            context = this,
            packageName = packageName,
            appName = appName,
            durationSeconds = duration,
            reason = reason,
            intervalMinutes = intervalMinutes,
            onDisplayed = { interceptionId ->
                val app = application as? UrgeApplication
                if (app != null) {
                    serviceScope.launch {
                        app.statisticsRepository.recordInterceptionDisplayed(
                            id = interceptionId,
                            packageName = packageName,
                            appName = appName,
                            reason = reason
                        )
                    }
                }
            },
            onTakeMeBack = { interceptionId, actualDurationSeconds ->
                handleUserResisted(packageName, appName, actualDurationSeconds, reason, interceptionId)
            },
            onContinue = { interceptionId, actualDurationSeconds ->
                handleUserContinued(packageName, appName, actualDurationSeconds, reason, interceptionId)
            }
        )
    }

    private fun handleUserContinued(
        packageName: String,
        appName: String,
        durationSeconds: Int,
        reason: InterruptionReason,
        interceptionId: String? = null
    ) {
        val id = interceptionId ?: UrgeOverlayManager.currentInterceptionId ?: java.util.UUID.randomUUID().toString()
        Log.i(TAG, "[SessionApproval] User pressed CONTINUE for $appName ($packageName) [Reason: $reason, Id: $id]. Approving session.")
        recordOutcomeAsync(id, packageName, appName, durationSeconds, UrgeOutcome.CONTINUED, reason)

        approvedPackagesSet.add(packageName)
        approvedPackage = packageName
        interceptingPackage = null
        interceptingReason = null

        // For PERIODIC_USAGE, advance the threshold progressively (+10m: 10m -> 20m -> 30m...)
        // DO NOT reset accumulated usage counter! Retain session elapsed time!
        if (reason == InterruptionReason.PERIODIC_USAGE) {
            val currentThreshold = getNextThresholdMinutes(packageName)
            val baseInterval = getPeriodicIntervalMinutes()
            val nextThreshold = currentThreshold + baseInterval
            sessionNextThresholdMinutesMap[packageName] = nextThreshold
            Log.i(TAG, "[ProgressiveCheckIn] Retained session usage for '$packageName' (${getAccumulatedUsage(packageName) / 1000}s). Scheduled next threshold at ${nextThreshold}m.")
        }

        startUsageTracking(packageName)
    }

    private fun handleUserResisted(
        packageName: String,
        appName: String,
        durationSeconds: Int,
        reason: InterruptionReason,
        interceptionId: String? = null
    ) {
        val id = interceptionId ?: UrgeOverlayManager.currentInterceptionId ?: java.util.UUID.randomUUID().toString()
        Log.i(TAG, "[SessionReset] User pressed TAKE ME BACK for $appName ($packageName) [Reason: $reason, Id: $id]. Resetting session and navigating home.")
        recordOutcomeAsync(id, packageName, appName, durationSeconds, UrgeOutcome.RESISTED, reason)

        approvedPackagesSet.remove(packageName)
        approvedPackage = null
        interceptingPackage = null
        interceptingReason = null

        resetAccumulatedUsage(packageName)
        stopUsageTracking()
        resetSession("user pressed TAKE ME BACK")

        // Standard Intent-based Home navigation from Service
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        try {
            startActivity(homeIntent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch home intent", e)
        }
    }

    private fun handleNonProtectedPackage(packageName: String) {
        val isLauncher = isLauncherPackage(packageName)
        val isLaunchable = isLaunchableApp(packageName)

        // Dismiss active overlay if user genuinely went to Home or another app
        if (interceptingPackage != null || UrgeOverlayManager.isShowing()) {
            if (isLauncher || isLaunchable) {
                val pkg = interceptingPackage
                val reason = interceptingReason ?: InterruptionReason.INITIAL_LAUNCH
                if (pkg != null) {
                    val app = application as? UrgeApplication
                    val appName = app?.appDiscoveryRepository?.getAppDisplayName(pkg) ?: pkg
                    val id = UrgeOverlayManager.currentInterceptionId ?: java.util.UUID.randomUUID().toString()
                    val actualSeconds = UrgeOverlayManager.currentElapsedPauseSeconds
                    Log.i(TAG, "[SessionReset] User navigated to '$packageName' while overlay active for '$pkg'. Recording RESISTED.")
                    recordOutcomeAsync(id, pkg, appName, actualSeconds, UrgeOutcome.RESISTED, reason)
                    resetAccumulatedUsage(pkg)
                    approvedPackagesSet.remove(pkg)
                }
                UrgeOverlayManager.dismissOverlay(this)
                interceptingPackage = null
                interceptingReason = null
            }
        }

        // When user leaves the protected app to Home or another launchable app:
        // Reset that app's session timer immediately. Do not preserve accumulated time across exits.
        if (isLauncher || (isLaunchable && packageName != approvedPackage)) {
            val oldPkg = approvedPackage ?: activeTrackingPackage
            if (oldPkg != null) {
                Log.i(TAG, "[SessionReset] User left protected app '$oldPkg' -> '$packageName'. Resetting session timer immediately.")
                resetAccumulatedUsage(oldPkg)
                approvedPackagesSet.remove(oldPkg)
                approvedPackage = null
            }
            stopUsageTracking()
        }
    }

    // --- Usage Tracking Methods ---

    fun onOverlayDismissed() {
        val approved = approvedPackage ?: return
        if (isScreenOn && !isPaymentSafetyMode) {
            startUsageTracking(approved)
        }
    }

    @Synchronized
    private fun startUsageTracking(packageName: String) {
        if (isPaymentSafetyMode || !isScreenOn || (UrgeOverlayManager.isShowing() && !UrgeOverlayManager.isDismissing())) {
            return
        }

        if (activeTrackingPackage == packageName && trackingStartRealtime != null) {
            return
        }

        if (activeTrackingPackage != null && activeTrackingPackage != packageName) {
            pauseUsageTracking()
        }

        activeTrackingPackage = packageName
        trackingStartRealtime = SystemClock.elapsedRealtime()

        scheduleNextPeriodicCheck(packageName)
    }

    @Synchronized
    private fun resumeUsageTracking(packageName: String) {
        if (activeTrackingPackage == packageName && trackingStartRealtime != null) {
            return
        }
        startUsageTracking(packageName)
    }

    @Synchronized
    private fun pauseUsageTracking() {
        val pkg = activeTrackingPackage ?: return
        val start = trackingStartRealtime
        if (start != null) {
            val elapsed = SystemClock.elapsedRealtime() - start
            if (elapsed > 0) {
                val currentAccumulated = getAccumulatedUsage(pkg)
                val newTotal = currentAccumulated + elapsed
                accumulatedUsageMap[pkg] = newTotal
                usagePrefs.edit().putLong("usage_$pkg", newTotal).apply()
                Log.i(TAG, "[UsageTracking] Paused tracking '$pkg'. Added ${elapsed / 1000}s. Total: ${newTotal / 1000}s.")
            }
        }
        trackingStartRealtime = null
        activeTrackingPackage = null
        mainHandler.removeCallbacks(periodicTimerRunnable)
    }

    @Synchronized
    private fun stopUsageTracking() {
        pauseUsageTracking()
    }

    private fun getAccumulatedUsage(packageName: String): Long {
        return accumulatedUsageMap.getOrPut(packageName) {
            usagePrefs.getLong("usage_$packageName", 0L)
        }
    }

    @Synchronized
    private fun resetAccumulatedUsage(packageName: String) {
        accumulatedUsageMap[packageName] = 0L
        usagePrefs.edit().remove("usage_$packageName").apply()
        sessionNextThresholdMinutesMap[packageName] = getPeriodicIntervalMinutes()
        if (activeTrackingPackage == packageName) {
            trackingStartRealtime = null
            activeTrackingPackage = null
            mainHandler.removeCallbacks(periodicTimerRunnable)
        }
        Log.i(TAG, "[UsageTracking] Reset session usage for '$packageName' to 0s (next threshold: ${getPeriodicIntervalMinutes()}m).")
    }

    fun getNextThresholdMinutes(packageName: String): Int {
        return sessionNextThresholdMinutesMap.getOrPut(packageName) { getPeriodicIntervalMinutes() }
    }

    fun getMsForMinutes(minutes: Int): Long {
        val testSec = DEV_TEST_INTERVAL_SECONDS
        if (testSec != null && testSec > 0) {
            val baseMin = getPeriodicIntervalMinutes()
            val ratio = minutes / baseMin.toFloat()
            return (ratio * testSec * 1000L).toLong()
        }
        return minutes * 60 * 1000L
    }

    fun getNextThresholdMs(packageName: String): Long {
        val nextMin = getNextThresholdMinutes(packageName)
        return getMsForMinutes(nextMin)
    }

    @Synchronized
    private fun scheduleNextPeriodicCheck(packageName: String) {
        mainHandler.removeCallbacks(periodicTimerRunnable)

        val accumulated = getAccumulatedUsage(packageName)
        val nextThresholdMs = getNextThresholdMs(packageName)
        val remainingMs = (nextThresholdMs - accumulated).coerceAtLeast(0L)
        val nextThresholdMin = getNextThresholdMinutes(packageName)

        Log.i(TAG, "[UsageTracking] Tracking active for '$packageName'. Accumulated: ${accumulated / 1000}s. Next threshold: ${nextThresholdMin}m (remaining: ${remainingMs / 1000}s).")

        if (remainingMs <= 0L) {
            mainHandler.post {
                checkPeriodicThreshold()
            }
        } else {
            mainHandler.postDelayed(periodicTimerRunnable, remainingMs)
        }
    }

    @Synchronized
    private fun checkPeriodicThreshold() {
        val pkg = activeTrackingPackage ?: return
        if (!isScreenOn || (UrgeOverlayManager.isShowing() && !UrgeOverlayManager.isDismissing())) {
            return
        }

        val start = trackingStartRealtime
        val currentSessionElapsed = if (start != null) SystemClock.elapsedRealtime() - start else 0L
        val accumulated = getAccumulatedUsage(pkg)
        val totalMs = accumulated + currentSessionElapsed
        val currentThresholdMin = getNextThresholdMinutes(pkg)
        val thresholdMs = getNextThresholdMs(pkg)

        if (totalMs >= thresholdMs) {
            pauseUsageTracking()
            Log.i(TAG, "[PeriodicInterruption] Package '$pkg' reached ${currentThresholdMin}m threshold ($totalMs ms)! Triggering periodic awareness overlay.")
            interceptProtectedApp(pkg, InterruptionReason.PERIODIC_USAGE, currentThresholdMin)
        } else {
            val remaining = thresholdMs - totalMs
            mainHandler.postDelayed(periodicTimerRunnable, remaining.coerceAtLeast(300L))
        }
    }

    // --- Package Helpers ---

    private fun isTransientPackage(packageName: String): Boolean {
        val lower = packageName.lowercase()

        if (lower == "android") return true
        if (lower.contains("systemui")) return true
        if (isLauncherPackage(packageName)) return false

        if (lower.contains("inputmethod") ||
            lower.contains(".ime") ||
            lower.endsWith(".ime") ||
            lower.contains("keyboard") ||
            lower.contains("swiftkey") ||
            isInstalledImePackage(packageName)
        ) {
            return true
        }

        if (lower == "com.google.android.googlequicksearchbox" ||
            lower.contains("speech") ||
            lower.contains("tts")
        ) {
            return true
        }

        if (lower.contains("permissioncontroller") ||
            lower.contains("packageinstaller") ||
            lower.contains("intentresolver") ||
            lower.contains("resolveractivity")
        ) {
            return true
        }

        if (lower == "com.google.android.gms" ||
            lower.contains("autofill") ||
            lower.contains("credentials")
        ) {
            return true
        }

        if (lower.contains("wellbeing") || lower.contains("screentime")) return true
        if (lower.contains("incallui") || lower.contains("telecom")) return true

        if (lower.contains("upslide") ||
            lower.contains("smartshot") ||
            lower.contains("gamewatch") ||
            lower.contains("gamecube") ||
            lower.contains("fingerprintui") ||
            lower.contains("globalanimation") ||
            lower.contains("nightpearl") ||
            lower.contains("daemonservice") ||
            lower.contains("globalsearch") ||
            lower.contains("cocktailbar") ||
            lower.contains("floating") ||
            lower.contains("overlay") ||
            lower.contains("card")
        ) {
            return true
        }

        if (!isLaunchableApp(packageName)) {
            return true
        }

        return false
    }

    private fun isLaunchableApp(packageName: String): Boolean {
        return launchablePackagesCache.getOrPut(packageName) {
            try {
                packageManager.getLaunchIntentForPackage(packageName) != null
            } catch (e: Exception) {
                false
            }
        }
    }

    private fun refreshLauncherPackages() {
        try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolveInfos = packageManager.queryIntentActivities(intent, 0)
            launcherPackagesCache = resolveInfos.map { it.activityInfo.packageName }.toSet()
            Log.i(TAG, "[Launcher] Discovered launcher packages: $launcherPackagesCache")
        } catch (e: Exception) {
            Log.e(TAG, "Error discovering launcher packages", e)
        }
    }

    private fun isLauncherPackage(packageName: String): Boolean {
        if (launcherPackagesCache.contains(packageName)) return true
        val isHome = try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolveInfos = packageManager.queryIntentActivities(intent, 0)
            resolveInfos.any { it.activityInfo.packageName == packageName }
        } catch (e: Exception) {
            false
        }
        if (isHome) {
            launcherPackagesCache = launcherPackagesCache + packageName
        }
        return isHome
    }

    private fun refreshImePackages() {
        try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imePackagesCache = imm?.inputMethodList?.map { it.packageName }?.toSet() ?: emptySet()
            Log.i(TAG, "[IME] Discovered IME packages: $imePackagesCache")
        } catch (e: Exception) {
            Log.e(TAG, "Error discovering IME packages", e)
        }
    }

    private fun isInstalledImePackage(packageName: String): Boolean {
        return imePackagesCache.contains(packageName)
    }

    private fun resetSession(reason: String) {
        Log.i(TAG, "[SessionReset] Resetting session state: reason = $reason")
        val oldApproved = approvedPackage ?: activeTrackingPackage
        if (oldApproved != null) {
            resetAccumulatedUsage(oldApproved)
            approvedPackagesSet.remove(oldApproved)
        }
        approvedPackage = null
        interceptingPackage = null
        interceptingReason = null
        stopUsageTracking()
    }

    private fun recordOutcomeAsync(
        id: String,
        packageName: String,
        appName: String,
        durationSeconds: Int,
        outcome: UrgeOutcome,
        reason: InterruptionReason = InterruptionReason.INITIAL_LAUNCH
    ) {
        val app = application as? UrgeApplication ?: return
        serviceScope.launch {
            try {
                app.statisticsRepository.recordInterceptionOutcome(
                    id = id,
                    packageName = packageName,
                    appName = appName,
                    actualDurationSeconds = durationSeconds,
                    outcome = outcome,
                    reason = reason
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to record statistics event", e)
            }
        }
    }

    fun getPeriodicIntervalMinutes(): Int {
        return DEV_TEST_INTERVAL_MINUTES ?: PRODUCTION_PERIODIC_INTERVAL_MINUTES
    }

    fun getPeriodicIntervalMs(): Long {
        return getMsForMinutes(getPeriodicIntervalMinutes())
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.i(TAG, "UrgeMonitorService destroyed.")
        isRunning = false
        isCurrentlyAutoPaused = false
        if (instance === this) {
            instance = null
        }
        notifyMetricsChanged()
        try {
            unregisterReceiver(screenReceiver)
        } catch (e: Exception) {
            // Ignored
        }
        stopPollingLoop()
        pauseUsageTracking()
        mainHandler.removeCallbacksAndMessages(null)
        UrgeOverlayManager.dismissOverlay(this, force = true)
        resetSession("service destroyed")
        serviceScope.cancel()
    }

    companion object {
        private const val TAG = "UrgeMonitor"
        private const val NOTIFICATION_CHANNEL_ID = "urge_monitor_service"
        private const val NOTIFICATION_ID = 2001

        private const val POLL_INTERVAL_NORMAL_MS = 400L
        private const val POLL_INTERVAL_IN_APP_MS = 600L
        private const val POLL_INTERVAL_NEAR_LIMIT_MS = 300L

        const val ACTION_STOP_MONITORING = "com.urgebreaker.action.STOP_MONITORING"
        const val PRODUCTION_PERIODIC_INTERVAL_MINUTES = 10
        var DEV_TEST_INTERVAL_MINUTES: Int? = null
        var DEV_TEST_INTERVAL_SECONDS: Int? = null

        @Volatile
        var isRunning: Boolean = false
            private set

        @Volatile
        var isCurrentlyAutoPaused: Boolean = false
            internal set

        @Volatile
        var instance: UrgeMonitorService? = null
            private set

        // Empirical Latency & Polling Metrics
        @Volatile
        var lastDetectedLatencyMs: Long = 0L
            private set

        @Volatile
        var averageLatencyMs: Long = 0L
            private set

        @Volatile
        var minLatencyMs: Long = Long.MAX_VALUE
            private set

        @Volatile
        var maxLatencyMs: Long = 0L
            private set

        @Volatile
        var totalEventsCount: Long = 0L
            private set

        @Volatile
        var totalPollQueries: Long = 0L
            private set

        @Volatile
        var lastQueryDurationUs: Long = 0L
            private set

        @Volatile
        private var sumLatencyMs: Long = 0L

        data class MonitorMetrics(
            val isRunning: Boolean = false,
            val lastLatencyMs: Long = 0L,
            val avgLatencyMs: Long = 0L,
            val minLatencyMs: Long = 0L,
            val maxLatencyMs: Long = 0L,
            val totalEvents: Long = 0L,
            val queryDurationUs: Long = 0L
        )

        val metricsFlow = kotlinx.coroutines.flow.MutableStateFlow(MonitorMetrics())

        fun notifyMetricsChanged() {
            metricsFlow.value = MonitorMetrics(
                isRunning = isRunning,
                lastLatencyMs = lastDetectedLatencyMs,
                avgLatencyMs = averageLatencyMs,
                minLatencyMs = if (minLatencyMs == Long.MAX_VALUE) 0L else minLatencyMs,
                maxLatencyMs = maxLatencyMs,
                totalEvents = totalEventsCount,
                queryDurationUs = lastQueryDurationUs
            )
        }

        fun startService(context: Context) {
            Log.i(TAG, "Starting UrgeMonitorService...")
            val intent = Intent(context, UrgeMonitorService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start UrgeMonitorService", e)
            }
        }

        fun stopService(context: Context) {
            Log.i(TAG, "Stopping UrgeMonitorService explicitly...")
            val intent = Intent(context, UrgeMonitorService::class.java)
            context.stopService(intent)
        }
    }
}
