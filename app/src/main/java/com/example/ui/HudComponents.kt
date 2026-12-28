package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Texture
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.engine.CameraPreset
import com.example.engine.DriveMode
import com.example.engine.QualityTier
import com.example.engine.RenderSettings
import com.example.engine.TelemetryState
import com.example.engine.WorldBiome
import com.example.ui.theme.AmberFlare
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.HyperLime
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ObsidianPanel
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SteelBorder
import kotlin.math.roundToInt

@Composable
fun TopCinemaBar(
    isPlaying: Boolean,
    musicEnabled: Boolean,
    hudVisible: Boolean,
    fxPanelOpen: Boolean,
    telemetry: TelemetryState,
    onToggleMusic: () -> Unit,
    onShare: () -> Unit,
    onToggleFx: () -> Unit,
    onTogglePlay: () -> Unit,
    onToggleHud: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(
            visible = hudVisible,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180)),
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(20.dp)
                            .background(
                                Brush.verticalGradient(listOf(HyperLime, ElectricCyan)),
                                shape = RoundedCornerShape(2.dp),
                            ),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.brand_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 16.sp),
                        color = FrostWhite,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(if (isPlaying) HyperLime else AmberFlare, CircleShape),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${telemetry.fps} FPS · ${telemetry.instanceCount} INST",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan.copy(alpha = 0.88f),
                    )
                }
            }
        }

        if (!hudVisible) {
            Spacer(Modifier.width(1.dp))
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hudVisible) {
                GlassIconButton(
                    icon = if (musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                    contentDescription = stringResource(
                        if (musicEnabled) R.string.action_mute else R.string.action_unmute
                    ),
                    active = musicEnabled,
                    onClick = onToggleMusic,
                    testTag = "music_toggle_button",
                )
                GlassIconButton(
                    icon = Icons.Rounded.Share,
                    contentDescription = stringResource(R.string.action_share),
                    active = false,
                    onClick = onShare,
                    testTag = "share_app_button",
                )
                GlassIconButton(
                    icon = Icons.Rounded.Tune,
                    contentDescription = stringResource(R.string.action_fx_settings),
                    active = fxPanelOpen,
                    onClick = onToggleFx,
                    testTag = "fx_settings_button",
                )
                GlassIconButton(
                    icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(
                        if (isPlaying) R.string.action_pause else R.string.action_play
                    ),
                    active = !isPlaying,
                    onClick = onTogglePlay,
                    testTag = "play_pause_button",
                )
            }
            GlassIconButton(
                icon = if (hudVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                contentDescription = stringResource(
                    if (hudVisible) R.string.hud_hide else R.string.hud_show
                ),
                active = !hudVisible,
                onClick = onToggleHud,
                testTag = "toggle_hud_button",
            )
        }
    }
}

@Composable
private fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val borderColor = if (active) HyperLime else SteelBorder
    val bgColor = if (active) HyperLime.copy(alpha = 0.16f) else ObsidianSurface
    val iconColor = if (active) HyperLime else FrostWhite
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .clip(RoundedCornerShape(13.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(13.dp))
            .testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconColor,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun BottomTelemetryDock(
    settings: RenderSettings,
    telemetry: TelemetryState,
    onSelectBiome: (WorldBiome) -> Unit,
    onSelectCamera: (CameraPreset) -> Unit,
    onSelectDrive: (DriveMode) -> Unit,
    onBoostHeldChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val biomeAccent = when (settings.biome) {
        WorldBiome.CITY -> ElectricCyan
        WorldBiome.MOUNTAIN -> Color(0xFF7AD7FF)
        WorldBiome.JUNGLE -> Color(0xFF4BFF7A)
        WorldBiome.DESERT -> AmberFlare
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 720.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Biome Selector Strip (City / Pahad / Jangal / Ret)
        SegmentedPillRow(
            options = listOf(
                WorldBiome.CITY to stringResource(R.string.biome_city),
                WorldBiome.MOUNTAIN to stringResource(R.string.biome_mountain),
                WorldBiome.JUNGLE to stringResource(R.string.biome_jungle),
                WorldBiome.DESERT to stringResource(R.string.biome_desert),
            ),
            selected = settings.biome,
            accentColor = biomeAccent,
            onSelect = onSelectBiome,
            tagPrefix = "biome_pill_",
            modifier = Modifier.fillMaxWidth(),
        )

        // Speedometer & live telemetry card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            ObsidianPanel.copy(alpha = 0.86f),
                            ObsidianSurface.copy(alpha = 0.78f),
                            ObsidianPanel.copy(alpha = 0.86f),
                        )
                    )
                )
                .border(1.dp, SteelBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SpeedArcGauge(
                    progress = telemetry.normalizedSpeed,
                    modifier = Modifier.size(58.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = telemetry.speedKmh.roundToInt().toString(),
                            style = MaterialTheme.typography.displayLarge.copy(fontSize = 36.sp),
                            color = if (telemetry.speedKmh >= 285f) HyperLime else FrostWhite,
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = stringResource(R.string.unit_kmh),
                            style = MaterialTheme.typography.labelSmall,
                            color = biomeAccent,
                            modifier = Modifier.padding(bottom = 7.dp),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MiniMetric(
                            label = stringResource(R.string.telemetry_alt),
                            value = String.format("%.2fm", telemetry.altitudeMeters),
                        )
                        MiniMetric(
                            label = stringResource(R.string.telemetry_fov),
                            value = "${telemetry.fovDegrees.roundToInt()}°",
                        )
                    }
                }
            }

            val boostActive = settings.boostHeld || settings.driveMode == DriveMode.BOOST
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (boostActive) {
                            Brush.linearGradient(listOf(HyperLime, ElectricCyan))
                        } else {
                            Brush.linearGradient(
                                listOf(ElectricCyan.copy(alpha = 0.22f), HyperLime.copy(alpha = 0.16f))
                            )
                        }
                    )
                    .border(
                        1.dp,
                        if (boostActive) HyperLime else ElectricCyan.copy(alpha = 0.65f),
                        RoundedCornerShape(16.dp),
                    )
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                onBoostHeldChanged(true)
                                tryAwaitRelease()
                                onBoostHeldChanged(false)
                            },
                        )
                    }
                    .padding(horizontal = 16.dp, vertical = 13.dp)
                    .testTag("boost_hold_button"),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = if (boostActive) Color(0xFF04070D) else HyperLime,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.action_boost),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (boostActive) Color(0xFF04070D) else FrostWhite,
                    )
                }
            }
        }

        // Camera & Drive Mode pill controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SegmentedPillRow(
                options = listOf(
                    CameraPreset.CHASE to stringResource(R.string.cam_chase),
                    CameraPreset.MIRROR to stringResource(R.string.cam_low),
                    CameraPreset.SWEEP to stringResource(R.string.cam_orbit),
                ),
                selected = settings.cameraPreset,
                accentColor = ElectricCyan,
                onSelect = onSelectCamera,
                tagPrefix = "cam_pill_",
                modifier = Modifier.weight(1.0f),
            )
            SegmentedPillRow(
                options = listOf(
                    DriveMode.AUTO to stringResource(R.string.mode_auto),
                    DriveMode.CRUISE to stringResource(R.string.mode_cruise),
                    DriveMode.BOOST to stringResource(R.string.mode_boost),
                ),
                selected = settings.driveMode,
                accentColor = HyperLime,
                onSelect = onSelectDrive,
                tagPrefix = "drive_pill_",
                modifier = Modifier.weight(1.0f),
            )
        }
    }
}

@Composable
private fun SpeedArcGauge(progress: Float, modifier: Modifier = Modifier) {
    val clamped = progress.coerceIn(0f, 1f)
    Canvas(modifier = modifier) {
        val strokeW = 5.5.dp.toPx()
        val pad = strokeW * 0.6f
        val arcSize = Size(size.width - pad * 2f, size.height - pad * 2f)
        val topLeft = Offset(pad, pad)
        drawArc(
            color = Color(0xFF1A293A),
            startAngle = 140f,
            sweepAngle = 260f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Round),
        )
        val sweep = (260f * clamped).coerceAtLeast(12f)
        drawArc(
            brush = Brush.sweepGradient(listOf(ElectricCyan, HyperLime, AmberFlare, ElectricCyan)),
            startAngle = 140f,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun MiniMetric(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MutedSlate)
        Spacer(Modifier.width(4.dp))
        Text(text = value, style = MaterialTheme.typography.labelSmall, color = FrostWhite)
    }
}

@Composable
private fun <T> SegmentedPillRow(
    options: List<Pair<T, String>>,
    selected: T,
    accentColor: Color,
    onSelect: (T) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianSurface.copy(alpha = 0.85f))
            .border(1.dp, SteelBorder, RoundedCornerShape(14.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (isSelected) accentColor.copy(alpha = 0.22f) else Color.Transparent)
                    .border(
                        width = if (isSelected) 1.dp else 0.dp,
                        color = if (isSelected) accentColor.copy(alpha = 0.8f) else Color.Transparent,
                        shape = RoundedCornerShape(11.dp),
                    )
                    .clickable { onSelect(value) }
                    .padding(vertical = 8.dp)
                    .testTag("$tagPrefix${label.lowercase()}"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) accentColor else MutedSlate,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun RenderPipelineDrawer(
    visible: Boolean,
    settings: RenderSettings,
    onClose: () -> Unit,
    onSelectQuality: (QualityTier) -> Unit,
    onToggleInstancing: () -> Unit,
    onTogglePbr: () -> Unit,
    onToggleReflections: () -> Unit,
    onToggleBloom: () -> Unit,
    onToggleVolumetric: () -> Unit,
    onToggleGrading: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInHorizontally(initialOffsetX = { it / 2 }) + fadeIn(tween(220)),
        exit = slideOutHorizontally(targetOffsetX = { it / 2 }) + fadeOut(tween(180)),
        modifier = modifier,
    ) {
        Surface(
            color = ObsidianPanel.copy(alpha = 0.94f),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .widthIn(max = 316.dp)
                .border(1.dp, ElectricCyan.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                .padding(4.dp)
                .testTag("fx_pipeline_panel"),
        ) {
            Column(
                modifier = Modifier
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.fx_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = FrostWhite,
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("fx_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.fx_close),
                            tint = MutedSlate,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.fx_quality),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSlate,
                    modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
                )
                SegmentedPillRow(
                    options = listOf(
                        QualityTier.AUTO to stringResource(R.string.quality_auto),
                        QualityTier.SMOOTH to stringResource(R.string.quality_smooth),
                        QualityTier.ULTRA to stringResource(R.string.quality_ultra),
                    ),
                    selected = settings.qualityTier,
                    accentColor = HyperLime,
                    onSelect = onSelectQuality,
                    tagPrefix = "quality_pill_",
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                FxToggleRow(Icons.Rounded.GridView, stringResource(R.string.fx_instancing), settings.instancingHigh, onToggleInstancing, "fx_instancing_toggle")
                FxToggleRow(Icons.Rounded.Texture, stringResource(R.string.fx_pbr), settings.pbrEnabled, onTogglePbr, "fx_pbr_toggle")
                FxToggleRow(Icons.Rounded.Water, stringResource(R.string.fx_reflections), settings.planarReflections, onToggleReflections, "fx_reflections_toggle")
                FxToggleRow(Icons.Rounded.AutoAwesome, stringResource(R.string.fx_bloom), settings.bloomEnabled, onToggleBloom, "fx_bloom_toggle")
                FxToggleRow(Icons.Rounded.BlurOn, stringResource(R.string.fx_volumetric), settings.volumetricLight, onToggleVolumetric, "fx_volumetric_toggle")
                FxToggleRow(Icons.Rounded.ColorLens, stringResource(R.string.fx_grading), settings.colorGradingAndMotionBlur, onToggleGrading, "fx_grading_toggle")
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.pc_keys_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricCyan.copy(alpha = 0.78f),
                )
            }
        }
    }
}

@Composable
private fun FxToggleRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked) HyperLime else MutedSlate,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = if (checked) FrostWhite else MutedSlate,
                maxLines = 1,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF04070D),
                checkedTrackColor = HyperLime,
                uncheckedThumbColor = MutedSlate,
                uncheckedTrackColor = Color(0xFF141E2B),
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}
