package com.urgebreaker.overlay

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator

/**
 * Serene organic wellness breathing orb.
 * Visual design: Concentric pulsing rings with soft sage and forest green gradients.
 * 4s inhale, 4s exhale cycle providing mindful grounding.
 */
class BreathingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // Sage Green: RGB 91, 130, 114 (#5B8272)
    // Forest Green: RGB 34, 62, 52 (#223E34)
    private val sageR = 91
    private val sageG = 130
    private val sageB = 114

    private val forestColor = Color.parseColor("#223E34")
    private val sageColor = Color.parseColor("#5B8272")

    private val outerRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private val innerGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = sageColor
    }

    private var expansionProgress = 0f
    private var previousProgress = 0f
    private var isExpanding = true
    private var animator: ValueAnimator? = null

    var onPhaseChangeListener: ((isBreatheIn: Boolean) -> Unit)? = null

    init {
        startAnimation()
    }

    fun startAnimation() {
        stopAnimation()
        // 4 seconds inhale, 4 seconds exhale
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 4000L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { va ->
                val progress = va.animatedValue as Float
                val expandingNow = progress >= previousProgress
                previousProgress = progress
                expansionProgress = progress

                if (expandingNow != isExpanding) {
                    isExpanding = expandingNow
                    onPhaseChangeListener?.invoke(isExpanding)
                }
                invalidate()
            }
            start()
        }
    }

    fun stopAnimation() {
        animator?.cancel()
        animator = null
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stopAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val minDim = Math.min(cx, cy)
        if (minDim <= 0) return

        val minRadius = minDim * 0.36f
        val maxRadius = minDim * 0.72f
        val currentRadius = minRadius + (maxRadius - minRadius) * expansionProgress

        // 1. Outermost subtle expanding aura ring
        val outerAlpha = (30 + 55 * expansionProgress).toInt().coerceIn(0, 255)
        outerRingPaint.color = Color.argb(outerAlpha, sageR, sageG, sageB)
        outerRingPaint.strokeWidth = 2.5f + 1.5f * expansionProgress
        canvas.drawCircle(cx, cy, currentRadius + 22f * expansionProgress, outerRingPaint)

        // 2. Middle resonant harmonic ring
        val midAlpha = (20 + 35 * (1f - expansionProgress)).toInt().coerceIn(0, 255)
        outerRingPaint.color = Color.argb(midAlpha, sageR, sageG, sageB)
        outerRingPaint.strokeWidth = 1.8f
        canvas.drawCircle(cx, cy, currentRadius + 40f * (1f - expansionProgress), outerRingPaint)

        // 3. Inner glowing radiant gradient
        val glowShader = RadialGradient(
            cx, cy, currentRadius,
            intArrayOf(
                Color.argb((110 + 60 * expansionProgress).toInt(), sageR, sageG, sageB),
                Color.argb((40 + 30 * expansionProgress).toInt(), sageR, sageG, sageB),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.65f, 1f),
            Shader.TileMode.CLAMP
        )
        innerGlowPaint.shader = glowShader
        canvas.drawCircle(cx, cy, currentRadius, innerGlowPaint)

        // 4. Center calm grounded core
        val coreRadius = minRadius * 0.52f + (minRadius * 0.18f * expansionProgress)
        corePaint.color = sageColor
        corePaint.alpha = (180 + 75 * expansionProgress).toInt().coerceIn(0, 255)
        canvas.drawCircle(cx, cy, coreRadius, corePaint)
    }
}
