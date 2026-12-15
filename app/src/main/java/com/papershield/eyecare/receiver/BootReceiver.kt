package com.papershield.eyecare.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.papershield.eyecare.data.SettingsRepository
import com.papershield.eyecare.overlay.EyeCareAccessibilityBridge
import com.papershield.eyecare.overlay.EyeCareOverlayService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_LOCKED_BOOT_COMPLETED
        ) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = SettingsRepository(context.applicationContext).settingsFlow.first()
                val canDraw = Settings.canDrawOverlays(context) || EyeCareAccessibilityBridge.isConnected()
                if (settings.autoStartOnBoot && settings.masterEnabled && canDraw) {
                    EyeCareOverlayService.start(context.applicationContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
