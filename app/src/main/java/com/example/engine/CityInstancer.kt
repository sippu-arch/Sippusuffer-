package com.example.engine

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/**
 * Reusable dynamic GPU instancing buffer (20 floats per instance: 16 for mat4 + 4 for color/params).
 * Zero per-frame heap allocations!
 */
class InstanceBuffer(val maxInstances: Int) {
    val floatsPerInstance = 20
    val data = FloatArray(maxInstances * floatsPerInstance)
    private val byteBuf: FloatBuffer = ByteBuffer
        .allocateDirect(data.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
    val vbo: Int
    var count: Int = 0
        private set

    init {
        val ids = IntArray(1)
        GLES30.glGenBuffers(1, ids, 0)
        vbo = ids[0]
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, null, GLES30.GL_STREAM_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    fun reset() {
        count = 0
    }

    fun push(mat: FloatArray, r: Float, g: Float, b: Float, a: Float) {
        if (count >= maxInstances) return
        val base = count * floatsPerInstance
        System.arraycopy(mat, 0, data, base, 16)
        data[base + 16] = r
        data[base + 17] = g
        data[base + 18] = b
        data[base + 19] = a
        count++
    }

    fun upload() {
        if (count == 0) return
        byteBuf.position(0)
        byteBuf.put(data, 0, count * floatsPerInstance)
        byteBuf.position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, count * floatsPerInstance * 4, byteBuf)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }
}

/**
 * Generates thousands of procedurally instanced objects continuously along TrackSpline for all
 * 4 biomes: Cyber City, Pahad (Alpine Mountains), Jangal (Misty Rainforest), and Ret (Golden Desert).
 */
class CityInstancer {
    val buildings = InstanceBuffer(420)
    val billboards = InstanceBuffer(120)
    val mountains = InstanceBuffer(260)
    val trees = InstanceBuffer(360)
    val mesas = InstanceBuffer(260)
    val gantries = InstanceBuffer(28)
    val gantryBars = InstanceBuffer(28)
    val lampPoles = InstanceBuffer(120)
    val lampHeads = InstanceBuffer(120)
    val barriers = InstanceBuffer(360)
    val barrierLights = InstanceBuffer(360)
    val trafficBodies = InstanceBuffer(64)
    val trafficGlows = InstanceBuffer(160)
    val exhaustRings = InstanceBuffer(20)
    val volCones = InstanceBuffer(140)
    val weatherParticles = InstanceBuffer(360) // rain / snow / fireflies / sand dust
    val beacons = InstanceBuffer(240)

    private val tmpMat = FloatArray(16)

    var totalInstances: Int = 0
        private set

    fun update(
        biome: WorldBiome,
        carZ: Float,
        carX: Float,
        carY: Float,
        carYaw: Float,
        carBank: Float,
        time: Float,
        speedNorm: Float,
        highDensity: Boolean,
        volumetricEnabled: Boolean,
    ) {
        buildings.reset()
        billboards.reset()
        mountains.reset()
        trees.reset()
        mesas.reset()
        gantries.reset()
        gantryBars.reset()
        lampPoles.reset()
        lampHeads.reset()
        barriers.reset()
        barrierLights.reset()
        trafficBodies.reset()
        trafficGlows.reset()
        exhaustRings.reset()
        volCones.reset()
        weatherParticles.reset()
        beacons.reset()

        val minZ = carZ - 460f
        val maxZ = carZ + 38f

        when (biome) {
            WorldBiome.CITY -> populateCity(minZ, maxZ, highDensity)
            WorldBiome.MOUNTAIN -> populateMountains(minZ, maxZ, highDensity)
            WorldBiome.JUNGLE -> populateJungle(minZ, maxZ, highDensity)
            WorldBiome.DESERT -> populateDesert(minZ, maxZ, highDensity)
        }

        // Highway Gantry / Pass Arches (biome-themed color & glow!)
        val gStep = 64f
        val gStart = floor(minZ / gStep).toInt()
        val gEnd = floor(maxZ / gStep).toInt()
        for (i in gStart..gEnd) {
            val z = i * gStep
            val cx = TrackSpline.centerX(z)
            val yaw = TrackSpline.headingYawRad(z)
            GlMath.setTransform(tmpMat, cx, 0f, z, yaw, 0f, 0f, 1f, 1f, 1f)
            when (biome) {
                WorldBiome.CITY -> gantries.push(tmpMat, 0.16f, 0.20f, 0.27f, 0.2f)
                WorldBiome.MOUNTAIN -> gantries.push(tmpMat, 0.28f, 0.34f, 0.44f, 0.1f)
                WorldBiome.JUNGLE -> gantries.push(tmpMat, 0.16f, 0.24f, 0.15f, 0.1f)
                WorldBiome.DESERT -> gantries.push(tmpMat, 0.48f, 0.28f, 0.16f, 0.1f)
            }
            val alt = (i and 1) == 0
            val (gr, gg, gb) = when (biome) {
                WorldBiome.CITY -> if (alt) Triple(0.08f, 0.96f, 1.0f) else Triple(1.0f, 0.48f, 0.12f)
                WorldBiome.MOUNTAIN -> if (alt) Triple(0.32f, 0.85f, 1.0f) else Triple(0.82f, 0.94f, 1.0f)
                WorldBiome.JUNGLE -> if (alt) Triple(0.28f, 1.0f, 0.46f) else Triple(0.95f, 0.82f, 0.22f)
                WorldBiome.DESERT -> if (alt) Triple(1.0f, 0.56f, 0.14f) else Triple(1.0f, 0.82f, 0.34f)
            }
            gantryBars.push(tmpMat, gr, gg, gb, 1.3f)
            if (volumetricEnabled && highDensity) {
                GlMath.setTransform(tmpMat, cx, 0.2f, z, yaw, 0f, 0f, 11.5f, 12.2f, 3.2f)
                volCones.push(tmpMat, gr, gg, gb, if (biome == WorldBiome.JUNGLE) 0.095f else 0.072f)
            }
        }

        // Sleek roadside guide lamps & volumetric downward shafts
        val lStep = if (highDensity) 20f else 32f
        val lStart = floor(minZ / lStep).toInt()
        val lEnd = floor(maxZ / lStep).toInt()
        for (i in lStart..lEnd) {
            val z = i * lStep
            val cx = TrackSpline.centerX(z)
            val yaw = TrackSpline.headingYawRad(z)
            val rx = TrackSpline.rightX(z)
            val rz = TrackSpline.rightZ(z)
            for (side in -1..1 step 2) {
                val dist = TrackSpline.ROAD_HALF_WIDTH + 0.8f
                val px = cx + rx * side * dist
                val pz = z + rz * side * dist
                val poleYaw = if (side < 0) yaw else yaw + PI.toFloat()
                GlMath.setTransform(tmpMat, px, 0f, pz, poleYaw, 0f, 0f, 1f, 1f, 1f)
                lampPoles.push(tmpMat, 0.20f, 0.25f, 0.34f, 0.1f)
                val (lr, lg, lb) = when (biome) {
                    WorldBiome.CITY -> if (side > 0) Triple(1.0f, 0.52f, 0.14f) else Triple(0.10f, 0.94f, 1.0f)
                    WorldBiome.MOUNTAIN -> Triple(0.45f, 0.86f, 1.0f)
                    WorldBiome.JUNGLE -> if (side > 0) Triple(0.95f, 0.85f, 0.26f) else Triple(0.28f, 1.0f, 0.45f)
                    WorldBiome.DESERT -> Triple(1.0f, 0.62f, 0.18f)
                }
                lampHeads.push(tmpMat, lr, lg, lb, 1.45f)
                if (volumetricEnabled && z > carZ - 260f) {
                    val lampX = px - rx * side * 2.5f
                    val lampZ = pz - rz * side * 2.5f
                    GlMath.setTransform(tmpMat, lampX, 0f, lampZ, yaw, 0f, 0f, 4.5f, 9.0f, 4.5f)
                    volCones.push(tmpMat, lr, lg, lb, 0.082f)
                }
            }
        }

        // Segmented highway barriers + glowing hazard strips
        val brStep = if (highDensity) 5.5f else 9.0f
        val brStart = floor((carZ - 280f) / brStep).toInt()
        val brEnd = floor((carZ + 32f) / brStep).toInt()
        for (i in brStart..brEnd) {
            val z = i * brStep
            val cx = TrackSpline.centerX(z)
            val yaw = TrackSpline.headingYawRad(z)
            val rx = TrackSpline.rightX(z)
            val rz = TrackSpline.rightZ(z)
            for (side in -1..1 step 2) {
                val dist = TrackSpline.ROAD_HALF_WIDTH + 0.3f
                val bx = cx + rx * side * dist
                val bz = z + rz * side * dist
                GlMath.setTransform(tmpMat, bx, 0.55f, bz, yaw, 0f, 0f, 0.72f, 1.1f, brStep * 0.86f)
                val shade = if (biome == WorldBiome.DESERT) Triple(0.45f, 0.26f, 0.14f) else Triple(0.16f, 0.20f, 0.26f)
                barriers.push(tmpMat, shade.first, shade.second, shade.third, 0.1f)
                val pulse = 0.75f + 0.25f * sin(time * 6f - z * 0.12f)
                GlMath.setTransform(tmpMat, bx - rx * side * 0.39f, 0.86f, bz - rz * side * 0.39f, yaw, 0f, 0f, 0.09f, 0.14f, brStep * 0.65f)
                val (brR, brG, brB) = when (biome) {
                    WorldBiome.CITY -> if (side < 0) Triple(0.08f, 0.92f, 1.0f) else Triple(1.0f, 0.46f, 0.12f)
                    WorldBiome.MOUNTAIN -> Triple(0.42f, 0.88f, 1.0f)
                    WorldBiome.JUNGLE -> Triple(0.32f, 1.0f, 0.40f)
                    WorldBiome.DESERT -> Triple(1.0f, 0.56f, 0.14f)
                }
                barrierLights.push(tmpMat, brR, brG, brB, 0.85f * pulse)
            }
        }

        // Hover traffic sedans along adjacent lanes
        val lanes = floatArrayOf(-9.6f, -6.2f, 6.2f, 9.6f)
        val trafficCount = when {
            biome == WorldBiome.CITY && highDensity -> 26
            biome == WorldBiome.CITY -> 14
            highDensity -> 12
            else -> 8
        }
        val loopSpan = 440f
        for (i in 0 until trafficCount) {
            val laneOffset = lanes[i % lanes.size]
            val oncoming = laneOffset < -4f && (i % 3 == 0)
            val speed = if (oncoming) -26f - (i % 5) * 4f else 22f + (i % 7) * 5.2f
            var relZ = ((i * 37.3f - (carZ + time * speed)) % loopSpan + loopSpan) % loopSpan
            relZ -= 400f
            val tz = carZ + relZ
            val cx = TrackSpline.centerX(tz)
            val yaw = TrackSpline.headingYawRad(tz) + (if (oncoming) PI.toFloat() else 0f)
            val rx = TrackSpline.rightX(tz)
            val rz = TrackSpline.rightZ(tz)
            val tx = cx + rx * laneOffset
            val tzWorld = tz + rz * laneOffset
            val ty = 0.45f + sin(time * 2.8f + i * 1.7f) * 0.12f

            GlMath.setTransform(tmpMat, tx, ty, tzWorld, yaw, 0f, 0f, 1f, 1f, 1f)
            val shade = 0.12f + GlMath.hash(i * 19) * 0.18f
            trafficBodies.push(tmpMat, shade * 0.8f, shade * 0.95f, shade * 1.25f, 0.1f)

            val (fx, fz) = GlMath.rotateY(0f, 2.22f, yaw)
            GlMath.setTransform(tmpMat, tx + fx, ty + 0.56f, tzWorld + fz, yaw, 0f, 0f, 1.56f, 0.11f, 0.12f)
            if (oncoming) trafficGlows.push(tmpMat, 0.65f, 0.96f, 1.0f, 1.4f)
            else trafficGlows.push(tmpMat, 1.0f, 0.10f, 0.18f, 1.5f)
            GlMath.setTransform(tmpMat, tx, ty - 0.08f, tzWorld, yaw, 0f, 0f, 1.5f, 0.06f, 3.6f)
            trafficGlows.push(tmpMat, 0.08f, 0.72f, 0.95f, 0.65f)
        }

        // Expanding glowing cyan exhaust shock rings streaming behind the car
        val ringCount = 6
        for (i in 0 until ringCount) {
            val cycle = ((time * (4.2f + speedNorm * 4.5f) + i.toFloat() / ringCount) % 1f)
            val distBack = 2.68f + cycle * (3.6f + speedNorm * 3.8f)
            val scale = 0.82f + cycle * (0.55f + speedNorm * 0.55f)
            val fade = (1f - cycle) * (0.85f + speedNorm * 0.75f)
            for (side in -1..1 step 2) {
                val (wx, wz) = GlMath.rotateY(side * 0.58f, distBack, carYaw)
                GlMath.setTransform(tmpMat, carX + wx, carY + 0.42f, carZ + wz, carYaw, 0f, carBank, scale, scale, 0.65f)
                exhaustRings.push(tmpMat, 0.05f, 0.95f, 1.0f, fade * 1.4f)
            }
        }

        // Biome Weather Particles: Rain (City), Snow (Pahad), Fireflies (Jangal), Sand Dust (Ret)
        val pCount = if (highDensity) 240 else 110
        for (i in 0 until pCount) {
            val s = i * 31 + 17
            val rxOff = (GlMath.hash(s) - 0.5f) * 38f
            val ryOff = GlMath.hash(s + 3) * 18f
            val speedP = when (biome) {
                WorldBiome.CITY -> 38f + GlMath.hash(s + 9) * 32f
                WorldBiome.MOUNTAIN -> 18f + GlMath.hash(s + 9) * 14f
                WorldBiome.JUNGLE -> 8f + GlMath.hash(s + 9) * 10f
                WorldBiome.DESERT -> 28f + GlMath.hash(s + 9) * 24f
            }
            val rzOff = -((GlMath.hash(s + 5) * 48f + time * speedP) % 48f) + 6f
            val (wx, wz) = GlMath.rotateY(rxOff, rzOff, carYaw)
            when (biome) {
                WorldBiome.CITY -> {
                    val fallY = ((ryOff - time * 19f) % 18f + 18f) % 18f
                    GlMath.setTransform(tmpMat, carX + wx, fallY, carZ + wz, carYaw, 0.08f, -0.04f, 0.025f, 0.025f, 1.6f + speedNorm * 3.6f)
                    weatherParticles.push(tmpMat, 0.42f, 0.86f, 1.0f, 0.24f + speedNorm * 0.14f)
                }
                WorldBiome.MOUNTAIN -> {
                    val driftX = sin(time * 1.8f + i) * 1.5f
                    val fallY = ((ryOff - time * 6.5f) % 18f + 18f) % 18f
                    GlMath.setTransform(tmpMat, carX + wx + driftX, fallY, carZ + wz, carYaw, 0f, 0f, 0.11f, 0.11f, 0.11f)
                    weatherParticles.push(tmpMat, 0.88f, 0.95f, 1.0f, 0.55f)
                }
                WorldBiome.JUNGLE -> {
                    val floatY = 1.2f + (ryOff % 10f) + sin(time * 2.2f + i * 1.3f) * 0.8f
                    val pulse = 0.45f + 0.55f * sin(time * 4.5f + i * 2.1f)
                    GlMath.setTransform(tmpMat, carX + wx, floatY, carZ + wz, carYaw, 0f, 0f, 0.10f, 0.10f, 0.10f)
                    weatherParticles.push(tmpMat, 0.62f, 1.0f, 0.24f, 0.85f * pulse)
                }
                WorldBiome.DESERT -> {
                    val lowY = (ryOff % 6.5f) + 0.2f
                    GlMath.setTransform(tmpMat, carX + wx, lowY, carZ + wz, carYaw, 0.02f, 0.1f, 0.08f, 0.03f, 2.2f + speedNorm * 2.8f)
                    weatherParticles.push(tmpMat, 1.0f, 0.68f, 0.28f, 0.26f)
                }
            }
        }

        // Upload all active instance buffers
        buildings.upload()
        billboards.upload()
        mountains.upload()
        trees.upload()
        mesas.upload()
        gantries.upload()
        gantryBars.upload()
        lampPoles.upload()
        lampHeads.upload()
        barriers.upload()
        barrierLights.upload()
        trafficBodies.upload()
        trafficGlows.upload()
        exhaustRings.upload()
        volCones.upload()
        weatherParticles.upload()
        beacons.upload()

        totalInstances = buildings.count + billboards.count + mountains.count + trees.count + mesas.count +
            gantries.count + gantryBars.count + lampPoles.count + lampHeads.count + barriers.count +
            barrierLights.count + trafficBodies.count + trafficGlows.count + exhaustRings.count +
            volCones.count + weatherParticles.count + beacons.count
    }

    private fun populateCity(minZ: Float, maxZ: Float, highDensity: Boolean) {
        val bStep = if (highDensity) 18f else 28f
        val startCell = floor(minZ / bStep).toInt()
        val endCell = floor(maxZ / bStep).toInt()
        for (cell in startCell..endCell) {
            val z = cell * bStep
            val cx = TrackSpline.centerX(z)
            val yaw = TrackSpline.headingYawRad(z)
            val rx = TrackSpline.rightX(z)
            val rz = TrackSpline.rightZ(z)
            for (side in -1..1 step 2) {
                val maxLayers = if (highDensity) 3 else 2
                for (layer in 0 until maxLayers) {
                    val seed = cell * 97 + (if (side > 0) 31 else 13) + layer * 211
                    val r1 = GlMath.hash(seed)
                    val r2 = GlMath.hash(seed + 7)
                    val r3 = GlMath.hash(seed + 19)
                    val r4 = GlMath.hash(seed + 41)

                    val width = 14f + r1 * (12f + layer * 8f)
                    val depth = 13f + r2 * (11f + layer * 6f)
                    val height = 42f + r3 * (68f + layer * 48f) + if (r4 > 0.85f) 45f else 0f
                    val distOut = TrackSpline.ROAD_HALF_WIDTH + 10.5f + layer * 26f + width * 0.5f + r1 * 8f
                    val bz = z + rz * side * distOut + (r2 - 0.5f) * 4f
                    val bx = cx + rx * side * distOut

                    GlMath.setTransform(tmpMat, bx, 0f, bz, yaw, 0f, 0f, width, height, depth)
                    buildings.push(tmpMat, 0.25f + r1 * 0.45f, 0.35f + r2 * 0.45f, 0.52f + r3 * 0.45f, 0.35f + r4 * 0.85f)

                    if (layer == 0 && r4 > 0.45f) {
                        GlMath.setTransform(tmpMat, bx, height + 8f, bz, yaw, 0f, 0f, 0.7f, 16f, 0.7f)
                        val isCyan = r3 > 0.5f
                        beacons.push(tmpMat, if (isCyan) 0.1f else 1.0f, if (isCyan) 0.9f else 0.18f, if (isCyan) 1.0f else 0.28f, 1.2f)
                    }
                    if (layer == 0 && r2 > 0.40f) {
                        val bWidth = (width * 0.74f).coerceIn(8f, 16f)
                        val bHeight = 6f + r3 * 12f
                        val bY = 16f + r4 * 26f
                        val inwardX = bx - rx * side * (width * 0.53f)
                        val inwardZ = bz - rz * side * (width * 0.53f)
                        val faceYaw = yaw + (if (side > 0) -PI.toFloat() * 0.42f else PI.toFloat() * 0.42f)
                        GlMath.setTransform(tmpMat, inwardX, bY, inwardZ, faceYaw, 0f, 0f, bWidth, bHeight, 1f)
                        billboards.push(tmpMat, (seed and 1).toFloat(), ((seed ushr 1) and 1).toFloat(), 0.65f + r1 * 0.5f, r4)
                    }
                }
            }
        }
    }

    private fun populateMountains(minZ: Float, maxZ: Float, highDensity: Boolean) {
        val step = if (highDensity) 24f else 36f
        val startCell = floor(minZ / step).toInt()
        val endCell = floor(maxZ / step).toInt()
        for (cell in startCell..endCell) {
            val z = cell * step
            val cx = TrackSpline.centerX(z)
            val rx = TrackSpline.rightX(z)
            val rz = TrackSpline.rightZ(z)
            for (side in -1..1 step 2) {
                val maxLayers = if (highDensity) 3 else 2
                for (layer in 0 until maxLayers) {
                    val seed = cell * 131 + (if (side > 0) 41 else 17) + layer * 197
                    val r1 = GlMath.hash(seed)
                    val r2 = GlMath.hash(seed + 11)
                    val r3 = GlMath.hash(seed + 23)
                    val baseW = 28f + r1 * 26f + layer * 22f
                    val baseH = 38f + r2 * 52f + layer * 58f
                    val distOut = TrackSpline.ROAD_HALF_WIDTH + 18f + layer * 38f + r3 * 12f
                    val px = cx + rx * side * distOut
                    val pz = z + rz * side * distOut
                    GlMath.setTransform(tmpMat, px, -2f, pz, r1 * 6.28f, 0f, 0f, baseW, baseH, baseW * (0.85f + r2 * 0.35f))
                    val rockTone = 0.22f + r3 * 0.14f
                    mountains.push(tmpMat, rockTone * 0.85f, rockTone * 0.96f, rockTone * 1.18f, 0f)
                }
            }
        }
    }

    private fun populateJungle(minZ: Float, maxZ: Float, highDensity: Boolean) {
        val step = if (highDensity) 12f else 20f
        val startCell = floor(minZ / step).toInt()
        val endCell = floor(maxZ / step).toInt()
        for (cell in startCell..endCell) {
            val z = cell * step
            val cx = TrackSpline.centerX(z)
            val rx = TrackSpline.rightX(z)
            val rz = TrackSpline.rightZ(z)
            for (side in -1..1 step 2) {
                val maxLayers = if (highDensity) 3 else 2
                for (layer in 0 until maxLayers) {
                    val seed = cell * 73 + (if (side > 0) 29 else 11) + layer * 163
                    val r1 = GlMath.hash(seed)
                    val r2 = GlMath.hash(seed + 5)
                    val r3 = GlMath.hash(seed + 17)
                    val distOut = TrackSpline.ROAD_HALF_WIDTH + 6f + layer * 11f + r1 * 8f
                    val px = cx + rx * side * distOut
                    val pz = z + rz * side * distOut + (r2 - 0.5f) * 5f
                    val h = 16f + r2 * 22f + layer * 10f
                    val w = 7.5f + r1 * 8.5f + layer * 3.5f
                    GlMath.setTransform(tmpMat, px, 0f, pz, r3 * 6.28f, 0f, 0f, w, h, w)
                    trees.push(tmpMat, 0.10f + r1 * 0.10f, 0.36f + r2 * 0.22f, 0.14f + r3 * 0.10f, 0f)
                }
            }
        }
    }

    private fun populateDesert(minZ: Float, maxZ: Float, highDensity: Boolean) {
        val step = if (highDensity) 26f else 38f
        val startCell = floor(minZ / step).toInt()
        val endCell = floor(maxZ / step).toInt()
        for (cell in startCell..endCell) {
            val z = cell * step
            val cx = TrackSpline.centerX(z)
            val rx = TrackSpline.rightX(z)
            val rz = TrackSpline.rightZ(z)
            for (side in -1..1 step 2) {
                val maxLayers = if (highDensity) 3 else 2
                for (layer in 0 until maxLayers) {
                    val seed = cell * 109 + (if (side > 0) 53 else 19) + layer * 229
                    val r1 = GlMath.hash(seed)
                    val r2 = GlMath.hash(seed + 13)
                    val r3 = GlMath.hash(seed + 29)
                    val distOut = TrackSpline.ROAD_HALF_WIDTH + 14f + layer * 36f + r1 * 18f
                    val px = cx + rx * side * distOut
                    val pz = z + rz * side * distOut
                    val isDune = layer == 0 && r3 < 0.65f
                    val w = 24f + r1 * 28f + layer * 18f
                    val h = if (isDune) 8f + r2 * 14f else 28f + r2 * 44f + layer * 24f
                    GlMath.setTransform(tmpMat, px, -1.5f, pz, r3 * 6.28f, 0f, 0f, w, h, w * 0.8f)
                    val sandR = if (isDune) 0.86f else 0.72f - r1 * 0.12f
                    val sandG = if (isDune) 0.56f else 0.36f - r2 * 0.08f
                    val sandB = if (isDune) 0.24f else 0.18f
                    mesas.push(tmpMat, sandR, sandG, sandB, 0f)
                }
            }
        }
    }
}
