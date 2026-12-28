package com.example.engine

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.util.concurrent.atomic.AtomicReference
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class CyberCityRenderer(
    private val settingsRef: AtomicReference<RenderSettings>,
    private val onTelemetry: (TelemetryState) -> Unit,
    private val onSpeedAudio: (Float) -> Unit,
) : GLSurfaceView.Renderer {

    private var surfaceW = 1280
    private var surfaceH = 720

    private lateinit var skyProg: GlProgram
    private lateinit var carProg: GlProgram
    private lateinit var buildingProg: GlProgram
    private lateinit var instProg: GlProgram
    private lateinit var billboardProg: GlProgram
    private lateinit var volProg: GlProgram
    private lateinit var roadProg: GlProgram
    private lateinit var brightProg: GlProgram
    private lateinit var blurProg: GlProgram
    private lateinit var compositeProg: GlProgram

    private lateinit var textures: TextureSet

    private lateinit var car: HoverCarMeshes
    private lateinit var screenQuad: GpuMesh
    private lateinit var roadGrid: GpuMesh
    private lateinit var buildingMesh: GpuMesh
    private lateinit var billboardMesh: GpuMesh
    private lateinit var mountainMesh: GpuMesh
    private lateinit var treeMesh: GpuMesh
    private lateinit var mesaMesh: GpuMesh
    private lateinit var gantryMesh: GpuMesh
    private lateinit var gantryBarMesh: GpuMesh
    private lateinit var lampPoleMesh: GpuMesh
    private lateinit var lampHeadMesh: GpuMesh
    private lateinit var barrierMesh: GpuMesh
    private lateinit var barrierLightMesh: GpuMesh
    private lateinit var beaconMesh: GpuMesh
    private lateinit var trafficBodyMesh: GpuMesh
    private lateinit var trafficGlowMesh: GpuMesh
    private lateinit var exhaustRingMesh: GpuMesh
    private lateinit var volConeMesh: GpuMesh
    private lateinit var weatherMesh: GpuMesh

    private lateinit var instancer: CityInstancer

    private var sceneFbo: FboTarget? = null
    private var reflFbo: FboTarget? = null
    private var brightFbo: FboTarget? = null
    private var bloomTightA: FboTarget? = null
    private var bloomTightB: FboTarget? = null
    private var bloomWideA: FboTarget? = null
    private var bloomWideB: FboTarget? = null

    private val projMat = FloatArray(16)
    private val viewMat = FloatArray(16)
    private val vpMat = FloatArray(16)
    private val invVpMat = FloatArray(16)
    private val reflViewMat = FloatArray(16)
    private val reflVpMat = FloatArray(16)
    private val carModelMat = FloatArray(16)

    private var simTime = 0f
    private var lastNanos = 0L
    private var carZ = 0f
    private var speedKmh = 150f
    private var laneX = 0f
    private var smoothedYaw = 0f
    private var smoothedBank = 0f
    private var smoothedPitch = 0f
    private var camLagX = 0f
    private var camLagZ = 0f
    private var camDragYaw = 0f
    private var camDragPitch = 0f

    private var fpsAccumTime = 0f
    private var fpsFrames = 0
    private var lastFps = 60
    private var telemetryTimer = 0f

    // Dynamic auto-scaling keeps both phones and PCs buttery smooth
    private var autoSmoothActive = false

    @Volatile
    private var pendingDragYaw = 0f

    @Volatile
    private var pendingDragPitch = 0f

    fun addCameraDrag(deltaYawRad: Float, deltaPitchRad: Float) {
        pendingDragYaw += deltaYawRad
        pendingDragPitch += deltaPitchRad
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.01f, 0.02f, 0.04f, 1f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        skyProg = GlProgram(Shaders.SKY_VERT, Shaders.SKY_FRAG, "sky")
        carProg = GlProgram(Shaders.PBR_CAR_VERT, Shaders.PBR_CAR_FRAG, "pbr_car")
        buildingProg = GlProgram(Shaders.BUILDING_VERT, Shaders.BUILDING_FRAG, "buildings")
        instProg = GlProgram(Shaders.PBR_INST_VERT, Shaders.PBR_INST_FRAG, "instanced")
        billboardProg = GlProgram(Shaders.PBR_INST_VERT, Shaders.BILLBOARD_FRAG, "billboard")
        volProg = GlProgram(Shaders.PBR_INST_VERT, Shaders.VOLUMETRIC_FRAG, "volumetric")
        roadProg = GlProgram(Shaders.ROAD_VERT, Shaders.ROAD_FRAG, "road_mirror")
        brightProg = GlProgram(Shaders.FULLSCREEN_VERT, Shaders.BRIGHT_PASS_FRAG, "bright")
        blurProg = GlProgram(Shaders.FULLSCREEN_VERT, Shaders.BLUR_FRAG, "blur")
        compositeProg = GlProgram(Shaders.FULLSCREEN_VERT, Shaders.COMPOSITE_FRAG, "composite")

        textures = PbrTextures.createAll()

        car = MeshFactory.buildHoverCar()
        screenQuad = MeshFactory.buildScreenQuad()
        roadGrid = MeshFactory.buildRoadGridMesh(segmentsZ = 150)

        buildingMesh = MeshFactory.buildSkyscraperUnit()
        billboardMesh = MeshFactory.buildUnitQuad()
        mountainMesh = MeshFactory.buildMountainPeak()
        treeMesh = MeshFactory.buildJungleTree()
        mesaMesh = MeshFactory.buildDesertMesa()
        gantryMesh = MeshFactory.buildGantryArch()
        gantryBarMesh = MeshFactory.buildGantryGlowBar()
        lampPoleMesh = MeshFactory.buildStreetlightPole()
        lampHeadMesh = MeshFactory.buildStreetlightHead()
        barrierMesh = MeshFactory.buildUnitCube()
        barrierLightMesh = MeshFactory.buildUnitCube()
        beaconMesh = MeshFactory.buildUnitCube()
        trafficBodyMesh = MeshFactory.buildTrafficBody()
        trafficGlowMesh = MeshFactory.buildUnitCube()
        exhaustRingMesh = car.exhaustRing
        volConeMesh = MeshFactory.buildVolumetricCone()
        weatherMesh = MeshFactory.buildUnitCube()

        instancer = CityInstancer()
        buildingMesh.attachInstanceMatrixBuffer(instancer.buildings.vbo, 20)
        billboardMesh.attachInstanceMatrixBuffer(instancer.billboards.vbo, 20)
        mountainMesh.attachInstanceMatrixBuffer(instancer.mountains.vbo, 20)
        treeMesh.attachInstanceMatrixBuffer(instancer.trees.vbo, 20)
        mesaMesh.attachInstanceMatrixBuffer(instancer.mesas.vbo, 20)
        gantryMesh.attachInstanceMatrixBuffer(instancer.gantries.vbo, 20)
        gantryBarMesh.attachInstanceMatrixBuffer(instancer.gantryBars.vbo, 20)
        lampPoleMesh.attachInstanceMatrixBuffer(instancer.lampPoles.vbo, 20)
        lampHeadMesh.attachInstanceMatrixBuffer(instancer.lampHeads.vbo, 20)
        barrierMesh.attachInstanceMatrixBuffer(instancer.barriers.vbo, 20)
        barrierLightMesh.attachInstanceMatrixBuffer(instancer.barrierLights.vbo, 20)
        beaconMesh.attachInstanceMatrixBuffer(instancer.beacons.vbo, 20)
        trafficBodyMesh.attachInstanceMatrixBuffer(instancer.trafficBodies.vbo, 20)
        trafficGlowMesh.attachInstanceMatrixBuffer(instancer.trafficGlows.vbo, 20)
        exhaustRingMesh.attachInstanceMatrixBuffer(instancer.exhaustRings.vbo, 20)
        volConeMesh.attachInstanceMatrixBuffer(instancer.volCones.vbo, 20)
        weatherMesh.attachInstanceMatrixBuffer(instancer.weatherParticles.vbo, 20)

        lastNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        surfaceW = width.coerceAtLeast(64)
        surfaceH = height.coerceAtLeast(64)
        allocateFbos(surfaceW, surfaceH)
    }

    private fun allocateFbos(w: Int, h: Int) {
        sceneFbo?.release()
        reflFbo?.release()
        brightFbo?.release()
        bloomTightA?.release()
        bloomTightB?.release()
        bloomWideA?.release()
        bloomWideB?.release()

        sceneFbo = FboTarget.createSafe(w, h, preferHdr = true, withDepth = true)
        reflFbo = FboTarget.createSafe((w * 0.58f).toInt(), (h * 0.58f).toInt(), preferHdr = true, withDepth = true)
        val bw = (w / 2).coerceAtLeast(16)
        val bh = (h / 2).coerceAtLeast(16)
        brightFbo = FboTarget.createSafe(bw, bh, preferHdr = true, withDepth = false)
        bloomTightA = FboTarget.createSafe(bw, bh, preferHdr = true, withDepth = false)
        bloomTightB = FboTarget.createSafe(bw, bh, preferHdr = true, withDepth = false)
        val ww = (w / 4).coerceAtLeast(16)
        val wh = (h / 4).coerceAtLeast(16)
        bloomWideA = FboTarget.createSafe(ww, wh, preferHdr = true, withDepth = false)
        bloomWideB = FboTarget.createSafe(ww, wh, preferHdr = true, withDepth = false)
    }

    private fun biomeFogColors(biome: WorldBiome): FloatArray = when (biome) {
        WorldBiome.CITY -> floatArrayOf(0.02f, 0.24f, 0.36f, 0.34f, 0.13f, 0.04f)
        WorldBiome.MOUNTAIN -> floatArrayOf(0.10f, 0.26f, 0.44f, 0.22f, 0.46f, 0.68f)
        WorldBiome.JUNGLE -> floatArrayOf(0.05f, 0.24f, 0.14f, 0.36f, 0.30f, 0.08f)
        WorldBiome.DESERT -> floatArrayOf(0.58f, 0.24f, 0.08f, 0.92f, 0.44f, 0.14f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val rawDt = if (lastNanos == 0L) 0.016f else (now - lastNanos) * 1e-9f
        lastNanos = now
        val dt = rawDt.coerceIn(0.001f, 0.05f)

        val settings = settingsRef.get()
        if (settings.isPlaying) {
            stepSimulation(dt, settings)
        }

        if (pendingDragYaw != 0f || pendingDragPitch != 0f) {
            camDragYaw = GlMath.clamp(camDragYaw + pendingDragYaw, -1.25f, 1.25f)
            camDragPitch = GlMath.clamp(camDragPitch + pendingDragPitch, -0.22f, 0.55f)
            pendingDragYaw = 0f
            pendingDragPitch = 0f
        } else {
            camDragYaw *= 0.965f
            camDragPitch *= 0.965f
        }

        val speedNorm = GlMath.clamp((speedKmh - 150f) / 150f, 0f, 1f)
        onSpeedAudio(speedNorm)

        val effectiveHighDensity = when (settings.qualityTier) {
            QualityTier.SMOOTH -> false
            QualityTier.ULTRA -> settings.instancingHigh
            QualityTier.AUTO -> settings.instancingHigh && !autoSmoothActive
        }

        val roadX = TrackSpline.centerX(carZ)
        val roadYaw = TrackSpline.headingYawRad(carZ)
        val rx = TrackSpline.rightX(carZ)
        val rz = TrackSpline.rightZ(carZ)
        val carX = roadX + rx * laneX
        val carWorldZ = carZ + rz * laneX
        val carY = 0.62f + sin(simTime * 3.1f) * 0.075f + sin(simTime * 6.4f) * 0.025f + speedNorm * 0.14f

        GlMath.setTransform(carModelMat, carX, carY, carWorldZ, smoothedYaw, smoothedPitch, smoothedBank, 1f, 1f, 1f)

        instancer.update(
            biome = settings.biome,
            carZ = carZ,
            carX = carX,
            carY = carY,
            carYaw = smoothedYaw,
            carBank = smoothedBank,
            time = simTime,
            speedNorm = speedNorm,
            highDensity = effectiveHighDensity,
            volumetricEnabled = settings.volumetricLight,
        )

        val fov = GlMath.lerp(54f, 72f, speedNorm) + if (settings.cameraPreset == CameraPreset.MIRROR) 6f else 0f
        val aspect = surfaceW.toFloat() / surfaceH.toFloat()
        GlMath.setPerspective(projMat, fov, aspect, 0.35f, 650f)

        val cam = computeCamera(carX, carY, carWorldZ, roadYaw, speedNorm, settings.cameraPreset)
        val camPosX = cam[0]; val camPosY = cam[1]; val camPosZ = cam[2]
        val lookX = cam[3]; val lookY = cam[4]; val lookZ = cam[5]

        Matrix.setLookAtM(viewMat, 0, camPosX, camPosY, camPosZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMat, 0, projMat, 0, viewMat, 0)
        Matrix.invertM(invVpMat, 0, vpMat, 0)

        Matrix.setLookAtM(reflViewMat, 0, camPosX, -camPosY, camPosZ, lookX, -lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(reflVpMat, 0, projMat, 0, reflViewMat, 0)

        val sFbo = sceneFbo ?: return
        val rFbo = reflFbo ?: return
        val fog = biomeFogColors(settings.biome)
        val biomeIdx = settings.biome.ordinal.toFloat()

        // PASS 1: PLANAR REFLECTION FBO
        if (settings.planarReflections) {
            rFbo.bind()
            GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
            renderWorld(reflVpMat, camPosX, -camPosY, camPosZ, carX, carY, carWorldZ, -0.02f, true, speedNorm, biomeIdx, fog, settings)
        }

        // PASS 2: MAIN HDR SCENE FBO
        sFbo.bind()
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        renderWorld(vpMat, camPosX, camPosY, camPosZ, carX, carY, carWorldZ, -100f, false, speedNorm, biomeIdx, fog, settings)

        // PASS 3: MULTI-RADIUS EMISSIVE BLOOM
        val bFbo = brightFbo
        val tA = bloomTightA; val tB = bloomTightB
        val wA = bloomWideA; val wB = bloomWideB
        if (settings.bloomEnabled && bFbo != null && tA != null && tB != null && wA != null && wB != null) {
            GLES30.glDisable(GLES30.GL_DEPTH_TEST)
            bFbo.bind()
            brightProg.use()
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sFbo.colorTex)
            brightProg.setInt("uSceneTex", 0)
            screenQuad.draw()

            runBlurPass(bFbo.colorTex, tA, 1f / tA.width, 0f)
            runBlurPass(tA.colorTex, tB, 0f, 1f / tB.height)
            runBlurPass(tB.colorTex, wA, 1.8f / wA.width, 0f)
            runBlurPass(wA.colorTex, wB, 0f, 1.8f / wB.height)
            if (settings.qualityTier != QualityTier.SMOOTH && !autoSmoothActive) {
                runBlurPass(wB.colorTex, wA, 2.6f / wA.width, 0f)
                runBlurPass(wA.colorTex, wB, 0f, 2.6f / wB.height)
            }
            GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        }

        // PASS 4: COMPOSITE + MOTION BLUR + ACES COLOR GRADING
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, surfaceW, surfaceH)
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        compositeProg.use()

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sFbo.colorTex)
        compositeProg.setInt("uSceneTex", 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tB?.colorTex ?: sFbo.colorTex)
        compositeProg.setInt("uBloomTight", 1)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, wB?.colorTex ?: sFbo.colorTex)
        compositeProg.setInt("uBloomWide", 2)

        compositeProg.setFloat("uBloomEnabled", if (settings.bloomEnabled) 1f else 0f)
        compositeProg.setFloat("uGradingEnabled", if (settings.colorGradingAndMotionBlur) 1f else 0f)
        compositeProg.setFloat("uSpeedNorm", speedNorm)
        compositeProg.setFloat("uTime", simTime)
        compositeProg.setVec2("uTexelSize", 1f / surfaceW, 1f / surfaceH)
        screenQuad.draw()
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)

        fpsAccumTime += rawDt
        fpsFrames++
        if (fpsAccumTime >= 0.5f) {
            lastFps = (fpsFrames / fpsAccumTime).toInt().coerceIn(1, 120)
            fpsAccumTime = 0f
            fpsFrames = 0
            // Auto performance adaptation for smooth mobile & PC playback
            if (settings.qualityTier == QualityTier.AUTO) {
                if (lastFps < 34) autoSmoothActive = true
                else if (lastFps > 52) autoSmoothActive = false
            } else {
                autoSmoothActive = false
            }
        }
        telemetryTimer += rawDt
        if (telemetryTimer >= 0.065f) {
            telemetryTimer = 0f
            onTelemetry(
                TelemetryState(
                    speedKmh = speedKmh,
                    altitudeMeters = carY,
                    fovDegrees = fov,
                    bankDegrees = smoothedBank * (180f / PI.toFloat()),
                    instanceCount = instancer.totalInstances,
                    fps = lastFps,
                    normalizedSpeed = speedNorm,
                )
            )
        }
    }

    private fun stepSimulation(dt: Float, settings: RenderSettings) {
        simTime += dt
        val targetSpeed = when {
            settings.boostHeld || settings.driveMode == DriveMode.BOOST -> 300f
            settings.driveMode == DriveMode.CRUISE -> 150f
            else -> {
                val wave = 0.5f - 0.5f * cos(simTime * 0.44f)
                150f + 150f * GlMath.smoothstep(0.06f, 0.92f, wave)
            }
        }
        val accelRate = if (settings.boostHeld || settings.driveMode == DriveMode.BOOST) 2.2f else 1.45f
        speedKmh = GlMath.lerp(speedKmh, targetSpeed, GlMath.clamp(dt * accelRate, 0f, 1f))
        val metersPerSec = (speedKmh / 3.6f) * 1.18f
        carZ -= metersPerSec * dt

        val targetLane = sin(simTime * 0.48f) * 3.2f + sin(simTime * 0.91f + 0.7f) * 1.15f
        val prevLane = laneX
        laneX = GlMath.lerp(laneX, targetLane, dt * 1.8f)
        val lateralVel = (laneX - prevLane) / dt.coerceAtLeast(0.001f)

        val roadYaw = TrackSpline.headingYawRad(carZ)
        val curv = TrackSpline.curvature(carZ)
        smoothedYaw = GlMath.lerp(smoothedYaw, roadYaw - lateralVel * 0.018f, dt * 6.5f)
        val targetBank = GlMath.clamp(curv * 440f + lateralVel * 0.042f, -0.34f, 0.34f)
        smoothedBank = GlMath.lerp(smoothedBank, targetBank, dt * 5.2f)
        val targetPitch = GlMath.clamp((targetSpeed - speedKmh) * 0.00055f + 0.018f, -0.02f, 0.065f)
        smoothedPitch = GlMath.lerp(smoothedPitch, targetPitch, dt * 4.0f)
    }

    private fun computeCamera(
        carX: Float,
        carY: Float,
        carWorldZ: Float,
        roadYaw: Float,
        speedNorm: Float,
        preset: CameraPreset,
    ): FloatArray {
        val baseDist: Float
        val baseHeight: Float
        val autoOrbit: Float
        val lookAheadDist: Float
        val lookUpOffset: Float

        when (preset) {
            CameraPreset.CHASE -> {
                baseDist = GlMath.lerp(7.2f, 8.6f, speedNorm)
                baseHeight = GlMath.lerp(2.35f, 1.92f, speedNorm)
                autoOrbit = sin(simTime * 0.36f) * 0.14f
                lookAheadDist = 14f
                lookUpOffset = 0.85f
            }
            CameraPreset.MIRROR -> {
                baseDist = GlMath.lerp(6.4f, 7.6f, speedNorm)
                baseHeight = 1.18f
                autoOrbit = sin(simTime * 0.45f) * 0.22f
                lookAheadDist = 16f
                lookUpOffset = 0.65f
            }
            CameraPreset.SWEEP -> {
                baseDist = 8.4f
                baseHeight = 2.65f
                autoOrbit = sin(simTime * 0.42f) * 0.92f
                lookAheadDist = 6f
                lookUpOffset = 0.72f
            }
        }

        val totalOrbit = autoOrbit + camDragYaw
        val elevOffset = camDragPitch * 4.5f
        val (ox, oz) = GlMath.rotateY(0f, baseDist, roadYaw + totalOrbit)
        val vib = if (speedNorm > 0.6f) (speedNorm - 0.6f) * 0.045f else 0f
        val sx = sin(simTime * 43f) * vib
        val sy = cos(simTime * 51f) * vib

        val targetCamX = carX + ox + sx
        val targetCamZ = carWorldZ + oz
        camLagX = if (camLagZ == 0f || kotlin.math.abs(camLagZ - targetCamZ) > 35f) targetCamX else GlMath.lerp(camLagX, targetCamX, 0.22f)
        camLagZ = targetCamZ

        val (lx, lz) = GlMath.rotateY(0f, -lookAheadDist, roadYaw)
        return floatArrayOf(camLagX, (baseHeight + elevOffset + sy).coerceAtLeast(0.55f), camLagZ, carX + lx, carY + lookUpOffset, carWorldZ + lz)
    }

    private fun renderWorld(
        vp: FloatArray,
        camX: Float,
        camY: Float,
        camZ: Float,
        carX: Float,
        carY: Float,
        carZ: Float,
        clipY: Float,
        isReflectionPass: Boolean,
        speedNorm: Float,
        biomeIdx: Float,
        fog: FloatArray,
        settings: RenderSettings,
    ) {
        val volFlag = if (settings.volumetricLight) 1f else 0f
        val pbrFlag = if (settings.pbrEnabled) 1f else 0f

        // 1) Sky Dome
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        skyProg.use()
        if (isReflectionPass) {
            val invRefl = FloatArray(16)
            Matrix.invertM(invRefl, 0, vp, 0)
            skyProg.setMat4("uInvVP", invRefl)
        } else {
            skyProg.setMat4("uInvVP", invVpMat)
        }
        skyProg.setFloat("uTime", simTime)
        skyProg.setFloat("uVolumetric", volFlag)
        skyProg.setFloat("uBiome", biomeIdx)
        screenQuad.draw()
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)

        // 2) Curved Reflective Highway
        if (!isReflectionPass) {
            roadProg.use()
            roadProg.setMat4("uVP", vp)
            roadProg.setMat4("uReflVP", reflVpMat)
            roadProg.setFloat("uCarZ", carZ)
            roadProg.setFloat("uBackOffset", 34f)
            roadProg.setFloat("uAheadDist", 460f)
            roadProg.setVec3("uCamPos", camX, camY, camZ)
            roadProg.setVec3("uCarPos", carX, carY, carZ)
            roadProg.setFloat("uCarYaw", smoothedYaw)
            roadProg.setFloat("uSpeedNorm", speedNorm)
            roadProg.setFloat("uTime", simTime)
            roadProg.setFloat("uPlanarEnabled", if (settings.planarReflections) 1f else 0f)
            roadProg.setFloat("uPbrEnabled", pbrFlag)
            roadProg.setFloat("uVolumetric", volFlag)
            roadProg.setFloat("uBiome", biomeIdx)
            roadProg.setVec3("uFogA", fog[0], fog[1], fog[2])
            roadProg.setVec3("uFogB", fog[3], fog[4], fog[5])

            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.roadAlbedoWet)
            roadProg.setInt("uRoadTex", 0)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.roadNormal)
            roadProg.setInt("uRoadNormal", 1)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, reflFbo?.colorTex ?: textures.roadAlbedoWet)
            roadProg.setInt("uReflTex", 2)

            GLES30.glDisable(GLES30.GL_CULL_FACE)
            roadGrid.draw()
            GLES30.glEnable(GLES30.GL_CULL_FACE)
        }

        // 3) Biome-specific scenery (City Skyscrapers / Pahad Peaks / Jangal Trees / Ret Mesas)
        if (settings.biome == WorldBiome.CITY) {
            buildingProg.use()
            buildingProg.setMat4("uVP", vp)
            buildingProg.setVec3("uCamPos", camX, camY, camZ)
            buildingProg.setFloat("uClipY", clipY)
            buildingProg.setFloat("uTime", simTime)
            buildingProg.setFloat("uVolumetric", volFlag)
            buildingProg.setFloat("uPbrEnabled", pbrFlag)
            buildingProg.setVec3("uFogA", fog[0], fog[1], fog[2])
            buildingProg.setVec3("uFogB", fog[3], fog[4], fog[5])
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.buildingFacade)
            buildingProg.setInt("uFacadeTex", 0)
            GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.buildingEmissive)
            buildingProg.setInt("uEmissiveTex", 1)
            buildingMesh.drawInstanced(instancer.buildings.count)

            billboardProg.use()
            billboardProg.setMat4("uVP", vp)
            billboardProg.setVec3("uCamPos", camX, camY, camZ)
            billboardProg.setFloat("uClipY", clipY)
            billboardProg.setFloat("uTime", simTime)
            billboardProg.setFloat("uVolumetric", volFlag)
            billboardProg.setVec3("uFogA", fog[0], fog[1], fog[2])
            billboardProg.setVec3("uFogB", fog[3], fog[4], fog[5])
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.billboardAtlas)
            billboardProg.setInt("uAtlas", 0)
            billboardMesh.drawInstanced(instancer.billboards.count)
        }

        // 4) Instanced PBR infrastructure + Biome Terrain Meshes
        instProg.use()
        instProg.setMat4("uVP", vp)
        instProg.setVec3("uCamPos", camX, camY, camZ)
        instProg.setFloat("uClipY", clipY)
        instProg.setFloat("uTime", simTime)
        instProg.setFloat("uVolumetric", volFlag)
        instProg.setFloat("uPbrEnabled", pbrFlag)
        instProg.setFloat("uIsEmissive", 0f)
        instProg.setFloat("uBiome", biomeIdx)
        instProg.setVec3("uFogA", fog[0], fog[1], fog[2])
        instProg.setVec3("uFogB", fog[3], fog[4], fog[5])

        when (settings.biome) {
            WorldBiome.MOUNTAIN -> mountainMesh.drawInstanced(instancer.mountains.count)
            WorldBiome.JUNGLE -> treeMesh.drawInstanced(instancer.trees.count)
            WorldBiome.DESERT -> mesaMesh.drawInstanced(instancer.mesas.count)
            WorldBiome.CITY -> Unit
        }
        gantryMesh.drawInstanced(instancer.gantries.count)
        lampPoleMesh.drawInstanced(instancer.lampPoles.count)
        barrierMesh.drawInstanced(instancer.barriers.count)
        trafficBodyMesh.drawInstanced(instancer.trafficBodies.count)

        // 5) High-luminance emissives
        instProg.setFloat("uIsEmissive", 1f)
        gantryBarMesh.drawInstanced(instancer.gantryBars.count)
        lampHeadMesh.drawInstanced(instancer.lampHeads.count)
        barrierLightMesh.drawInstanced(instancer.barrierLights.count)
        trafficGlowMesh.drawInstanced(instancer.trafficGlows.count)
        beaconMesh.drawInstanced(instancer.beacons.count)

        // 6) Hero Lime-Green Hover Sports Car
        renderHeroCar(vp, camX, camY, camZ, carX, carY, carZ, clipY, speedNorm, fog, settings)

        // 7) Additive Exhaust Rings, Volumetric Shafts & Weather Particles
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE)
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)

        instProg.use()
        instProg.setMat4("uVP", vp)
        instProg.setVec3("uCamPos", camX, camY, camZ)
        instProg.setFloat("uClipY", clipY)
        instProg.setFloat("uTime", simTime)
        instProg.setFloat("uVolumetric", volFlag)
        instProg.setFloat("uIsEmissive", 1f)
        instProg.setVec3("uFogA", fog[0], fog[1], fog[2])
        instProg.setVec3("uFogB", fog[3], fog[4], fog[5])
        exhaustRingMesh.drawInstanced(instancer.exhaustRings.count)

        if (!isReflectionPass) {
            if (settings.volumetricLight) {
                volProg.use()
                volProg.setMat4("uVP", vp)
                volProg.setVec3("uCamPos", camX, camY, camZ)
                volProg.setFloat("uClipY", clipY)
                volProg.setFloat("uTime", simTime)
                volConeMesh.drawInstanced(instancer.volCones.count)
            }
            instProg.use()
            instProg.setFloat("uIsEmissive", 1f)
            weatherMesh.drawInstanced(instancer.weatherParticles.count)
        }

        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun renderHeroCar(
        vp: FloatArray,
        camX: Float,
        camY: Float,
        camZ: Float,
        carX: Float,
        carY: Float,
        carZ: Float,
        clipY: Float,
        speedNorm: Float,
        fog: FloatArray,
        settings: RenderSettings,
    ) {
        carProg.use()
        carProg.setMat4("uVP", vp)
        carProg.setMat4("uModel", carModelMat)
        carProg.setVec3("uCamPos", camX, camY, camZ)
        carProg.setVec3("uCarPos", carX, carY, carZ)
        carProg.setFloat("uPbrEnabled", if (settings.pbrEnabled) 1f else 0f)
        carProg.setFloat("uVolumetric", if (settings.volumetricLight) 1f else 0f)
        carProg.setFloat("uTime", simTime)
        carProg.setFloat("uClipY", clipY)
        carProg.setVec3("uKeyLightDir", -0.35f, 0.88f, -0.30f)
        carProg.setVec3("uFogA", fog[0], fog[1], fog[2])
        carProg.setVec3("uFogB", fog[3], fog[4], fog[5])

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures.carbonWeave)
        carProg.setInt("uAlbedoTex", 0)

        carProg.setVec3("uBaseColor", 0.34f, 0.96f, 0.08f)
        carProg.setFloat("uMetallic", 0.62f)
        carProg.setFloat("uRoughness", 0.22f)
        carProg.setFloat("uClearcoat", 1.0f)
        carProg.setFloat("uEmissive", 0f)
        carProg.setFloat("uUseTex", 0f)
        car.body.draw()

        carProg.setVec3("uBaseColor", 0.14f, 0.16f, 0.19f)
        carProg.setFloat("uMetallic", 0.28f)
        carProg.setFloat("uRoughness", 0.32f)
        carProg.setFloat("uClearcoat", 0.65f)
        carProg.setFloat("uUseTex", 1f)
        car.carbon.draw()

        carProg.setVec3("uBaseColor", 0.02f, 0.05f, 0.09f)
        carProg.setFloat("uMetallic", 0.15f)
        carProg.setFloat("uRoughness", 0.05f)
        carProg.setFloat("uClearcoat", 1.0f)
        carProg.setFloat("uUseTex", 0f)
        car.glass.draw()

        carProg.setVec3("uBaseColor", 0.42f, 0.48f, 0.56f)
        carProg.setFloat("uMetallic", 0.92f)
        carProg.setFloat("uRoughness", 0.28f)
        carProg.setFloat("uClearcoat", 0.25f)
        car.metal.draw()

        val cyanPower = 3.2f + speedNorm * 2.2f + sin(simTime * 18f) * 0.25f
        carProg.setVec3("uBaseColor", 0.05f, 0.95f, 1.0f)
        carProg.setFloat("uEmissive", cyanPower)
        car.cyanEmissive.draw()

        carProg.setVec3("uBaseColor", 1.0f, 0.08f, 0.18f)
        carProg.setFloat("uEmissive", 3.6f + speedNorm * 0.8f)
        car.redEmissive.draw()
    }

    private fun runBlurPass(srcTex: Int, dst: FboTarget, dx: Float, dy: Float) {
        dst.bind()
        blurProg.use()
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, srcTex)
        blurProg.setInt("uTex", 0)
        blurProg.setVec2("uDir", dx, dy)
        screenQuad.draw()
    }
}
