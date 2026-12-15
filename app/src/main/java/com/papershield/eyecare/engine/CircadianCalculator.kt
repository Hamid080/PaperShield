package com.papershield.eyecare.engine

import android.graphics.Color
import com.papershield.eyecare.model.EyeCareSettings
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.pow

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
     * Returns a smooth circadian progress factor in [0f, 1f]:
     * - 0f during daytime (baseline floor)
     * - Smooth cosine ramp from rampStartHour -> rampPeakHour
     * - 1f during late night until morningResetHour - 1h
     * - Smooth ease-out back to 0f over the hour leading up to morningResetHour
     */
    fun computeCircadianFactor(
        settings: EyeCareSettings,
        now: Calendar = Calendar.getInstance()
    ): Float {
        val currentHour = now.get(Calendar.HOUR_OF_DAY) + now.get(Calendar.MINUTE) / 60f
        val start = settings.rampStartHour.toFloat()
        val peak = settings.rampPeakHour.toFloat()
        val morning = settings.morningResetHour.toFloat()
        val morningEaseStart = (morning - 1.5f).coerceAtLeast(0f)

        // Helper for smooth cosine easing in [0, 1]
        fun smoothStep(t: Float): Float {
            val c = t.coerceIn(0f, 1f)
            return ((1.0 - cos(c * PI)) / 2.0).toFloat()
        }

        return when {
            // Evening ramp-up
            peak > start && currentHour in start..peak -> {
                val progress = (currentHour - start) / (peak - start)
                smoothStep(progress)
            }
            // Late night plateau (peak -> midnight -> morningEaseStart)
            currentHour >= peak || currentHour < morningEaseStart -> 1f
            // Early morning gentle ease-out
            currentHour in morningEaseStart..morning -> {
                val progress = (currentHour - morningEaseStart) / (morning - morningEaseStart).coerceAtLeast(0.1f)
                1f - smoothStep(progress)
            }
            // Daytime baseline
            else -> 0f
        }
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

        // Ambient light modifier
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

        // 1. Blue Light Intensity & Effective Kelvin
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

        // Dynamically shift Kelvin from ~5200K in daytime down to user's target Kelvin at night
        val daytimeKelvin = 5200
        val targetKelvin = settings.colorTemperatureKelvin.coerceIn(1800, 5000)
        val effectiveKelvin = if (settings.dynamicScheduleEnabled) {
            (daytimeKelvin - (daytimeKelvin - targetKelvin) * factor).toInt()
        } else {
            targetKelvin
        }

        // 2. Paper-Like Mode (Grain + Matte Sepia Softness)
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

        // 3. Software DC Dimming / Extra Dim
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
     * Suppresses both blue and excess green channels according to [rednessBias] so the overlay
     * closely resembles Xiaomi Reading Mode / f.lux instead of looking harsh yellow.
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

        // Pull green down as rednessBias rises: 0.85x (warm paper) -> 0.28x (deep reddish amber)
        val greenFactor = 0.85 - (0.57 * bias)
        val adjustedGreen = (baseGreen * greenFactor).coerceIn(0.0, 220.0)

        // Strongly attenuate blue to avoid muddy yellow-grey washout
        val blueFactor = (0.28 - (0.23 * bias)).coerceAtLeast(0.0)
        val adjustedBlue = (baseBlue * blueFactor).pow(1.0).coerceIn(0.0, 90.0)

        return Color.rgb(red.toInt(), adjustedGreen.toInt(), adjustedBlue.toInt())
    }

    /**
     * Warm parchment-to-peach matte wash that softens harsh whites without adding a yellow cast.
     */
    fun computeWarmPaperMatteColor(rednessBias: Float): Int {
        val bias = rednessBias.coerceIn(0f, 1f)
        val r = (232f - 8f * bias).toInt()
        val g = (214f - 32f * bias).toInt()
        val b = (194f - 32f * bias).toInt()
        return Color.rgb(r, g, b)
    }
}
