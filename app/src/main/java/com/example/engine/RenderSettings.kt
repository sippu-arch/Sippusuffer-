package com.example.engine

enum class CameraPreset {
    CHASE,
    MIRROR,
    SWEEP,
}

enum class DriveMode {
    AUTO,
    BOOST,
    CRUISE,
}

enum class WorldBiome {
    CITY,
    MOUNTAIN,
    JUNGLE,
    DESERT,
}

enum class QualityTier {
    AUTO,
    SMOOTH,
    ULTRA,
}

data class RenderSettings(
    val instancingHigh: Boolean = true,
    val pbrEnabled: Boolean = true,
    val planarReflections: Boolean = true,
    val bloomEnabled: Boolean = true,
    val volumetricLight: Boolean = true,
    val colorGradingAndMotionBlur: Boolean = true,
    val cameraPreset: CameraPreset = CameraPreset.CHASE,
    val driveMode: DriveMode = DriveMode.AUTO,
    val biome: WorldBiome = WorldBiome.CITY,
    val qualityTier: QualityTier = QualityTier.AUTO,
    val musicEnabled: Boolean = true,
    val isPlaying: Boolean = true,
    val boostHeld: Boolean = false,
)

data class TelemetryState(
    val speedKmh: Float = 150f,
    val altitudeMeters: Float = 0.72f,
    val fovDegrees: Float = 54f,
    val bankDegrees: Float = 0f,
    val instanceCount: Int = 2480,
    val fps: Int = 60,
    val normalizedSpeed: Float = 0f,
)
