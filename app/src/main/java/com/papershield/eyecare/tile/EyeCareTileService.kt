package com.papershield.eyecare.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.papershield.eyecare.data.SettingsRepository
import com.papershield.eyecare.overlay.EyeCareAccessibilityBridge
import com.papershield.eyecare.overlay.EyeCareOverlayService
import com.papershield.eyecare.overlay.EyeCareRuntimeState
import com.papershield.eyecare.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class EyeCareTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        if (!Settings.canDrawOverlays(this) && !EyeCareAccessibilityBridge.isConnected()) {
            openApp()
            return
        }

        val running = EyeCareRuntimeState.status.value.serviceRunning
        val repo = SettingsRepository(applicationContext)
        scope.launch {
            if (running) {
                repo.update { it.copy(masterEnabled = false) }
                EyeCareOverlayService.stop(applicationContext)
            } else {
                repo.update { it.copy(masterEnabled = true) }
                EyeCareOverlayService.start(applicationContext)
            }
            refreshTile(!running)
        }
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pi = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pi)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun refreshTile(forceActive: Boolean? = null) {
        val tile = qsTile ?: return
        val active = forceActive ?: EyeCareRuntimeState.status.value.serviceRunning
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "PaperShield"
        tile.updateTile()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
