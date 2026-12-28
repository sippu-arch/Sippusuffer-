package com.example.ui

import androidx.lifecycle.ViewModel
import com.example.engine.CameraPreset
import com.example.engine.DriveMode
import com.example.engine.QualityTier
import com.example.engine.RenderSettings
import com.example.engine.TelemetryState
import com.example.engine.WorldBiome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicReference

class MainViewModel : ViewModel() {
    private val _settings = MutableStateFlow(RenderSettings())
    val settings: StateFlow<RenderSettings> = _settings.asStateFlow()

    val settingsSnapshot = AtomicReference(RenderSettings())

    private val _telemetry = MutableStateFlow(TelemetryState())
    val telemetry: StateFlow<TelemetryState> = _telemetry.asStateFlow()

    private val _hudVisible = MutableStateFlow(true)
    val hudVisible: StateFlow<Boolean> = _hudVisible.asStateFlow()

    private val _fxPanelOpen = MutableStateFlow(false)
    val fxPanelOpen: StateFlow<Boolean> = _fxPanelOpen.asStateFlow()

    private fun updateSettings(transform: (RenderSettings) -> RenderSettings) {
        _settings.update { current ->
            val next = transform(current)
            settingsSnapshot.set(next)
            next
        }
    }

    fun onTelemetry(state: TelemetryState) {
        _telemetry.value = state
    }

    fun toggleHud() {
        _hudVisible.update { !it }
        if (!_hudVisible.value) _fxPanelOpen.value = false
    }

    fun toggleFxPanel() {
        _fxPanelOpen.update { !it }
    }

    fun closeFxPanel() {
        _fxPanelOpen.value = false
    }

    fun togglePlay() = updateSettings { it.copy(isPlaying = !it.isPlaying) }

    fun toggleMusic() = updateSettings { it.copy(musicEnabled = !it.musicEnabled) }

    fun setBiome(biome: WorldBiome) = updateSettings { it.copy(biome = biome) }

    fun cycleBiome() = updateSettings {
        val all = WorldBiome.entries
        it.copy(biome = all[(it.biome.ordinal + 1) % all.size])
    }

    fun setCameraPreset(preset: CameraPreset) = updateSettings { it.copy(cameraPreset = preset) }

    fun cycleCamera() = updateSettings {
        val all = CameraPreset.entries
        it.copy(cameraPreset = all[(it.cameraPreset.ordinal + 1) % all.size])
    }

    fun setDriveMode(mode: DriveMode) = updateSettings { it.copy(driveMode = mode) }

    fun setQualityTier(tier: QualityTier) = updateSettings { it.copy(qualityTier = tier) }

    fun setBoostHeld(held: Boolean) = updateSettings { it.copy(boostHeld = held) }

    fun toggleInstancing() = updateSettings { it.copy(instancingHigh = !it.instancingHigh) }

    fun togglePbr() = updateSettings { it.copy(pbrEnabled = !it.pbrEnabled) }

    fun togglePlanarReflections() = updateSettings { it.copy(planarReflections = !it.planarReflections) }

    fun toggleBloom() = updateSettings { it.copy(bloomEnabled = !it.bloomEnabled) }

    fun toggleVolumetric() = updateSettings { it.copy(volumetricLight = !it.volumetricLight) }

    fun toggleColorGrading() = updateSettings {
        it.copy(colorGradingAndMotionBlur = !it.colorGradingAndMotionBlur)
    }
}
