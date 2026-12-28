package com.example.ui

import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.engine.CyberCityRenderer
import com.example.engine.RenderSettings
import com.example.engine.SoundEngine
import com.example.engine.TelemetryState
import java.util.concurrent.atomic.AtomicReference

@Composable
fun CyberViewport(
    settingsRef: AtomicReference<RenderSettings>,
    onTelemetry: (TelemetryState) -> Unit,
    onRegisterOrbit: ((Float, Float) -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val soundEngine = remember { SoundEngine(settingsRef) }
    val renderer = remember {
        CyberCityRenderer(
            settingsRef = settingsRef,
            onTelemetry = onTelemetry,
            onSpeedAudio = { norm -> soundEngine.updateSpeed(norm) },
        )
    }

    DisposableEffect(renderer) {
        onRegisterOrbit { dyaw, dpitch -> renderer.addCameraDrag(dyaw, dpitch) }
        onDispose {}
    }

    val glSurfaceView = remember {
        var lastX = 0f
        var lastY = 0f
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(3)
            setEGLConfigChooser(8, 8, 8, 8, 24, 0)
            preserveEGLContextOnPause = true
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        lastX = event.x
                        lastY = event.y
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.x - lastX
                        val dy = event.y - lastY
                        lastX = event.x
                        lastY = event.y
                        renderer.addCameraDrag(-dx * 0.0042f, dy * 0.0028f)
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        view.performClick()
                        true
                    }
                    else -> false
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner, glSurfaceView, soundEngine) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    glSurfaceView.onResume()
                    soundEngine.start()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    soundEngine.stop()
                    glSurfaceView.onPause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            soundEngine.stop()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    AndroidView(
        factory = { glSurfaceView },
        modifier = modifier.testTag("gl_cyber_viewport"),
    )
}
