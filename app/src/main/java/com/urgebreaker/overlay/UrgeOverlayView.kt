package com.urgebreaker.overlay

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.CountDownTimer
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.animation.PathInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.doOnLayout
import com.urgebreaker.model.InterruptionReason
import com.urgebreaker.model.TargetApp
import com.urgebreaker.util.TimeFormatter

class UrgeOverlayView(
    context: Context,
    val packageName: String,
    val appName: String,
    val totalDurationSeconds: Int,
    val reason: InterruptionReason = InterruptionReason.INITIAL_LAUNCH,
    val intervalMinutes: Int = 10,
    val interceptionId: String = java.util.UUID.randomUUID().toString(),
    private val onTakeMeBackAction: (interceptionId: String, actualDurationSeconds: Int) -> Unit,
    private val onContinueAction: (interceptionId: String, actualDurationSeconds: Int) -> Unit,
    private val onDismissComplete: () -> Unit = {}
) : FrameLayout(context) {

    private val displayRealtime: Long = android.os.SystemClock.elapsedRealtime()

    val elapsedPauseSeconds: Int
        get() = ((android.os.SystemClock.elapsedRealtime() - displayRealtime) / 1000).toInt().coerceAtLeast(1)

    constructor(
        context: Context,
        targetApp: TargetApp,
        totalDurationSeconds: Int,
        reason: InterruptionReason = InterruptionReason.INITIAL_LAUNCH,
        intervalMinutes: Int = 10,
        interceptionId: String = java.util.UUID.randomUUID().toString(),
        onTakeMeBackAction: (interceptionId: String, actualDurationSeconds: Int) -> Unit,
        onContinueAction: (interceptionId: String, actualDurationSeconds: Int) -> Unit,
        onDismissComplete: () -> Unit = {}
    ) : this(
        context = context,
        packageName = targetApp.primaryPackage,
        appName = targetApp.displayName,
        totalDurationSeconds = totalDurationSeconds,
        reason = reason,
        intervalMinutes = intervalMinutes,
        interceptionId = interceptionId,
        onTakeMeBackAction = onTakeMeBackAction,
        onContinueAction = onContinueAction,
        onDismissComplete = onDismissComplete
    )

    // Wellness Design Tokens
    private val bgWarmIvory = Color.parseColor("#F9F7F2")
    private val forestGreen = Color.parseColor("#223E34")
    private val forestGreenDark = Color.parseColor("#162922")
    private val sageGreen = Color.parseColor("#5B8272")
    private val pastelSage = Color.parseColor("#EFF5EE")
    private val pastelSageStroke = Color.parseColor("#E2E9DF")
    private val surfaceWhite = Color.parseColor("#FFFFFF")
    private val textPrimary = Color.parseColor("#1A2621")
    private val textSecondary = Color.parseColor("#5B6E66")
    private val textDisabled = Color.parseColor("#8E9F97")

    private val encouragingMessages = if (reason == InterruptionReason.PERIODIC_USAGE) {
        listOf(
            "Notice how your body and mind feel right now.",
            "Is this screen time energizing you or draining you?",
            "Your attention is your most valuable asset.",
            "Stepping away now is an act of self-care.",
            "Check in with your goals for today.",
            "Breathe in clarity, exhale the urge to keep scrolling.",
            "You can always return to this later with fresh eyes.",
            "Small conscious choices build lasting focus."
        )
    } else {
        listOf(
            "You do not have to act on every impulse.",
            "Take a deep, conscious breath.",
            "What were you truly planning to do?",
            "You are in control of your attention.",
            "An urge is temporary. It passes like a wave.",
            "Pause before you scroll.",
            "Notice the craving without feeding it.",
            "Give your mind a moment of peace."
        )
    }

    private var currentMessageIndex = 0
    private var secondsRemaining = totalDurationSeconds
    private var timer: CountDownTimer? = null
    private var messageTimer: CountDownTimer? = null

    private lateinit var scrimView: View
    private lateinit var contentContainer: ScrollView
    private lateinit var timerTextView: TextView
    private lateinit var messageTextView: TextView
    private lateinit var breatheCaptionTextView: TextView
    private lateinit var breathingView: BreathingView
    private lateinit var takeMeBackButton: Button
    private lateinit var continueButton: Button

    var isDismissing: Boolean = false
        private set

    init {
        setBackgroundColor(Color.TRANSPARENT)
        isClickable = true
        isFocusable = true
        isFocusableInTouchMode = true

        buildUi()
        startTimers()
    }

    private fun dp(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    private fun buildUi() {
        // Fullscreen warm ivory scrim for smooth serene dimming transition
        scrimView = View(context).apply {
            setBackgroundColor(bgWarmIvory)
            alpha = 0f
        }
        addView(
            scrimView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )

        // Scrollable content container with scale and opacity animations
        contentContainer = ScrollView(context).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
            alpha = 0f
            scaleX = 0.92f
            scaleY = 0.92f
        }

        val rootContent = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(48), dp(24), dp(32))
        }

        // Top Header Badge
        val topBadge = TextView(context).apply {
            text = when (reason) {
                InterruptionReason.PERIODIC_USAGE -> "${intervalMinutes}m AWARENESS CHECK-IN"
                InterruptionReason.INITIAL_LAUNCH -> "MOMENT OF PAUSE"
            }
            setTextColor(forestGreen)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            letterSpacing = 0.15f
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(7), dp(16), dp(7))
            val badgeBg = GradientDrawable().apply {
                setColor(pastelSage)
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), pastelSageStroke)
            }
            background = badgeBg
        }
        val badgeParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(12)
        }
        rootContent.addView(topBadge, badgeParams)

        // Target App Label
        val targetAppLabel = TextView(context).apply {
            text = when (reason) {
                InterruptionReason.PERIODIC_USAGE -> "$appName • ${intervalMinutes}m Active"
                InterruptionReason.INITIAL_LAUNCH -> "Intercepted: $appName"
            }
            setTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
        }
        val appLabelParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(20)
        }
        rootContent.addView(targetAppLabel, appLabelParams)

        // Progressive Thought-Provoking Awareness Check-in Content
        val prompt = if (reason == InterruptionReason.PERIODIC_USAGE) {
            ProgressivePrompts.getPrompt(intervalMinutes, appName)
        } else {
            ProgressiveAwarenessPrompt(
                title = "Take a breath.",
                message = "Are you opening this app intentionally,\nor just out of habit?"
            )
        }

        val titleView = TextView(context).apply {
            text = prompt.title
            setTextColor(forestGreen)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            gravity = Gravity.CENTER
            letterSpacing = -0.02f
        }
        val titleParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(8)
        }
        rootContent.addView(titleView, titleParams)

        val subtitleView = TextView(context).apply {
            text = prompt.message
            setTextColor(textSecondary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.25f)
        }
        val subtitleParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(18)
        }
        rootContent.addView(subtitleView, subtitleParams)

        // Breathing Orb Container (Concentric Sage/Forest Rings)
        breathingView = BreathingView(context).apply {
            alpha = 0f
            scaleX = 0.85f
            scaleY = 0.85f
            onPhaseChangeListener = { isBreatheIn ->
                if (!isDismissing) {
                    post {
                        if (!isDismissing) {
                            fadeCaption(if (isBreatheIn) "Inhale gently..." else "Release and breathe out...")
                        }
                    }
                }
            }
        }
        val breathingSize = dp(176)
        val breathingParams = LinearLayout.LayoutParams(breathingSize, breathingSize).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(4)
            bottomMargin = dp(8)
        }
        rootContent.addView(breathingView, breathingParams)

        // Breathe caption
        breatheCaptionTextView = TextView(context).apply {
            text = "Inhale gently..."
            setTextColor(sageGreen)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            letterSpacing = 0.04f
            gravity = Gravity.CENTER
        }
        val breatheCaptionParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(14)
        }
        rootContent.addView(breatheCaptionTextView, breatheCaptionParams)

        // Countdown Timer Text
        timerTextView = TextView(context).apply {
            text = TimeFormatter.formatSecondsToClock(secondsRemaining)
            setTextColor(forestGreen)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 46f)
            typeface = Typeface.create("sans-serif-light", Typeface.BOLD)
            letterSpacing = 0.05f
            gravity = Gravity.CENTER
        }
        val timerParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(14)
        }
        rootContent.addView(timerTextView, timerParams)

        // Encouraging Message Display
        messageTextView = TextView(context).apply {
            text = encouragingMessages[0]
            setTextColor(forestGreenDark)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.create("sans-serif", Typeface.ITALIC)
            gravity = Gravity.CENTER
            setLineSpacing(0f, 1.25f)
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        val messageParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(24)
        }
        rootContent.addView(messageTextView, messageParams)

        // Spacer to push buttons nicely
        val space = View(context)
        val spaceParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1.0f
        )
        rootContent.addView(space, spaceParams)

        // Action 1: TAKE ME BACK (Primary Forest Green Button)
        takeMeBackButton = Button(context).apply {
            text = "TAKE ME BACK"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            letterSpacing = 0.06f
            val bg = GradientDrawable().apply {
                setColor(forestGreen)
                cornerRadius = dp(27).toFloat()
            }
            background = bg
            isAllCaps = false
            setOnClickListener {
                handleTakeMeBack()
            }
        }
        val takeMeBackParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(54)
        ).apply {
            bottomMargin = dp(12)
        }
        rootContent.addView(takeMeBackButton, takeMeBackParams)

        // Action 2: CONTINUE (Secondary Calm Outlined / Pastel Button)
        continueButton = Button(context).apply {
            text = "Continue (${secondsRemaining}s)"
            setTextColor(textDisabled)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            letterSpacing = 0.04f
            val disabledBg = GradientDrawable().apply {
                setColor(pastelSage)
                cornerRadius = dp(27).toFloat()
                setStroke(dp(1), pastelSageStroke)
            }
            background = disabledBg
            isEnabled = false
            isAllCaps = false
            setOnClickListener {
                if (secondsRemaining <= 0) {
                    handleContinue()
                }
            }
        }
        val continueParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(52)
        )
        rootContent.addView(continueButton, continueParams)

        contentContainer.addView(rootContent)
        addView(
            contentContainer,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        )
    }

    /**
     * Polished entrance animation:
     * - Warm ivory scrim fades in smoothly from 0f to 1f
     * - Content scales from 0.92f to 1.0f and fades in from 0f to 1f
     * - Breathing orb blossoms with subtle scale from 0.85f to 1.0f and fade
     * - Duration 300ms with natural deceleration
     */
    fun animateEntrance() {
        contentContainer.doOnLayout { view ->
            view.pivotX = view.width / 2f
            view.pivotY = view.height / 2f
        }
        breathingView.doOnLayout { view ->
            view.pivotX = view.width / 2f
            view.pivotY = view.height / 2f
        }

        // 1. Scrim dimming
        scrimView.alpha = 0f
        scrimView.animate()
            .alpha(1f)
            .setDuration(300L)
            .setInterpolator(PathInterpolator(0.2f, 0f, 0f, 1f))
            .start()

        // 2. Content container scale & fade
        contentContainer.alpha = 0f
        contentContainer.scaleX = 0.92f
        contentContainer.scaleY = 0.92f
        contentContainer.animate()
            .alpha(1f)
            .scaleX(1.0f)
            .scaleY(1.0f)
            .setDuration(300L)
            .setInterpolator(PathInterpolator(0.2f, 0f, 0f, 1f))
            .start()

        // 3. Breathing orb subtle entrance
        breathingView.alpha = 0f
        breathingView.scaleX = 0.85f
        breathingView.scaleY = 0.85f
        breathingView.animate()
            .alpha(1f)
            .scaleX(1.0f)
            .scaleY(1.0f)
            .setStartDelay(40L)
            .setDuration(340L)
            .setInterpolator(PathInterpolator(0.15f, 0f, 0f, 1f))
            .start()
    }

    /**
     * Polished closing animation:
     * - Scrim fades out smoothly (1f to 0f) revealing underlying app
     * - Content container scales down slightly (1.0f to 0.92f) and fades out (1f to 0f)
     * - Duration 220ms with natural acceleration curve
     * - Calls [onComplete] strictly after animation finishes
     */
    fun animateExit(onComplete: () -> Unit) {
        if (contentContainer.width > 0 && contentContainer.height > 0) {
            contentContainer.pivotX = contentContainer.width / 2f
            contentContainer.pivotY = contentContainer.height / 2f
        }

        val exitInterpolator = PathInterpolator(0.4f, 0f, 1f, 1f)
        val exitDuration = 220L

        // Fade background scrim out smoothly to reveal underlying app
        scrimView.animate()
            .alpha(0f)
            .setDuration(exitDuration)
            .setInterpolator(exitInterpolator)
            .start()

        // Scale overlay content slightly down (1.0f -> 0.92f) and fade out (1f -> 0f)
        contentContainer.animate()
            .alpha(0f)
            .scaleX(0.92f)
            .scaleY(0.92f)
            .setDuration(exitDuration)
            .setInterpolator(exitInterpolator)
            .setListener(object : AnimatorListenerAdapter() {
                private var hasEnded = false

                override fun onAnimationEnd(animation: Animator) {
                    if (!hasEnded) {
                        hasEnded = true
                        onComplete()
                    }
                }

                override fun onAnimationCancel(animation: Animator) {
                    if (!hasEnded) {
                        hasEnded = true
                        onComplete()
                    }
                }
            })
            .start()
    }

    private fun handleContinue() {
        if (isDismissing) return
        isDismissing = true
        continueButton.isEnabled = false
        takeMeBackButton.isEnabled = false

        val pauseSeconds = elapsedPauseSeconds
        // 1. Session approval and stats recorded first BEFORE dismissal begins
        onContinueAction(interceptionId, pauseSeconds)

        // 2. Play exit animation, then clean up and remove WindowManager view
        animateExit {
            cleanUp()
            onDismissComplete()
        }
    }

    private fun handleTakeMeBack() {
        if (isDismissing) return
        isDismissing = true
        continueButton.isEnabled = false
        takeMeBackButton.isEnabled = false

        val pauseSeconds = elapsedPauseSeconds
        // 1. Session reset, stats recorded, home navigation triggered first with zero delay
        onTakeMeBackAction(interceptionId, pauseSeconds)

        // 2. Play exit animation concurrently with home transition, then clean up and remove
        animateExit {
            cleanUp()
            onDismissComplete()
        }
    }

    private fun fadeCaption(newText: String) {
        if (isDismissing) return
        val fadeOut = ObjectAnimator.ofFloat(breatheCaptionTextView, "alpha", 1f, 0f).apply {
            duration = 300L
        }
        fadeOut.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (isDismissing) return
                breatheCaptionTextView.text = newText
                ObjectAnimator.ofFloat(breatheCaptionTextView, "alpha", 0f, 1f).apply {
                    duration = 300L
                    start()
                }
            }
        })
        fadeOut.start()
    }

    private fun startTimers() {
        timer = object : CountDownTimer((totalDurationSeconds * 1000).toLong(), 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                if (isDismissing) return
                secondsRemaining = (millisUntilFinished / 1000).toInt()
                timerTextView.text = TimeFormatter.formatSecondsToClock(secondsRemaining)
                if (secondsRemaining > 0) {
                    continueButton.text = "Continue (${secondsRemaining}s)"
                } else {
                    enableContinueButton()
                }
            }

            override fun onFinish() {
                if (isDismissing) return
                secondsRemaining = 0
                timerTextView.text = TimeFormatter.formatSecondsToClock(0)
                enableContinueButton()
            }
        }.start()

        messageTimer = object : CountDownTimer(86400000L, 6000L) {
            override fun onTick(millisUntilFinished: Long) {
                if (isDismissing) return
                currentMessageIndex = (currentMessageIndex + 1) % encouragingMessages.size
                fadeMessage(encouragingMessages[currentMessageIndex])
            }

            override fun onFinish() {}
        }.start()
    }

    private fun fadeMessage(newMsg: String) {
        if (isDismissing) return
        val fadeOut = ObjectAnimator.ofFloat(messageTextView, "alpha", 1f, 0f).apply {
            duration = 350L
        }
        fadeOut.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (isDismissing) return
                messageTextView.text = newMsg
                ObjectAnimator.ofFloat(messageTextView, "alpha", 0f, 1f).apply {
                    duration = 350L
                    start()
                }
            }
        })
        fadeOut.start()
    }

    private fun enableContinueButton() {
        if (isDismissing) return
        continueButton.isEnabled = true
        continueButton.text = if (reason == InterruptionReason.PERIODIC_USAGE) {
            "Continue using $appName"
        } else {
            "Continue to $appName"
        }
        continueButton.setTextColor(forestGreen)
        val enabledBg = GradientDrawable().apply {
            setColor(surfaceWhite)
            cornerRadius = dp(27).toFloat()
            setStroke(dp(1), forestGreen)
        }
        continueButton.background = enabledBg
    }

    fun cleanUp() {
        timer?.cancel()
        timer = null
        messageTimer?.cancel()
        messageTimer = null
        breathingView.stopAnimation()
        scrimView.animate().cancel()
        contentContainer.animate().cancel()
        breathingView.animate().cancel()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
            if (!isDismissing) {
                handleTakeMeBack()
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        cleanUp()
    }
}

data class ProgressiveAwarenessPrompt(
    val title: String,
    val message: String
)

object ProgressivePrompts {
    fun getPrompt(intervalMinutes: Int, appName: String): ProgressiveAwarenessPrompt {
        return when (intervalMinutes) {
            10 -> ProgressiveAwarenessPrompt(
                title = "10 minutes have passed.",
                message = "You've been here for a while. Is this what you intended to do?"
            )
            20 -> ProgressiveAwarenessPrompt(
                title = "20 minutes already?",
                message = "You chose to continue earlier. Is this time genuinely worth spending here?"
            )
            30 -> ProgressiveAwarenessPrompt(
                title = "30 minutes. What are you doing?",
                message = "Are you getting something out of this, or are you scrolling without even realising it?"
            )
            40 -> ProgressiveAwarenessPrompt(
                title = "40 minutes gone.",
                message = "Take a moment. Are you still using this app for a reason?"
            )
            50 -> ProgressiveAwarenessPrompt(
                title = "Nearly an hour in.",
                message = "Fifty minutes have slipped by. Is there something else you had planned for today?"
            )
            60 -> ProgressiveAwarenessPrompt(
                title = "One full hour.",
                message = "You have spent a full sixty minutes here. Step back, stretch, and check in with your priorities."
            )
            70 -> ProgressiveAwarenessPrompt(
                title = "70 minutes active.",
                message = "Time moves quickly when scrolling. What is this session giving you right now?"
            )
            80 -> ProgressiveAwarenessPrompt(
                title = "80 minutes.",
                message = "Notice how your mind and body feel right now. Is it time to give yourself a break?"
            )
            90 -> ProgressiveAwarenessPrompt(
                title = "An hour and a half.",
                message = "Ninety minutes is a significant part of your day. Are you still choosing this consciously?"
            )
            else -> ProgressiveAwarenessPrompt(
                title = "$intervalMinutes minutes active.",
                message = "You have been in $appName for $intervalMinutes minutes. Pause and decide if this is how you want to spend your time."
            )
        }
    }
}

