package com.papershield.eyecare.overlay

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.papershield.eyecare.engine.ComputedFilterParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates the optional TYPE_ACCESSIBILITY_OVERLAY host so EyeCareOverlayService
 * can render above the notification shade, Control Center, keyboard, and apps that hide
 * standard TYPE_APPLICATION_OVERLAY windows on Android 12+.
 */
object EyeCareAccessibilityBridge {
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var serviceInstance: EyeCareAccessibilityService? = null
    @Volatile
    private var connectionListener: ((Boolean) -> Unit)? = null

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    fun isConnected(): Boolean = serviceInstance != null

    internal fun setConnectionListener(listener: ((Boolean) -> Unit)?) {
        connectionListener = listener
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
        mainHandler.post {
            svc.attachAccessibilityOverlay()
            svc.overlayView?.updateFilter(params, blinkOpacity, breakDue, tooClose)
        }
        return true
    }

    fun setPausedSmoothly(paused: Boolean): Boolean {
        val svc = serviceInstance ?: return false
        mainHandler.post { svc.overlayView?.setPausedSmoothly(paused) }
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
    internal var overlayView: EyeCareOverlayView? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        EyeCareAccessibilityBridge.onConnected(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    internal fun attachAccessibilityOverlay() {
        if (overlayView != null) return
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

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        detachAccessibilityOverlay()
        EyeCareAccessibilityBridge.onDisconnected(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        detachAccessibilityOverlay()
        EyeCareAccessibilityBridge.onDisconnected(this)
        super.onDestroy()
    }
}
