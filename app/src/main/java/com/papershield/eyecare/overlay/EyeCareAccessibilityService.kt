package com.papershield.eyecare.overlay

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.papershield.eyecare.data.SettingsRepository
import com.papershield.eyecare.engine.ComputedFilterParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Coordinates the TYPE_ACCESSIBILITY_OVERLAY host and silently binds
 * EyeCareOverlayService so the filter runs across notifications and all apps
 * with zero persistent notification.
 */
object EyeCareAccessibilityBridge {
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var serviceInstance: EyeCareAccessibilityService? = null
    @Volatile
    private var connectionListener: ((Boolean) -> Unit)? = null
    @Volatile
    private var sensitiveHiddenListener: ((String?) -> Unit)? = null

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    fun isConnected(): Boolean = serviceInstance != null

    internal fun setConnectionListener(listener: ((Boolean) -> Unit)?) {
        connectionListener = listener
    }

    internal fun setSensitiveHiddenListener(listener: ((String?) -> Unit)?) {
        sensitiveHiddenListener = listener
    }

    internal fun notifySensitiveHidden(pkg: String?) {
        mainHandler.post { sensitiveHiddenListener?.invoke(pkg) }
    }

    internal fun onConnected(service: EyeCareAccessibilityService) {
        serviceInstance = service
        _connected.value = true
        mainHandler.post { connectionListener?.invoke(true) }
    }

    internal fun onDisconnected(service: EyeCareAccessibilityService) {
        if (serviceInstance === service) {
            serviceInstance = null
            _connected.value = false
            mainHandler.post { connectionListener?.invoke(false) }
        }
    }

    fun bindEngine(): Boolean {
        val svc = serviceInstance ?: return false
        mainHandler.post { svc.bindEngineService() }
        return true
    }

    fun unbindEngine() {
        val svc = serviceInstance ?: return
        mainHandler.post { svc.unbindEngineService() }
    }

    fun setAutoHideOnSensitivePrompts(enabled: Boolean) {
        val svc = serviceInstance ?: return
        mainHandler.post { svc.setAutoHideOnSensitivePrompts(enabled) }
    }

    fun attachOverlay(): Boolean {
        val svc = serviceInstance ?: return false
        mainHandler.post { svc.attachAccessibilityOverlay() }
        return true
    }

    fun detachOverlay() {
        val svc = serviceInstance ?: return
        mainHandler.post { svc.detachAccessibilityOverlay() }
    }

    fun updateFilter(
        params: ComputedFilterParams,
        blinkOpacity: Float,
        breakDue: Boolean,
        tooClose: Boolean
    ): Boolean {
        val svc = serviceInstance ?: return false
        mainHandler.post { svc.applyFilter(params, blinkOpacity, breakDue, tooClose) }
        return true
    }

    fun setPausedSmoothly(paused: Boolean): Boolean {
        val svc = serviceInstance ?: return false
        mainHandler.post { svc.setPausedForApp(paused) }
        return true
    }

    fun triggerBlinkPulse(): Boolean {
        val svc = serviceInstance ?: return false
        mainHandler.post { svc.overlayView?.triggerBlinkPulse() }
        return true
    }
}

class EyeCareAccessibilityService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    internal var overlayView: EyeCareOverlayView? = null
    private var isEngineBound = false

    private var autoHideOnSensitivePrompts = true
    private var hiddenForSensitivePkg: String? = null
    private var pausedForApp = false
    private var lastParams: ComputedFilterParams? = null
    private var lastBlinkOpacity: Float = 0.35f
    private var lastBreakDue: Boolean = false
    private var lastTooClose: Boolean = false

    private val engineConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) = Unit
        override fun onServiceDisconnected(name: ComponentName?) {
            isEngineBound = false
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        EyeCareAccessibilityBridge.onConnected(this)

        // Auto-resume silently if masterEnabled was already active (e.g. after reboot)
        scope.launch {
            val settings = SettingsRepository(applicationContext).settingsFlow.first()
            autoHideOnSensitivePrompts = settings.autoHideOnSensitivePrompts
            if (settings.masterEnabled) {
                EyeCareAccessibilityBridge.bindEngine()
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (!autoHideOnSensitivePrompts) {
            if (hiddenForSensitivePkg != null) {
                setHiddenForSensitive(null)
            }
            return
        }

        val pkg = event.packageName?.toString()
        val cls = event.className?.toString()

        if (SensitiveWindowDetector.isSensitiveWindow(pkg, cls)) {
            setHiddenForSensitive(pkg)
        } else if (hiddenForSensitivePkg != null && !SensitiveWindowDetector.isTransientNonActivityEvent(cls)) {
            setHiddenForSensitive(null)
        }
    }

    override fun onInterrupt() = Unit

    internal fun setAutoHideOnSensitivePrompts(enabled: Boolean) {
        autoHideOnSensitivePrompts = enabled
        if (!enabled && hiddenForSensitivePkg != null) {
            setHiddenForSensitive(null)
        }
    }

    private fun setHiddenForSensitive(pkg: String?) {
        if (hiddenForSensitivePkg == pkg) return
        hiddenForSensitivePkg = pkg
        if (pkg != null) {
            // Fully detach the window so InputFlinger never sets FLAG_WINDOW_IS_OBSCURED
            detachAccessibilityOverlay()
        } else if (!pausedForApp && isEngineBound && lastParams != null) {
            attachAccessibilityOverlay()
            lastParams?.let { p ->
                overlayView?.updateFilter(p, lastBlinkOpacity, lastBreakDue, lastTooClose)
            }
        }
        EyeCareAccessibilityBridge.notifySensitiveHidden(pkg)
    }

    internal fun setPausedForApp(paused: Boolean) {
        if (pausedForApp == paused) return
        pausedForApp = paused
        if (paused) {
            // Detach completely so apps using filterTouchesWhenObscured accept touches
            detachAccessibilityOverlay()
        } else if (hiddenForSensitivePkg == null && isEngineBound && lastParams != null) {
            attachAccessibilityOverlay()
            lastParams?.let { p ->
                overlayView?.updateFilter(p, lastBlinkOpacity, lastBreakDue, lastTooClose)
            }
        }
    }

    internal fun bindEngineService() {
        if (isEngineBound) return
        val intent = Intent(this, EyeCareOverlayService::class.java)
            .setAction(EyeCareOverlayService.ACTION_START)
        runCatching {
            if (bindService(intent, engineConnection, Context.BIND_AUTO_CREATE)) {
                isEngineBound = true
            }
        }
    }

    internal fun unbindEngineService() {
        if (!isEngineBound) return
        runCatching { unbindService(engineConnection) }
        isEngineBound = false
    }

    internal fun applyFilter(
        params: ComputedFilterParams,
        blinkOpacity: Float,
        breakDue: Boolean,
        tooClose: Boolean
    ) {
        lastParams = params
        lastBlinkOpacity = blinkOpacity
        lastBreakDue = breakDue
        lastTooClose = tooClose
        // Never re-attach while hidden over a Google/system security prompt or excluded app
        if (hiddenForSensitivePkg != null || pausedForApp) return
        attachAccessibilityOverlay()
        overlayView?.updateFilter(params, blinkOpacity, breakDue, tooClose)
    }

    internal fun attachAccessibilityOverlay() {
        if (overlayView != null || hiddenForSensitivePkg != null || pausedForApp) return
        val view = EyeCareOverlayView(this)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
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

    internal fun detachAccessibilityOverlay() {
        overlayView?.let { view ->
            view.release()
            runCatching { windowManager.removeView(view) }
        }
        overlayView = null
    }

    override fun onUnbind(intent: Intent?): Boolean {
        unbindEngineService()
        detachAccessibilityOverlay()
        hiddenForSensitivePkg = null
        pausedForApp = false
        lastParams = null
        EyeCareAccessibilityBridge.onDisconnected(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        scope.cancel()
        unbindEngineService()
        detachAccessibilityOverlay()
        hiddenForSensitivePkg = null
        pausedForApp = false
        lastParams = null
        EyeCareAccessibilityBridge.onDisconnected(this)
        super.onDestroy()
    }
}
