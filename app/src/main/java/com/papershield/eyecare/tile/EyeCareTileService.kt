package com.papershield.eyecare.tile

import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.papershield.eyecare.data.SettingsRepository
import com.papershield.eyecare.overlay.EyeCareAccessibilityBridge
import com.papershield.eyecare.overlay.EyeCareOverlayService
import com.papershield.eyecare.overlay.EyeCareRuntimeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class EyeCareTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        if (!Settings.canDrawOverlays(this) && !EyeCareAccessibilityBridge.isConnected()) return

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

    private fun refreshTile(forceActive: Boolean? = null) {
        val tile = qsTile ?: return
        val active = forceActive ?: EyeCareRuntimeState.status.value.serviceRunning
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "PaperShield"
        tile.updateTile()
    }
}
