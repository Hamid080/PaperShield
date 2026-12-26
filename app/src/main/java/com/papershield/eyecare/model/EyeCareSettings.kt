package com.papershield.eyecare.model

data class EyeCareSettings(
    // Master toggle & language
    val masterEnabled: Boolean = false,
    val autoStartOnBoot: Boolean = false,
    val autoHideOnSensitivePrompts: Boolean = true,
    val appLanguage: String = "en",             // "en" (default) or "fa"

    // 1. Dynamic Circadian Blue Light Filter
    val blueLightEnabled: Boolean = true,
    val dynamicScheduleEnabled: Boolean = true,
    val minBlueLightIntensity: Float = 0.03f,   // Baseline daytime floor (3%)
    val maxBlueLightIntensity: Float = 0.15f,   // Peak late-night ceiling (15%)
    val manualBlueLightIntensity: Float = 0.10f,// Used when dynamicScheduleEnabled == false
    val colorTemperatureKelvin: Int = 2700,     // 1800K (deep amber) .. 5000K (gentle warm)
    val amberRednessBias: Float = 0.60f,        // 0f (warm yellow) .. 1f (deep Xiaomi-like amber-red)
    val rampStartHour: Int = 18,                // 18:00 start increasing
    val rampPeakHour: Int = 23,                 // 23:00 reach max intensity
    val morningResetHour: Int = 7,              // 07:00 ease back to baseline

    // 2. Dynamic Paper-Like Mode (Grain + Soft Matte Contrast)
    val paperModeEnabled: Boolean = true,
    val paperDynamicBoost: Boolean = true,      // Scales paper feel higher toward night
    val paperGrainIntensity: Float = 0.20f,     // 20% subtle paper grain
    val paperMatteSoftness: Float = 0.02f,      // 2% warm cream matte wash

    // 3. Software DC Dimming / Anti-Flicker (useful on AMOLED & ultra-low night brightness)
    val dcDimmingEnabled: Boolean = false,
    val extraDimIntensity: Float = 0.25f,       // 0f..0.80f software black overlay
    val lockHardwareBrightnessFloor: Boolean = false,
    val hardwareBrightnessFloor: Float = 0.45f, // 0.20f..0.80f minimum system brightness

    // 4. Adaptive Ambient Light (TYPE_LIGHT sensor)
    val ambientAdaptiveEnabled: Boolean = true,
    val darkRoomBoost: Float = 0.20f,           // Extra warmth & matte softness in dark rooms (<30 lux)
    val brightSunEaseOff: Boolean = true,       // Reduce filter outdoors (>500 lux)

    // 5. Subtle Blink Cue
    val blinkCueEnabled: Boolean = true,
    val blinkIntervalSeconds: Int = 7,          // 4..15s
    val blinkCueOpacity: Float = 0.35f,         // 0.10f..0.80f

    // 6. 20-20-20 Micro-Break Reminder
    val microBreakEnabled: Boolean = true,
    val microBreakWorkMinutes: Int = 20,        // 10..45 min
    val microBreakDurationSeconds: Int = 20,    // 10..60 sec

    // 7. Per-App Auto-Pause
    val perAppAutoPauseEnabled: Boolean = false,
    val excludedPackages: Set<String> = DEFAULT_EXCLUDED_PACKAGES,

    // 8. Smart Distance Guard (Optional Front Camera + ML Kit)
    val distanceGuardEnabled: Boolean = false,
    val distanceCheckIntervalSeconds: Int = 45, // 15..180 sec
    val distanceFaceWidthThreshold: Float = 0.42f // Higher = must be closer before warning
) {
    companion object {
        val DEFAULT_EXCLUDED_PACKAGES = setOf(
            "com.miui.gallery",
            "com.google.android.apps.photos",
            "com.android.camera",
            "com.google.android.youtube",
            "com.netflix.mediaclient",
            "com.instagram.android"
        )
    }
}

data class LiveEngineStatus(
    val serviceRunning: Boolean = false,
    val usingAccessibilityOverlay: Boolean = false,
    val circadianFactor: Float = 0f,           // 0f (day baseline) .. 1f (night peak)
    val effectiveBlueLightAlpha: Float = 0f,
    val effectiveKelvin: Int = 4500,
    val effectivePaperGrain: Float = 0f,
    val effectivePaperMatte: Float = 0f,
    val effectiveExtraDim: Float = 0f,
    val ambientLux: Float? = null,
    val pausedForApp: String? = null,
    val screenOnMinutes: Int = 0,
    val breakDue: Boolean = false,
    val breakRemainingSeconds: Int = 0,
    val tooCloseWarning: Boolean = false
)
