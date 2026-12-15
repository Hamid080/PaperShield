package com.papershield.eyecare.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.papershield.eyecare.R
import com.papershield.eyecare.data.SettingsRepository
import com.papershield.eyecare.engine.AmbientLightMonitor
import com.papershield.eyecare.engine.CircadianCalculator
import com.papershield.eyecare.engine.DistanceGuardMonitor
import com.papershield.eyecare.engine.ForegroundAppMonitor
import com.papershield.eyecare.model.EyeCareSettings
import com.papershield.eyecare.model.LiveEngineStatus
import com.papershield.eyecare.ui.MainActivity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

object EyeCareRuntimeState {
    private val _status = MutableStateFlow(LiveEngineStatus())
    val status: StateFlow<LiveEngineStatus> = _status.asStateFlow()

    internal fun update(transform: (LiveEngineStatus) -> LiveEngineStatus) {
        _status.value = transform(_status.value)
    }
}

class EyeCareOverlayService : LifecycleService() {

    companion object {
        const val ACTION_START = "com.papershield.eyecare.START"
        const val ACTION_STOP = "com.papershield.eyecare.STOP"
        const val ACTION_RESET_BREAK = "com.papershield.eyecare.RESET_BREAK"

        private const val CHANNEL_ID = "papershield_service_channel"
        private const val NOTIFICATION_ID = 2026

        fun start(context: Context) {
            val intent = Intent(context, EyeCareOverlayService::class.java).setAction(ACTION_START)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, EyeCareOverlayService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }

        fun resetBreakTimer(context: Context) {
            val intent = Intent(context, EyeCareOverlayService::class.java).setAction(ACTION_RESET_BREAK)
            context.startService(intent)
        }
    }

    private lateinit var repository: SettingsRepository
    private lateinit var windowManager: WindowManager
    private var overlayView: EyeCareOverlayView? = null
    private var ambientMonitor: AmbientLightMonitor? = null
    private var distanceMonitor: DistanceGuardMonitor? = null

    private var currentSettings: EyeCareSettings = EyeCareSettings()
    private var currentLux: Float? = null
    private var isScreenOn: Boolean = true
    private var screenOffTimestampMs: Long = 0L
    private var continuousScreenOnSeconds: Int = 0
    private var breakDue: Boolean = false
    private var breakRemainingSeconds: Int = 0
    private var pausedForApp: String? = null
    private var tooCloseWarning: Boolean = false

    private var blinkJob: Job? = null
    private var distanceJob: Job? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenOn = false
                    screenOffTimestampMs = System.currentTimeMillis()
                    ambientMonitor?.stop()
                }
                Intent.ACTION_SCREEN_ON -> {
                    isScreenOn = true
                    val offDurationSec = (System.currentTimeMillis() - screenOffTimestampMs) / 1000L
                    if (offDurationSec >= currentSettings.microBreakDurationSeconds) {
                        resetMicroBreakState()
                    }
                    if (currentSettings.ambientAdaptiveEnabled) {
                        ambientMonitor?.start()
                    }
                    recomputeAndRender()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        repository = SettingsRepository(applicationContext)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())

        if (!Settings.canDrawOverlays(this) && !EyeCareAccessibilityBridge.isConnected()) {
            stopSelf()
            return
        }

        EyeCareAccessibilityBridge.setConnectionListener { connected ->
            if (connected) {
                detachStandardOverlay()
                EyeCareAccessibilityBridge.attachOverlay()
            } else if (Settings.canDrawOverlays(this)) {
                attachStandardOverlay()
            }
            recomputeAndRender()
        }

        ensureActiveOverlayAttached()

        ambientMonitor = AmbientLightMonitor(this) { lux ->
            currentLux = lux
            recomputeAndRender()
        }
        distanceMonitor = DistanceGuardMonitor(this, this)

        registerReceiver(
            screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_ON)
                addAction(Intent.ACTION_SCREEN_OFF)
            }
        )

        EyeCareRuntimeState.update { it.copy(serviceRunning = true) }

        observeSettings()
        startMainLoops()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_STOP -> {
                lifecycleScope.launch {
                    repository.update { it.copy(masterEnabled = false) }
                    stopSelf()
                }
            }
            ACTION_RESET_BREAK -> {
                resetMicroBreakState()
                recomputeAndRender()
            }
        }
        return START_STICKY
    }

    private fun ensureActiveOverlayAttached() {
        if (EyeCareAccessibilityBridge.isConnected()) {
            detachStandardOverlay()
            EyeCareAccessibilityBridge.attachOverlay()
        } else if (Settings.canDrawOverlays(this)) {
            attachStandardOverlay()
        }
    }

    private fun attachStandardOverlay() {
        if (overlayView != null || !Settings.canDrawOverlays(this)) return
        val view = EyeCareOverlayView(this)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        runCatching {
            windowManager.addView(view, params)
            overlayView = view
        }
    }

    private fun detachStandardOverlay() {
        overlayView?.let { view ->
            view.release()
            runCatching { windowManager.removeView(view) }
        }
        overlayView = null
    }

    private fun observeSettings() {
        lifecycleScope.launch {
            repository.settingsFlow.collect { settings ->
                currentSettings = settings

                if (settings.ambientAdaptiveEnabled && isScreenOn) {
                    ambientMonitor?.start()
                } else {
                    ambientMonitor?.stop()
                    currentLux = null
                }

                if (!settings.perAppAutoPauseEnabled) {
                    pausedForApp = null
                    if (!EyeCareAccessibilityBridge.setPausedSmoothly(false)) {
                        overlayView?.setPausedSmoothly(false)
                    }
                }

                if (!settings.microBreakEnabled) {
                    resetMicroBreakState()
                }

                if (!settings.distanceGuardEnabled) {
                    tooCloseWarning = false
                }

                restartBlinkLoop()
                restartDistanceLoop()
                enforceHardwareBrightnessFloorIfNeeded()
                recomputeAndRender()
            }
        }
    }

    private fun startMainLoops() {
        // 1-second loop for 20-20-20 timer + periodic circadian & foreground-app check
        lifecycleScope.launch {
            var tickCount = 0
            while (isActive) {
                delay(1_000L)
                if (!isScreenOn) continue
                tickCount++

                // 20-20-20 Micro-Break Tracker
                if (currentSettings.microBreakEnabled) {
                    if (breakDue) {
                        if (breakRemainingSeconds > 0) {
                            breakRemainingSeconds--
                        } else {
                            resetMicroBreakState()
                        }
                    } else {
                        continuousScreenOnSeconds++
                        val limitSeconds = currentSettings.microBreakWorkMinutes * 60
                        if (continuousScreenOnSeconds >= limitSeconds) {
                            breakDue = true
                            breakRemainingSeconds = currentSettings.microBreakDurationSeconds
                        }
                    }
                }

                // Per-App Auto-Pause (check every 2 seconds)
                if (currentSettings.perAppAutoPauseEnabled && tickCount % 2 == 0) {
                    val fgPkg = ForegroundAppMonitor.getCurrentForegroundPackage(this@EyeCareOverlayService)
                    val shouldPause = fgPkg != null && currentSettings.excludedPackages.contains(fgPkg)
                    pausedForApp = if (shouldPause) fgPkg else null
                    if (!EyeCareAccessibilityBridge.setPausedSmoothly(shouldPause)) {
                        overlayView?.setPausedSmoothly(shouldPause)
                    }
                }

                // Refresh Circadian & Status every 15 seconds (or immediately during break countdown)
                if (tickCount % 15 == 0 || breakDue || tickCount % 2 == 0) {
                    recomputeAndRender()
                }
            }
        }
    }

    private fun restartBlinkLoop() {
        blinkJob?.cancel()
        if (!currentSettings.blinkCueEnabled) return
        blinkJob = lifecycleScope.launch {
            while (isActive) {
                val waitMs = currentSettings.blinkIntervalSeconds.coerceIn(4, 20) * 1_000L
                delay(waitMs)
                if (isScreenOn && pausedForApp == null) {
                    if (!EyeCareAccessibilityBridge.triggerBlinkPulse()) {
                        overlayView?.triggerBlinkPulse()
                    }
                }
            }
        }
    }

    private fun restartDistanceLoop() {
        distanceJob?.cancel()
        if (!currentSettings.distanceGuardEnabled) return
        distanceJob = lifecycleScope.launch {
            while (isActive) {
                val waitMs = currentSettings.distanceCheckIntervalSeconds.coerceIn(15, 180) * 1_000L
                delay(waitMs)
                if (isScreenOn) {
                    distanceMonitor?.runSingleCheck(currentSettings.distanceFaceWidthThreshold) { close ->
                        tooCloseWarning = close
                        recomputeAndRender()
                    }
                }
            }
        }
    }

    private fun enforceHardwareBrightnessFloorIfNeeded() {
        if (!currentSettings.dcDimmingEnabled || !currentSettings.lockHardwareBrightnessFloor) return
        if (!Settings.System.canWrite(this)) return

        runCatching {
            val currentBrightness = Settings.System.getInt(
                contentResolver,
                Settings.System.SCREEN_BRIGHTNESS,
                128
            )
            val floorValue = (currentSettings.hardwareBrightnessFloor.coerceIn(0.2f, 0.85f) * 255).toInt()
            if (currentBrightness < floorValue) {
                Settings.System.putInt(
                    contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
                )
                Settings.System.putInt(
                    contentResolver,
                    Settings.System.SCREEN_BRIGHTNESS,
                    floorValue
                )
            }
        }
    }

    private fun resetMicroBreakState() {
        continuousScreenOnSeconds = 0
        breakDue = false
        breakRemainingSeconds = 0
    }

    private fun recomputeAndRender() {
        val computed = CircadianCalculator.computeFilterParams(
            settings = currentSettings,
            ambientLux = currentLux
        )
        val usingAccessibility = EyeCareAccessibilityBridge.updateFilter(
            params = computed,
            blinkOpacity = currentSettings.blinkCueOpacity,
            breakDue = breakDue,
            tooClose = tooCloseWarning
        )
        if (usingAccessibility) {
            detachStandardOverlay()
        } else {
            attachStandardOverlay()
            overlayView?.updateFilter(
                newParams = computed,
                blinkOpacity = currentSettings.blinkCueOpacity,
                breakDue = breakDue,
                tooClose = tooCloseWarning
            )
        }
        EyeCareRuntimeState.update {
            it.copy(
                serviceRunning = true,
                usingAccessibilityOverlay = usingAccessibility,
                circadianFactor = computed.circadianFactor,
                effectiveBlueLightAlpha = computed.blueLightAlpha,
                effectiveKelvin = computed.effectiveKelvin,
                effectivePaperGrain = computed.paperGrainAlpha,
                effectivePaperMatte = computed.paperMatteAlpha,
                effectiveExtraDim = computed.extraDimAlpha,
                ambientLux = currentLux,
                pausedForApp = pausedForApp,
                screenOnMinutes = continuousScreenOnSeconds / 60,
                breakDue = breakDue,
                breakRemainingSeconds = breakRemainingSeconds,
                tooCloseWarning = tooCloseWarning
            )
        }
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "PaperShield Eye-Care Filter",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps the adaptive screen filter active in the background"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, EyeCareOverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_eye_care)
            .setContentTitle("PaperShield فعال است")
            .setContentText("فیلتر نور داینامیک و محافظت از چشم در حال اجراست")
            .setOngoing(true)
            .setContentIntent(openIntent)
            .addAction(0, "توقف فیلتر", stopIntent)
            .build()
    }

    override fun onDestroy() {
        super.onDestroy()
        blinkJob?.cancel()
        distanceJob?.cancel()
        ambientMonitor?.stop()
        distanceMonitor?.shutdown()
        runCatching { unregisterReceiver(screenReceiver) }
        EyeCareAccessibilityBridge.setConnectionListener(null)
        EyeCareAccessibilityBridge.detachOverlay()
        detachStandardOverlay()
        EyeCareRuntimeState.update { LiveEngineStatus(serviceRunning = false) }
    }
}
