package com.urgebreaker.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import com.urgebreaker.model.InterruptionReason
import com.urgebreaker.model.TargetApp
import com.urgebreaker.util.PermissionHelper

object UrgeOverlayManager {

    private const val TAG = "UrgeOverlay"
    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentOverlayView: UrgeOverlayView? = null
    private var isOverlayShowing = false
    private var isOverlayDismissing = false

    @Synchronized
    fun isShowing(): Boolean = (isOverlayShowing || isOverlayDismissing) && currentOverlayView != null

    @Synchronized
    fun isDismissing(): Boolean = isOverlayDismissing || currentOverlayView?.isDismissing == true

    val currentInterceptionId: String?
        get() = currentOverlayView?.interceptionId

    val currentElapsedPauseSeconds: Int
        get() = currentOverlayView?.elapsedPauseSeconds ?: 0

    fun showOverlay(
        context: Context,
        packageName: String,
        appName: String,
        durationSeconds: Int,
        reason: InterruptionReason = InterruptionReason.INITIAL_LAUNCH,
        intervalMinutes: Int = 10,
        onDisplayed: (interceptionId: String) -> Unit = {},
        onTakeMeBack: (interceptionId: String, actualDurationSeconds: Int) -> Unit = { _, _ -> },
        onContinue: (interceptionId: String, actualDurationSeconds: Int) -> Unit = { _, _ -> }
    ) {
        mainHandler.post {
            synchronized(this) {
                if ((isOverlayShowing || isOverlayDismissing) && currentOverlayView != null) {
                    Log.i(TAG, "[Overlay] Overlay already showing or dismissing for $packageName. Skipping duplicate request.")
                    return@post
                }

                if (!PermissionHelper.canDrawOverlays(context)) {
                    Log.w(TAG, "[Overlay] Cannot draw overlay - permission missing.")
                    return@post
                }

                val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                    ?: return@post

                val layoutParams = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                    } else {
                        @Suppress("DEPRECATION")
                        WindowManager.LayoutParams.TYPE_PHONE
                    },
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                            WindowManager.LayoutParams.FLAG_FULLSCREEN or
                            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.CENTER
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        layoutInDisplayCutoutMode =
                            WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }

                try {
                    Log.i(TAG, "[Overlay] Displaying full-screen overlay for $appName ($packageName) with ${durationSeconds}s pause. Reason: $reason ($intervalMinutes min interval).")
                    val overlay = UrgeOverlayView(
                        context = context,
                        packageName = packageName,
                        appName = appName,
                        totalDurationSeconds = durationSeconds,
                        reason = reason,
                        intervalMinutes = intervalMinutes,
                        onTakeMeBackAction = { id, pauseSeconds ->
                            Log.i(TAG, "[Overlay] User triggered TAKE ME BACK for $packageName ($reason, ${pauseSeconds}s).")
                            isOverlayDismissing = true
                            onTakeMeBack(id, pauseSeconds)
                        },
                        onContinueAction = { id, pauseSeconds ->
                            Log.i(TAG, "[Overlay] User triggered CONTINUE for $packageName ($reason, ${pauseSeconds}s).")
                            isOverlayDismissing = true
                            onContinue(id, pauseSeconds)
                        },
                        onDismissComplete = {
                            removeOverlayImmediately(context)
                        }
                    )

                    windowManager.addView(overlay, layoutParams)
                    currentOverlayView = overlay
                    isOverlayShowing = true
                    isOverlayDismissing = false

                    // Play polished opening animation
                    overlay.animateEntrance()

                    // Interception successfully displayed
                    onDisplayed(overlay.interceptionId)
                } catch (e: Exception) {
                    Log.e(TAG, "[Overlay] Failed to add overlay view to WindowManager", e)
                    isOverlayShowing = false
                    isOverlayDismissing = false
                    currentOverlayView = null
                }
            }
        }
    }

    fun showOverlay(
        context: Context,
        targetApp: TargetApp,
        durationSeconds: Int,
        reason: InterruptionReason = InterruptionReason.INITIAL_LAUNCH,
        intervalMinutes: Int = 10,
        onDisplayed: (interceptionId: String) -> Unit = {},
        onTakeMeBack: (interceptionId: String, actualDurationSeconds: Int) -> Unit = { _, _ -> },
        onContinue: (interceptionId: String, actualDurationSeconds: Int) -> Unit = { _, _ -> }
    ) {
        showOverlay(
            context = context,
            packageName = targetApp.primaryPackage,
            appName = targetApp.displayName,
            durationSeconds = durationSeconds,
            reason = reason,
            intervalMinutes = intervalMinutes,
            onDisplayed = onDisplayed,
            onTakeMeBack = onTakeMeBack,
            onContinue = onContinue
        )
    }

    /**
     * Dismiss the overlay.
     * If [force] is false and an exit animation is already running (e.g. from Continue or Take Me Back),
     * it lets the animation finish smoothly without abruptly removing the view.
     */
    fun dismissOverlay(context: Context, force: Boolean = false) {
        mainHandler.post {
            synchronized(this) {
                val overlay = currentOverlayView ?: return@post
                if (isOverlayDismissing && !force) {
                    Log.i(TAG, "[Overlay] Overlay is already in middle of exit animation. Letting it finish.")
                    return@post
                }
                removeOverlayImmediately(context)
            }
        }
    }

    /**
     * Removes the overlay view from WindowManager immediately and cleans up resources.
     */
    fun removeOverlayImmediately(context: Context) {
        mainHandler.post {
            synchronized(this) {
                val overlay = currentOverlayView ?: return@post
                Log.i(TAG, "[Overlay] Removing overlay window from WindowManager.")
                try {
                    overlay.cleanUp()
                    val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                    windowManager?.removeViewImmediate(overlay)
                } catch (e: Exception) {
                    try {
                        val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                        windowManager?.removeView(overlay)
                    } catch (inner: Exception) {
                        Log.e(TAG, "[Overlay] Error removing overlay view", inner)
                    }
                } finally {
                    currentOverlayView = null
                    isOverlayShowing = false
                    isOverlayDismissing = false
                    com.urgebreaker.monitor.UrgeMonitorService.instance?.onOverlayDismissed()
                }
            }
        }
    }
}
