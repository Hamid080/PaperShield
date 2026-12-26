package com.papershield.eyecare.engine

import com.papershield.eyecare.model.EyeCareSettings
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln

data class ComputedFilterParams(
    val circadianFactor: Float,
    val blueLightRgb: Int,
    val blueLightAlpha: Float,
    val effectiveKelvin: Int,
    val paperGrainAlpha: Float,
    val paperMatteRgb: Int,
    val paperMatteAlpha: Float,
    val extraDimAlpha: Float
)

object CircadianCalculator {

    /**
     * Pure-JVM ARGB pack identical to android.graphics.Color.rgb(r, g, b).
     */
    private fun rgb(r: Int, g: Int, b: Int): Int {
        return (0xFF shl 24) or
            (r.coerceIn(0, 255) shl 16) or
            (g.coerceIn(0, 255) shl 8) or
            b.coerceIn(0, 255)
    }

    /**
     * Returns a smooth circadian progress factor in [0f, 1f]:
     * - 0f during daytime (baseline floor)
     * - Smooth cosine ramp from rampStartHour -> rampPeakHour
     * - 1f during late night until morningResetHour - 1.5h
     * - Smooth ease-out back to 0f over the 1.5h leading up to morningResetHour
     *   (handles near-midnight reset hours and rampStartHour >= rampPeakHour safely)
     */
    fun computeCircadianFactor(
        settings: EyeCareSettings,
        now: Calendar = Calendar.getInstance()
    ): Float {
        val currentHour = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60f
        val start = settings.rampStartHour.coerceIn(0, 22).toFloat()
        val peak = settings.rampPeakHour.coerceIn(0, 23).toFloat().coerceAtLeast(start + 1f).coerceAtMost(24f)
        val morning = settings.morningResetHour.coerceIn(0, 12).toFloat()
        val easeDuration = 1.5f
        val morningEaseStart = (morning - easeDuration + 24f) % 24f

        fun smoothStep(t: Float): Float {
            val c = t.coerceIn(0f, 1f)
            return ((1.0 - cos(c * PI)) / 2.0).toFloat()
        }

        // Check if currentHour falls inside [windowStart, windowEnd) with midnight wrap-around
        fun inWrappedWindow(h: Float, windowStart: Float, windowEnd: Float): Float? {
            return if (windowStart < windowEnd) {
                if (h in windowStart..windowEnd) (h - windowStart) / (windowEnd - windowStart) else null
            } else {
                val span = (24f - windowStart) + windowEnd
                when {
                    h >= windowStart -> (h - windowStart) / span
                    h <= windowEnd -> (24f - windowStart + h) / span
                    else -> null
                }
            }
        }

        // 1. Evening ramp-up (start -> peak)
        inWrappedWindow(currentHour, start, peak)?.let { progress ->
            return smoothStep(progress)
        }

        // 2. Early morning ease-out (morningEaseStart -> morning)
        inWrappedWindow(currentHour, morningEaseStart, morning)?.let { progress ->
            return 1f - smoothStep(progress)
        }

        // 3. Late night plateau (peak -> morningEaseStart)
        val normalizedPeak = peak % 24f
        if (inWrappedWindow(currentHour, normalizedPeak, morningEaseStart) != null) {
            return 1f
        }

        // 4. Daytime baseline
        return 0f
    }

    fun computeFilterParams(
        settings: EyeCareSettings,
        ambientLux: Float?,
        now: Calendar = Calendar.getInstance()
    ): ComputedFilterParams {
        val factor = if (settings.dynamicScheduleEnabled) {
            computeCircadianFactor(settings, now)
        } else {
            1f
        }

        var darkRoomExtra = 0f
        var sunEaseMultiplier = 1f
        if (settings.ambientAdaptiveEnabled && ambientLux != null) {
            if (ambientLux < 35f) {
                val darknessRatio = ((35f - ambientLux) / 35f).coerceIn(0f, 1f)
                darkRoomExtra = settings.darkRoomBoost * darknessRatio
            } else if (settings.brightSunEaseOff && ambientLux > 500f) {
                val sunRatio = ((ambientLux - 500f) / 2500f).coerceIn(0f, 1f)
                sunEaseMultiplier = 1f - (0.65f * sunRatio)
            }
        }

        val rawBlueIntensity = if (!settings.blueLightEnabled) {
            0f
        } else if (settings.dynamicScheduleEnabled) {
            val minV = settings.minBlueLightIntensity.coerceIn(0f, 0.85f)
            val maxV = settings.maxBlueLightIntensity.coerceIn(minV, 0.85f)
            minV + (maxV - minV) * factor
        } else {
            settings.manualBlueLightIntensity.coerceIn(0f, 0.85f)
        }

        val effectiveBlueAlpha = ((rawBlueIntensity + darkRoomExtra * 0.5f) * sunEaseMultiplier)
            .coerceIn(0f, 0.85f)

        val daytimeKelvin = 5200
        val targetKelvin = settings.colorTemperatureKelvin.coerceIn(1800, 5000)
        val effectiveKelvin = if (settings.dynamicScheduleEnabled) {
            (daytimeKelvin - (daytimeKelvin - targetKelvin) * factor).toInt()
        } else {
            targetKelvin
        }

        val paperMultiplier = if (settings.paperDynamicBoost && settings.dynamicScheduleEnabled) {
            0.35f + 0.65f * factor
        } else {
            1f
        }

        val effectiveGrain = if (settings.paperModeEnabled) {
            (settings.paperGrainIntensity * paperMultiplier * sunEaseMultiplier).coerceIn(0f, 1f)
        } else {
            0f
        }

        val effectiveMatte = if (settings.paperModeEnabled) {
            ((settings.paperMatteSoftness * paperMultiplier + darkRoomExtra * 0.35f) * sunEaseMultiplier)
                .coerceIn(0f, 0.65f)
        } else {
            0f
        }

        val effectiveExtraDim = if (settings.dcDimmingEnabled) {
            (settings.extraDimIntensity + darkRoomExtra * 0.25f).coerceIn(0f, 0.82f)
        } else {
            0f
        }

        return ComputedFilterParams(
            circadianFactor = factor,
            blueLightRgb = kelvinToWarmFilterColor(effectiveKelvin, settings.amberRednessBias),
            blueLightAlpha = effectiveBlueAlpha,
            effectiveKelvin = effectiveKelvin,
            paperGrainAlpha = effectiveGrain,
            paperMatteRgb = computeWarmPaperMatteColor(settings.amberRednessBias),
            paperMatteAlpha = effectiveMatte,
            extraDimAlpha = effectiveExtraDim
        )
    }

    /**
     * Converts color temperature in Kelvin (1800K..5500K) to a soothing amber-red RGB tint.
     */
    fun kelvinToWarmFilterColor(kelvin: Int, rednessBias: Float = 0.65f): Int {
        val temp = kelvin.coerceIn(1500, 6500) / 100.0
        val bias = rednessBias.coerceIn(0f, 1f).toDouble()
        val red = 255.0
        val baseGreen = (99.4708025861 * ln(temp) - 161.1195681661).coerceIn(0.0, 255.0)
        val baseBlue = if (temp <= 19.0) {
            0.0
        } else {
            (138.5177312231 * ln(temp - 10.0) - 305.0447927307).coerceIn(0.0, 255.0)
        }

        val greenFactor = 0.85 - (0.57 * bias)
        val adjustedGreen = (baseGreen * greenFactor).coerceIn(0.0, 220.0)

        val blueFactor = (0.28 - (0.23 * bias)).coerceAtLeast(0.0)
        val adjustedBlue = (baseBlue * blueFactor).coerceIn(0.0, 90.0)

        return rgb(red.toInt(), adjustedGreen.toInt(), adjustedBlue.toInt())
    }

    /**
     * Warm parchment-to-peach matte wash that softens harsh whites without adding a yellow cast.
     */
    fun computeWarmPaperMatteColor(rednessBias: Float): Int {
        val bias = rednessBias.coerceIn(0f, 1f)
        val r = (232f - 8f * bias).toInt()
        val g = (214f - 32f * bias).toInt()
        val b = (194f - 32f * bias).toInt()
        return rgb(r, g, b)
    }
}
