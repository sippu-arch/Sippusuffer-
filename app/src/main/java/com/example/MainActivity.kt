package com.example

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.DriveMode
import com.example.engine.WorldBiome
import com.example.ui.BottomTelemetryDock
import com.example.ui.CyberViewport
import com.example.ui.MainViewModel
import com.example.ui.RenderPipelineDrawer
import com.example.ui.TopCinemaBar
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    private var orbitCallback: ((Float, Float) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
        )

        setContent {
            MyApplicationTheme {
                val settings by vm.settings.collectAsStateWithLifecycle()
                val telemetry by vm.telemetry.collectAsStateWithLifecycle()
                val hudVisible by vm.hudVisible.collectAsStateWithLifecycle()
                val fxPanelOpen by vm.fxPanelOpen.collectAsStateWithLifecycle()

                BackHandler(enabled = fxPanelOpen) {
                    vm.closeFxPanel()
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    CyberViewport(
                        settingsRef = vm.settingsSnapshot,
                        onTelemetry = vm::onTelemetry,
                        onRegisterOrbit = { cb -> orbitCallback = cb },
                        modifier = Modifier.fillMaxSize(),
                    )

                    TopCinemaBar(
                        isPlaying = settings.isPlaying,
                        musicEnabled = settings.musicEnabled,
                        hudVisible = hudVisible,
                        fxPanelOpen = fxPanelOpen,
                        telemetry = telemetry,
                        onToggleMusic = vm::toggleMusic,
                        onShare = ::shareApp,
                        onToggleFx = vm::toggleFxPanel,
                        onTogglePlay = vm::togglePlay,
                        onToggleHud = vm::toggleHud,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .windowInsetsPadding(
                                WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                                )
                            ),
                    )

                    RenderPipelineDrawer(
                        visible = hudVisible && fxPanelOpen,
                        settings = settings,
                        onClose = vm::closeFxPanel,
                        onSelectQuality = vm::setQualityTier,
                        onToggleInstancing = vm::toggleInstancing,
                        onTogglePbr = vm::togglePbr,
                        onToggleReflections = vm::togglePlanarReflections,
                        onToggleBloom = vm::toggleBloom,
                        onToggleVolumetric = vm::toggleVolumetric,
                        onToggleGrading = vm::toggleColorGrading,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(top = 66.dp, end = 14.dp),
                    )

                    AnimatedVisibility(
                        visible = hudVisible,
                        enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(tween(240)),
                        exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut(tween(180)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding(),
                    ) {
                        BottomTelemetryDock(
                            settings = settings,
                            telemetry = telemetry,
                            onSelectBiome = vm::setBiome,
                            onSelectCamera = vm::setCameraPreset,
                            onSelectDrive = vm::setDriveMode,
                            onBoostHeldChanged = vm::setBoostHeld,
                        )
                    }
                }
            }
        }
    }

    private fun shareApp() {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.app_name))
            putExtra(Intent.EXTRA_TEXT, getString(R.string.share_text))
        }
        startActivity(Intent.createChooser(sendIntent, getString(R.string.action_share)))
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP -> {
                    vm.setBoostHeld(true)
                    return true
                }
                KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> {
                    vm.setDriveMode(DriveMode.CRUISE)
                    return true
                }
                KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> {
                    orbitCallback?.invoke(0.11f, 0f)
                    return true
                }
                KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                    orbitCallback?.invoke(-0.11f, 0f)
                    return true
                }
                KeyEvent.KEYCODE_E -> {
                    vm.cycleBiome()
                    return true
                }
                KeyEvent.KEYCODE_C -> {
                    vm.cycleCamera()
                    return true
                }
                KeyEvent.KEYCODE_M -> {
                    vm.toggleMusic()
                    return true
                }
                KeyEvent.KEYCODE_H -> {
                    vm.toggleHud()
                    return true
                }
                KeyEvent.KEYCODE_SPACE -> {
                    vm.togglePlay()
                    return true
                }
                KeyEvent.KEYCODE_1 -> { vm.setBiome(WorldBiome.CITY); return true }
                KeyEvent.KEYCODE_2 -> { vm.setBiome(WorldBiome.MOUNTAIN); return true }
                KeyEvent.KEYCODE_3 -> { vm.setBiome(WorldBiome.JUNGLE); return true }
                KeyEvent.KEYCODE_4 -> { vm.setBiome(WorldBiome.DESERT); return true }
            }
        } else if (event.action == KeyEvent.ACTION_UP) {
            if (event.keyCode == KeyEvent.KEYCODE_W || event.keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                vm.setBoostHeld(false)
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }
}
