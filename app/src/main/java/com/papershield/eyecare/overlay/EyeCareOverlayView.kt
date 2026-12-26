package com.papershield.eyecare.overlay

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import com.papershield.eyecare.engine.ComputedFilterParams
import com.papershield.eyecare.engine.PaperTextureGenerator

/**
 * Full-screen non-touchable overlay view rendering:
 * 1. Dynamic warm blue-light filter tint
 * 2. Paper-like matte wash + procedural micro-grain shader
 * 3. Software DC dimming / extra-dim black layer
 * 4. Subtle top-edge blink pulse cue (zero per-frame allocations)
 * 5. Soft edge vignette for 20-20-20 break & Distance Guard alerts
 */
class EyeCareOverlayView(context: Context) : View(context) {

    private var params: ComputedFilterParams? = null
    private var pausedFadeMultiplier: Float = 1f // 1f active, 0f smoothly faded out for excluded app
    private var targetPaused: Boolean = false
    private var blinkPulseFraction: Float = 0f
    private var blinkCueOpacity: Float = 0.35f
    private var showBreakGlow: Boolean = false
    private var showTooCloseGlow: Boolean = false

    private val blueLightPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val paperMattePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val paperGrainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = PaperTextureGenerator.createPaperShader()
    }
    private val extraDimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
    }
    private val blinkBandHeight = 18f * resources.displayMetrics.density
    private val blinkCuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            0f, 0f, 0f, blinkBandHeight,
            Color.rgb(255, 168, 112),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP
        )
    }
    private val alertEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private var fadeAnimator: ValueAnimator? = null
    private var blinkAnimator: ValueAnimator? = null

    fun updateFilter(
        newParams: ComputedFilterParams,
        blinkOpacity: Float,
        breakDue: Boolean,
        tooClose: Boolean
    ) {
        params = newParams
        blinkCueOpacity = blinkOpacity.coerceIn(0.05f, 0.85f)
        showBreakGlow = breakDue
        showTooCloseGlow = tooClose
        invalidate()
    }

    fun setPausedSmoothly(paused: Boolean) {
        if (targetPaused == paused) return
        targetPaused = paused
        val target = if (paused) 0f else 1f
        fadeAnimator?.cancel()
        fadeAnimator = ValueAnimator.ofFloat(pausedFadeMultiplier, target).apply {
            duration = 380L
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                pausedFadeMultiplier = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun triggerBlinkPulse() {
        blinkAnimator?.cancel()
        blinkAnimator = ValueAnimator.ofFloat(0f, 1f, 0f).apply {
            duration = 900L
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                blinkPulseFraction = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val p = params ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val m = pausedFadeMultiplier

        // 1. Dynamic Blue-Light Filter Tint
        val blueAlpha = (p.blueLightAlpha * m * 255f).toInt().coerceIn(0, 225)
        if (blueAlpha > 0) {
            blueLightPaint.color = p.blueLightRgb
            blueLightPaint.alpha = blueAlpha
            canvas.drawRect(0f, 0f, w, h, blueLightPaint)
        }

        // 2. Paper-Like Soft Matte Wash (warm cream/sepia veil that tames harsh whites)
        val matteAlpha = (p.paperMatteAlpha * m * 120f).toInt().coerceIn(0, 110)
        if (matteAlpha > 0) {
            paperMattePaint.color = p.paperMatteRgb
            paperMattePaint.alpha = matteAlpha
            canvas.drawRect(0f, 0f, w, h, paperMattePaint)
        }

        // 3. Paper-Like Procedural Micro-Grain Texture (kept subtle: max ~9% opacity)
        val grainAlpha = (p.paperGrainAlpha * m * 24f).toInt().coerceIn(0, 28)
        if (grainAlpha > 0) {
            paperGrainPaint.alpha = grainAlpha
            canvas.drawRect(0f, 0f, w, h, paperGrainPaint)
        }

        // 4. Software DC Dimming / Extra Dim Layer
        val dimAlpha = (p.extraDimAlpha * m * 255f).toInt().coerceIn(0, 215)
        if (dimAlpha > 0) {
            extraDimPaint.alpha = dimAlpha
            canvas.drawRect(0f, 0f, w, h, extraDimPaint)
        }

        // 5. Subtle Blink Cue (reuses cached gradient shader)
        if (blinkPulseFraction > 0.01f && m > 0.2f) {
            val pulseAlpha = (blinkPulseFraction * blinkCueOpacity * 180f).toInt().coerceIn(0, 180)
            blinkCuePaint.alpha = pulseAlpha
            canvas.drawRect(0f, 0f, w, blinkBandHeight, blinkCuePaint)
        }

        // 6. Non-intrusive Edge Alert for 20-20-20 Break or Distance Guard
        if (showTooCloseGlow) {
            alertEdgePaint.strokeWidth = 10f * resources.displayMetrics.density
            alertEdgePaint.color = Color.argb(135, 255, 115, 64)
            canvas.drawRect(0f, 0f, w, h, alertEdgePaint)
        } else if (showBreakGlow) {
            alertEdgePaint.strokeWidth = 8f * resources.displayMetrics.density
            alertEdgePaint.color = Color.argb(120, 129, 199, 132)
            canvas.drawRect(0f, 0f, w, h, alertEdgePaint)
        }
    }

    fun release() {
        fadeAnimator?.cancel()
        blinkAnimator?.cancel()
    }
}
