package com.papershield.eyecare.ui

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.papershield.eyecare.data.SettingsRepository
import com.papershield.eyecare.model.EyeCareSettings
import com.papershield.eyecare.model.LiveEngineStatus
import com.papershield.eyecare.overlay.EyeCareAccessibilityBridge
import com.papershield.eyecare.overlay.EyeCareOverlayService
import com.papershield.eyecare.overlay.EyeCareRuntimeState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class EyeCareViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SettingsRepository(application.applicationContext)

    val settings: StateFlow<EyeCareSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = EyeCareSettings()
    )

    val liveStatus: StateFlow<LiveEngineStatus> = EyeCareRuntimeState.status
    val accessibilityConnected: StateFlow<Boolean> = EyeCareAccessibilityBridge.connected

    fun updateSettings(transform: (EyeCareSettings) -> EyeCareSettings) {
        viewModelScope.launch {
            repository.update(transform)
        }
    }

    fun setMasterEnabled(enabled: Boolean) {
        val ctx = getApplication<Application>().applicationContext
        if (enabled && !Settings.canDrawOverlays(ctx) && !EyeCareAccessibilityBridge.isConnected()) return
        viewModelScope.launch {
            repository.update { it.copy(masterEnabled = enabled) }
            if (enabled) {
                EyeCareOverlayService.start(ctx)
            } else {
                EyeCareOverlayService.stop(ctx)
            }
        }
    }

    fun resetMicroBreak() {
        EyeCareOverlayService.resetBreakTimer(getApplication<Application>().applicationContext)
    }
}
