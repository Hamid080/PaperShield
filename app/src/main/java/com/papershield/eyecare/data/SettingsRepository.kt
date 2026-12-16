package com.papershield.eyecare.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.papershield.eyecare.model.EyeCareSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.eyeCareDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "papershield_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val MASTER_ENABLED = booleanPreferencesKey("master_enabled")
        val AUTO_START_BOOT = booleanPreferencesKey("auto_start_boot")
        val APP_LANGUAGE = stringPreferencesKey("app_language")

        val BLUE_LIGHT_ENABLED = booleanPreferencesKey("blue_light_enabled")
        val DYNAMIC_SCHEDULE = booleanPreferencesKey("dynamic_schedule")
        val MIN_BLUE_LIGHT = floatPreferencesKey("min_blue_light")
        val MAX_BLUE_LIGHT = floatPreferencesKey("max_blue_light")
        val MANUAL_BLUE_LIGHT = floatPreferencesKey("manual_blue_light")
        val COLOR_KELVIN = intPreferencesKey("color_kelvin")
        val AMBER_REDNESS_BIAS = floatPreferencesKey("amber_redness_bias")
        val RAMP_START_HOUR = intPreferencesKey("ramp_start_hour")
        val RAMP_PEAK_HOUR = intPreferencesKey("ramp_peak_hour")
        val MORNING_RESET_HOUR = intPreferencesKey("morning_reset_hour")

        val PAPER_MODE_ENABLED = booleanPreferencesKey("paper_mode_enabled")
        val PAPER_DYNAMIC_BOOST = booleanPreferencesKey("paper_dynamic_boost")
        val PAPER_GRAIN = floatPreferencesKey("paper_grain")
        val PAPER_MATTE = floatPreferencesKey("paper_matte")

        val DC_DIMMING_ENABLED = booleanPreferencesKey("dc_dimming_enabled")
        val EXTRA_DIM = floatPreferencesKey("extra_dim")
        val LOCK_HW_FLOOR = booleanPreferencesKey("lock_hw_floor")
        val HW_FLOOR = floatPreferencesKey("hw_floor")

        val AMBIENT_ENABLED = booleanPreferencesKey("ambient_enabled")
        val DARK_ROOM_BOOST = floatPreferencesKey("dark_room_boost")
        val BRIGHT_SUN_EASE = booleanPreferencesKey("bright_sun_ease")

        val BLINK_CUE_ENABLED = booleanPreferencesKey("blink_cue_enabled")
        val BLINK_INTERVAL = intPreferencesKey("blink_interval")
        val BLINK_OPACITY = floatPreferencesKey("blink_opacity")

        val MICRO_BREAK_ENABLED = booleanPreferencesKey("micro_break_enabled")
        val MICRO_BREAK_WORK_MIN = intPreferencesKey("micro_break_work_min")
        val MICRO_BREAK_DURATION_SEC = intPreferencesKey("micro_break_duration_sec")

        val PER_APP_PAUSE_ENABLED = booleanPreferencesKey("per_app_pause_enabled")
        val EXCLUDED_PACKAGES = stringSetPreferencesKey("excluded_packages")

        val DISTANCE_GUARD_ENABLED = booleanPreferencesKey("distance_guard_enabled")
        val DISTANCE_INTERVAL_SEC = intPreferencesKey("distance_interval_sec")
        val DISTANCE_THRESHOLD = floatPreferencesKey("distance_threshold")
    }

    val settingsFlow: Flow<EyeCareSettings> = context.eyeCareDataStore.data.map { p ->
        val d = EyeCareSettings()
        EyeCareSettings(
            masterEnabled = p[Keys.MASTER_ENABLED] ?: d.masterEnabled,
            autoStartOnBoot = p[Keys.AUTO_START_BOOT] ?: d.autoStartOnBoot,
            appLanguage = p[Keys.APP_LANGUAGE] ?: d.appLanguage,
            blueLightEnabled = p[Keys.BLUE_LIGHT_ENABLED] ?: d.blueLightEnabled,
            dynamicScheduleEnabled = p[Keys.DYNAMIC_SCHEDULE] ?: d.dynamicScheduleEnabled,
            minBlueLightIntensity = p[Keys.MIN_BLUE_LIGHT] ?: d.minBlueLightIntensity,
            maxBlueLightIntensity = p[Keys.MAX_BLUE_LIGHT] ?: d.maxBlueLightIntensity,
            manualBlueLightIntensity = p[Keys.MANUAL_BLUE_LIGHT] ?: d.manualBlueLightIntensity,
            colorTemperatureKelvin = p[Keys.COLOR_KELVIN] ?: d.colorTemperatureKelvin,
            amberRednessBias = p[Keys.AMBER_REDNESS_BIAS] ?: d.amberRednessBias,
            rampStartHour = p[Keys.RAMP_START_HOUR] ?: d.rampStartHour,
            rampPeakHour = p[Keys.RAMP_PEAK_HOUR] ?: d.rampPeakHour,
            morningResetHour = p[Keys.MORNING_RESET_HOUR] ?: d.morningResetHour,
            paperModeEnabled = p[Keys.PAPER_MODE_ENABLED] ?: d.paperModeEnabled,
            paperDynamicBoost = p[Keys.PAPER_DYNAMIC_BOOST] ?: d.paperDynamicBoost,
            paperGrainIntensity = p[Keys.PAPER_GRAIN] ?: d.paperGrainIntensity,
            paperMatteSoftness = p[Keys.PAPER_MATTE] ?: d.paperMatteSoftness,
            dcDimmingEnabled = p[Keys.DC_DIMMING_ENABLED] ?: d.dcDimmingEnabled,
            extraDimIntensity = p[Keys.EXTRA_DIM] ?: d.extraDimIntensity,
            lockHardwareBrightnessFloor = p[Keys.LOCK_HW_FLOOR] ?: d.lockHardwareBrightnessFloor,
            hardwareBrightnessFloor = p[Keys.HW_FLOOR] ?: d.hardwareBrightnessFloor,
            ambientAdaptiveEnabled = p[Keys.AMBIENT_ENABLED] ?: d.ambientAdaptiveEnabled,
            darkRoomBoost = p[Keys.DARK_ROOM_BOOST] ?: d.darkRoomBoost,
            brightSunEaseOff = p[Keys.BRIGHT_SUN_EASE] ?: d.brightSunEaseOff,
            blinkCueEnabled = p[Keys.BLINK_CUE_ENABLED] ?: d.blinkCueEnabled,
            blinkIntervalSeconds = p[Keys.BLINK_INTERVAL] ?: d.blinkIntervalSeconds,
            blinkCueOpacity = p[Keys.BLINK_OPACITY] ?: d.blinkCueOpacity,
            microBreakEnabled = p[Keys.MICRO_BREAK_ENABLED] ?: d.microBreakEnabled,
            microBreakWorkMinutes = p[Keys.MICRO_BREAK_WORK_MIN] ?: d.microBreakWorkMinutes,
            microBreakDurationSeconds = p[Keys.MICRO_BREAK_DURATION_SEC] ?: d.microBreakDurationSeconds,
            perAppAutoPauseEnabled = p[Keys.PER_APP_PAUSE_ENABLED] ?: d.perAppAutoPauseEnabled,
            excludedPackages = p[Keys.EXCLUDED_PACKAGES] ?: d.excludedPackages,
            distanceGuardEnabled = p[Keys.DISTANCE_GUARD_ENABLED] ?: d.distanceGuardEnabled,
            distanceCheckIntervalSeconds = p[Keys.DISTANCE_INTERVAL_SEC] ?: d.distanceCheckIntervalSeconds,
            distanceFaceWidthThreshold = p[Keys.DISTANCE_THRESHOLD] ?: d.distanceFaceWidthThreshold
        )
    }

    suspend fun update(transform: (EyeCareSettings) -> EyeCareSettings) {
        context.eyeCareDataStore.edit { p ->
            val d = EyeCareSettings()
            val current = EyeCareSettings(
                masterEnabled = p[Keys.MASTER_ENABLED] ?: d.masterEnabled,
                autoStartOnBoot = p[Keys.AUTO_START_BOOT] ?: d.autoStartOnBoot,
                appLanguage = p[Keys.APP_LANGUAGE] ?: d.appLanguage,
                blueLightEnabled = p[Keys.BLUE_LIGHT_ENABLED] ?: d.blueLightEnabled,
                dynamicScheduleEnabled = p[Keys.DYNAMIC_SCHEDULE] ?: d.dynamicScheduleEnabled,
                minBlueLightIntensity = p[Keys.MIN_BLUE_LIGHT] ?: d.minBlueLightIntensity,
                maxBlueLightIntensity = p[Keys.MAX_BLUE_LIGHT] ?: d.maxBlueLightIntensity,
                manualBlueLightIntensity = p[Keys.MANUAL_BLUE_LIGHT] ?: d.manualBlueLightIntensity,
                colorTemperatureKelvin = p[Keys.COLOR_KELVIN] ?: d.colorTemperatureKelvin,
                amberRednessBias = p[Keys.AMBER_REDNESS_BIAS] ?: d.amberRednessBias,
                rampStartHour = p[Keys.RAMP_START_HOUR] ?: d.rampStartHour,
                rampPeakHour = p[Keys.RAMP_PEAK_HOUR] ?: d.rampPeakHour,
                morningResetHour = p[Keys.MORNING_RESET_HOUR] ?: d.morningResetHour,
                paperModeEnabled = p[Keys.PAPER_MODE_ENABLED] ?: d.paperModeEnabled,
                paperDynamicBoost = p[Keys.PAPER_DYNAMIC_BOOST] ?: d.paperDynamicBoost,
                paperGrainIntensity = p[Keys.PAPER_GRAIN] ?: d.paperGrainIntensity,
                paperMatteSoftness = p[Keys.PAPER_MATTE] ?: d.paperMatteSoftness,
                dcDimmingEnabled = p[Keys.DC_DIMMING_ENABLED] ?: d.dcDimmingEnabled,
                extraDimIntensity = p[Keys.EXTRA_DIM] ?: d.extraDimIntensity,
                lockHardwareBrightnessFloor = p[Keys.LOCK_HW_FLOOR] ?: d.lockHardwareBrightnessFloor,
                hardwareBrightnessFloor = p[Keys.HW_FLOOR] ?: d.hardwareBrightnessFloor,
                ambientAdaptiveEnabled = p[Keys.AMBIENT_ENABLED] ?: d.ambientAdaptiveEnabled,
                darkRoomBoost = p[Keys.DARK_ROOM_BOOST] ?: d.darkRoomBoost,
                brightSunEaseOff = p[Keys.BRIGHT_SUN_EASE] ?: d.brightSunEaseOff,
                blinkCueEnabled = p[Keys.BLINK_CUE_ENABLED] ?: d.blinkCueEnabled,
                blinkIntervalSeconds = p[Keys.BLINK_INTERVAL] ?: d.blinkIntervalSeconds,
                blinkCueOpacity = p[Keys.BLINK_OPACITY] ?: d.blinkCueOpacity,
                microBreakEnabled = p[Keys.MICRO_BREAK_ENABLED] ?: d.microBreakEnabled,
                microBreakWorkMinutes = p[Keys.MICRO_BREAK_WORK_MIN] ?: d.microBreakWorkMinutes,
                microBreakDurationSeconds = p[Keys.MICRO_BREAK_DURATION_SEC] ?: d.microBreakDurationSeconds,
                perAppAutoPauseEnabled = p[Keys.PER_APP_PAUSE_ENABLED] ?: d.perAppAutoPauseEnabled,
                excludedPackages = p[Keys.EXCLUDED_PACKAGES] ?: d.excludedPackages,
                distanceGuardEnabled = p[Keys.DISTANCE_GUARD_ENABLED] ?: d.distanceGuardEnabled,
                distanceCheckIntervalSeconds = p[Keys.DISTANCE_INTERVAL_SEC] ?: d.distanceCheckIntervalSeconds,
                distanceFaceWidthThreshold = p[Keys.DISTANCE_THRESHOLD] ?: d.distanceFaceWidthThreshold
            )
            val updated = transform(current)
            p[Keys.MASTER_ENABLED] = updated.masterEnabled
            p[Keys.AUTO_START_BOOT] = updated.autoStartOnBoot
            p[Keys.APP_LANGUAGE] = updated.appLanguage
            p[Keys.BLUE_LIGHT_ENABLED] = updated.blueLightEnabled
            p[Keys.DYNAMIC_SCHEDULE] = updated.dynamicScheduleEnabled
            p[Keys.MIN_BLUE_LIGHT] = updated.minBlueLightIntensity
            p[Keys.MAX_BLUE_LIGHT] = updated.maxBlueLightIntensity
            p[Keys.MANUAL_BLUE_LIGHT] = updated.manualBlueLightIntensity
            p[Keys.COLOR_KELVIN] = updated.colorTemperatureKelvin
            p[Keys.AMBER_REDNESS_BIAS] = updated.amberRednessBias
            p[Keys.RAMP_START_HOUR] = updated.rampStartHour
            p[Keys.RAMP_PEAK_HOUR] = updated.rampPeakHour
            p[Keys.MORNING_RESET_HOUR] = updated.morningResetHour
            p[Keys.PAPER_MODE_ENABLED] = updated.paperModeEnabled
            p[Keys.PAPER_DYNAMIC_BOOST] = updated.paperDynamicBoost
            p[Keys.PAPER_GRAIN] = updated.paperGrainIntensity
            p[Keys.PAPER_MATTE] = updated.paperMatteSoftness
            p[Keys.DC_DIMMING_ENABLED] = updated.dcDimmingEnabled
            p[Keys.EXTRA_DIM] = updated.extraDimIntensity
            p[Keys.LOCK_HW_FLOOR] = updated.lockHardwareBrightnessFloor
            p[Keys.HW_FLOOR] = updated.hardwareBrightnessFloor
            p[Keys.AMBIENT_ENABLED] = updated.ambientAdaptiveEnabled
            p[Keys.DARK_ROOM_BOOST] = updated.darkRoomBoost
            p[Keys.BRIGHT_SUN_EASE] = updated.brightSunEaseOff
            p[Keys.BLINK_CUE_ENABLED] = updated.blinkCueEnabled
            p[Keys.BLINK_INTERVAL] = updated.blinkIntervalSeconds
            p[Keys.BLINK_OPACITY] = updated.blinkCueOpacity
            p[Keys.MICRO_BREAK_ENABLED] = updated.microBreakEnabled
            p[Keys.MICRO_BREAK_WORK_MIN] = updated.microBreakWorkMinutes
            p[Keys.MICRO_BREAK_DURATION_SEC] = updated.microBreakDurationSeconds
            p[Keys.PER_APP_PAUSE_ENABLED] = updated.perAppAutoPauseEnabled
            p[Keys.EXCLUDED_PACKAGES] = updated.excludedPackages
            p[Keys.DISTANCE_GUARD_ENABLED] = updated.distanceGuardEnabled
            p[Keys.DISTANCE_INTERVAL_SEC] = updated.distanceCheckIntervalSeconds
            p[Keys.DISTANCE_THRESHOLD] = updated.distanceFaceWidthThreshold
        }
    }
}
