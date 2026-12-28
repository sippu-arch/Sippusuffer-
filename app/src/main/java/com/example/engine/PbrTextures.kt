package com.example.engine

import android.opengl.GLES30
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

data class TextureSet(
    val roadAlbedoWet: Int,
    val roadNormal: Int,
    val buildingFacade: Int,
    val buildingEmissive: Int,
    val billboardAtlas: Int,
    val carbonWeave: Int,
)

object PbrTextures {
    fun createAll(): TextureSet {
        return TextureSet(
            roadAlbedoWet = uploadRgba(buildRoadAlbedoWet(512), 512, 512, repeat = true),
            roadNormal = uploadRgba(buildRoadNormal(512), 512, 512, repeat = true),
            buildingFacade = uploadRgba(buildBuildingFacade(512), 512, 512, repeat = true),
            buildingEmissive = uploadRgba(buildBuildingEmissive(512), 512, 512, repeat = true),
            billboardAtlas = uploadRgba(buildBillboardAtlas(512), 512, 512, repeat = false),
            carbonWeave = uploadRgba(buildCarbonWeave(256), 256, 256, repeat = true),
        )
    }

    private fun uploadRgba(pixels: ByteArray, w: Int, h: Int, repeat: Boolean): Int {
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        val tex = ids[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex)
        val wrap = if (repeat) GLES30.GL_REPEAT else GLES30.GL_CLAMP_TO_EDGE
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, wrap)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, wrap)
        GLES30.glTexParameteri(
            GLES30.GL_TEXTURE_2D,
            GLES30.GL_TEXTURE_MIN_FILTER,
            GLES30.GL_LINEAR_MIPMAP_LINEAR,
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)

        val buf = ByteBuffer.allocateDirect(pixels.size).apply {
            put(pixels)
            position(0)
        }
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D,
            0,
            GLES30.GL_RGBA,
            w,
            h,
            0,
            GLES30.GL_RGBA,
            GLES30.GL_UNSIGNED_BYTE,
            buf,
        )
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        return tex
    }

    private fun hash2(x: Int, y: Int): Float {
        val n = x * 374761393 + y * 668265263
        var k = (n xor (n ushr 13)) * 1274126177
        k = k xor (k ushr 16)
        return ((k and 0x7FFFFFFF).toFloat() / 2147483647f)
    }

    private fun valueNoise(u: Float, v: Float, period: Int): Float {
        val x = u * period
        val y = v * period
        val ix = floor(x).toInt()
        val iy = floor(y).toInt()
        val fx = x - ix
        val fy = y - iy
        val sx = fx * fx * (3f - 2f * fx)
        val sy = fy * fy * (3f - 2f * fy)

        val x0 = ((ix % period) + period) % period
        val x1 = (x0 + 1) % period
        val y0 = ((iy % period) + period) % period
        val y1 = (y0 + 1) % period

        val a = hash2(x0, y0)
        val b = hash2(x1, y0)
        val c = hash2(x0, y1)
        val d = hash2(x1, y1)
        return GlMath.lerp(GlMath.lerp(a, b, sx), GlMath.lerp(c, d, sx), sy)
    }

    private fun fbm(u: Float, v: Float, basePeriod: Int): Float {
        var sum = 0f
        var amp = 0.5f
        var freq = basePeriod
        for (i in 0 until 4) {
            sum += amp * valueNoise(u, v, freq)
            freq *= 2
            amp *= 0.5f
        }
        return sum
    }

    /**
     * RGB = wet asphalt albedo with subtle aggregate grit + crisp highway markings.
     * A = puddle mirror wetness (1.0 = mirror-smooth standing water, 0.38 = damp asphalt).
     */
    private fun buildRoadAlbedoWet(size: Int): ByteArray {
        val out = ByteArray(size * size * 4)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val grain = hash2(x, y) * 0.16f + valueNoise(u, v, 64) * 0.24f
                val puddleNoise = fbm(u, v, 4) * 0.72f + valueNoise(u, v, 16) * 0.28f
                val wetness = GlMath.clamp((puddleNoise - 0.30f) * 2.2f + 0.38f, 0.36f, 0.99f)

                // Dark rain-soaked slate asphalt with subtle tire-track polish
                val tireTrack =
                    (smoothBand(u, 0.21f, 0.045f) + smoothBand(u, 0.33f, 0.045f) +
                        smoothBand(u, 0.67f, 0.045f) + smoothBand(u, 0.79f, 0.045f)).coerceAtMost(1f)
                val baseVal = 0.042f + grain * 0.055f - tireTrack * 0.015f

                var r = baseVal * 0.90f
                var g = baseVal * 0.98f
                var b = baseVal * 1.18f

                // Outer shoulder rumble strips & edge cyan-white lane borders
                val edgeLeft = smoothBand(u, 0.045f, 0.008f)
                val edgeRight = smoothBand(u, 0.955f, 0.008f)
                val edgeLine = (edgeLeft + edgeRight).coerceAtMost(1f)
                r = GlMath.lerp(r, 0.25f, edgeLine)
                g = GlMath.lerp(g, 0.85f, edgeLine)
                b = GlMath.lerp(b, 0.95f, edgeLine)

                // Center double amber-orange divider
                val centerA = smoothBand(u, 0.492f, 0.0045f)
                val centerB = smoothBand(u, 0.508f, 0.0045f)
                val centerLine = (centerA + centerB).coerceAtMost(1f)
                r = GlMath.lerp(r, 0.92f, centerLine * 0.88f)
                g = GlMath.lerp(g, 0.48f, centerLine * 0.88f)
                b = GlMath.lerp(b, 0.14f, centerLine * 0.88f)

                // Dashed inner lane dividers
                val dashMask = if ((v * 4f) % 1f < 0.46f) 1f else 0f
                val laneDash =
                    (smoothBand(u, 0.27f, 0.0042f) + smoothBand(u, 0.73f, 0.0042f)) * dashMask
                r = GlMath.lerp(r, 0.70f, laneDash * 0.8f)
                g = GlMath.lerp(g, 0.80f, laneDash * 0.8f)
                b = GlMath.lerp(b, 0.88f, laneDash * 0.8f)

                val idx = (y * size + x) * 4
                out[idx] = toByte(r)
                out[idx + 1] = toByte(g)
                out[idx + 2] = toByte(b)
                out[idx + 3] = toByte(GlMath.clamp(wetness + tireTrack * 0.18f, 0.4f, 1f))
            }
        }
        return out
    }

    /** Tangent-space normal map combining fine tarmac aggregate and subtle puddle ripples. */
    private fun buildRoadNormal(size: Int): ByteArray {
        val h = FloatArray(size * size)
        for (y in 0 until size) {
            val v = y.toFloat() / size
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val grain = hash2(x, y) * 0.35f + valueNoise(u, v, 32) * 0.35f
                val puddle = fbm(u, v, 4)
                val flatten = GlMath.smoothstep(0.42f, 0.68f, puddle)
                val ripple =
                    sin((u * 14f + v * 9f) * 6.28318f) * 0.08f +
                        cos((u * 23f - v * 17f) * 6.28318f) * 0.06f
                h[y * size + x] = GlMath.lerp(grain, ripple * 0.25f, flatten * 0.85f)
            }
        }
        val out = ByteArray(size * size * 4)
        val strength = 1.65f
        for (y in 0 until size) {
            val ym = (y - 1 + size) % size
            val yp = (y + 1) % size
            for (x in 0 until size) {
                val xm = (x - 1 + size) % size
                val xp = (x + 1) % size
                val dx = (h[y * size + xp] - h[y * size + xm]) * strength
                val dy = (h[yp * size + x] - h[ym * size + x]) * strength
                val invLen = 1f / sqrt(dx * dx + dy * dy + 1f)
                val nx = -dx * invLen
                val ny = -dy * invLen
                val nz = invLen
                val idx = (y * size + x) * 4
                out[idx] = toByte(nx * 0.5f + 0.5f)
                out[idx + 1] = toByte(ny * 0.5f + 0.5f)
                out[idx + 2] = toByte(nz * 0.5f + 0.5f)
                out[idx + 3] = 255.toByte()
            }
        }
        return out
    }

    /** Architectural glass curtain-wall facade: RGB = albedo, A = smoothness/reflectivity. */
    private fun buildBuildingFacade(size: Int): ByteArray {
        val out = ByteArray(size * size * 4)
        val cols = 16
        val rows = 32
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val rowF = v * rows
            val rowI = floor(rowF).toInt()
            val rf = rowF - rowI
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val colF = u * cols
                val colI = floor(colF).toInt()
                val cf = colF - colI

                val isMullionX = cf < 0.09f || cf > 0.91f
                val isSpandrel = rf < 0.24f || rf > 0.93f
                val isFrame = isMullionX || isSpandrel
                val cellRand = hash2(colI + 17, rowI + 53)
                val panelTint = 0.03f + cellRand * 0.05f

                val idx = (y * size + x) * 4
                if (isFrame) {
                    val metal = 0.055f + valueNoise(u, v, 32) * 0.04f
                    out[idx] = toByte(metal * 0.92f)
                    out[idx + 1] = toByte(metal * 1.0f)
                    out[idx + 2] = toByte(metal * 1.15f)
                    out[idx + 3] = toByte(0.45f) // brushed metal
                } else {
                    out[idx] = toByte(panelTint * 0.65f)
                    out[idx + 1] = toByte(panelTint * 0.95f)
                    out[idx + 2] = toByte(panelTint * 1.35f)
                    out[idx + 3] = toByte(0.92f) // crisp glass reflectivity
                }
            }
        }
        return out
    }

    /** Crisp lit skyscraper window emissive mask in electric cyan, amber orange, cool white, lime. */
    private fun buildBuildingEmissive(size: Int): ByteArray {
        val out = ByteArray(size * size * 4)
        val cols = 16
        val rows = 32
        for (y in 0 until size) {
            val v = y.toFloat() / size
            val rowF = v * rows
            val rowI = floor(rowF).toInt()
            val rf = rowF - rowI
            val floorLitBand = hash2(3, rowI + 11)
            val isMechFloor = (rowI % 9 == 0)
            for (x in 0 until size) {
                val u = x.toFloat() / size
                val colF = u * cols
                val colI = floor(colF).toInt()
                val cf = colF - colI

                val isGlass = cf in 0.13f..0.87f && rf in 0.30f..0.88f
                val idx = (y * size + x) * 4
                if (!isGlass) {
                    // Horizontal architectural accent light strips every 9 floors
                    if (isMechFloor && rf in 0.08f..0.16f) {
                        val accentSeed = hash2(71, rowI)
                        if (accentSeed > 0.45f) {
                            val r = if (accentSeed > 0.72f) 0.10f else 1.0f
                            val g = if (accentSeed > 0.72f) 0.92f else 0.46f
                            val b = if (accentSeed > 0.72f) 1.0f else 0.12f
                            out[idx] = toByte(r)
                            out[idx + 1] = toByte(g)
                            out[idx + 2] = toByte(b)
                            out[idx + 3] = 255.toByte()
                            continue
                        }
                    }
                    out[idx] = 0
                    out[idx + 1] = 0
                    out[idx + 2] = 0
                    out[idx + 3] = 0
                    continue
                }

                val h = hash2(colI * 7 + 13, rowI * 13 + 29)
                val litThresh = if (floorLitBand > 0.7f) 0.42f else 0.68f
                if (h < litThresh) {
                    out[idx] = 0
                    out[idx + 1] = 0
                    out[idx + 2] = 0
                    out[idx + 3] = 0
                    continue
                }

                // Interior office gradient (brighter at top ceiling fixture, darker toward desk)
                val vertGrad = 0.55f + 0.45f * GlMath.smoothstep(0.30f, 0.85f, rf)
                val blind = if (hash2(colI, rowI * 3) > 0.78f && rf > 0.62f) 0.35f else 1f
                val intensity = (0.48f + (h - litThresh) * 1.4f).coerceAtMost(1f) * vertGrad * blind

                val colorSeed = hash2(colI * 3 + 5, rowI * 5 + 9)
                val (cr, cg, cb) = when {
                    colorSeed < 0.42f -> Triple(0.18f, 0.88f, 1.0f) // Electric cyan
                    colorSeed < 0.74f -> Triple(1.0f, 0.58f, 0.22f) // Warm cyberpunk amber/orange
                    colorSeed < 0.90f -> Triple(0.75f, 0.88f, 1.0f) // Cool architectural white
                    else -> Triple(0.42f, 1.0f, 0.22f) // Lime tech accent
                }
                out[idx] = toByte(cr * intensity)
                out[idx + 1] = toByte(cg * intensity)
                out[idx + 2] = toByte(cb * intensity)
                out[idx + 3] = toByte(intensity)
            }
        }
        return out
    }

    /**
     * 2x2 atlas of crisp abstract cyberpunk neon graphic panels (zero text, zero watermarks).
     */
    private fun buildBillboardAtlas(size: Int): ByteArray {
        val out = ByteArray(size * size * 4)
        val half = size / 2
        for (y in 0 until size) {
            for (x in 0 until size) {
                val quadX = if (x < half) 0 else 1
                val quadY = if (y < half) 0 else 1
                val u = (x % half).toFloat() / half
                val v = (y % half).toFloat() / half
                val border = u < 0.035f || u > 0.965f || v < 0.055f || v > 0.945f
                var r = 0.02f
                var g = 0.04f
                var b = 0.08f
                when (quadY * 2 + quadX) {
                    0 -> {
                        // Electric cyan diagonal racing chevrons
                        val pat = ((u * 6f - abs(v - 0.5f) * 3.5f) + 10f) % 1f
                        val stripe = if (pat > 0.62f && pat < 0.86f) 1f else 0f
                        r += stripe * 0.08f
                        g += stripe * 0.95f
                        b += stripe * 1.0f
                        if (border) {
                            r = 0.1f; g = 0.95f; b = 1f
                        }
                    }
                    1 -> {
                        // Warm orange reactor rings & crosshair arcs
                        val dx = (u - 0.5f) * 2f
                        val dy = (v - 0.5f) * 2f
                        val dist = sqrt(dx * dx + dy * dy)
                        val ring1 = smoothBand(dist, 0.42f, 0.055f)
                        val ring2 = smoothBand(dist, 0.68f, 0.038f)
                        val core = (1f - GlMath.smoothstep(0f, 0.24f, dist))
                        val k = (ring1 + ring2 * 0.8f + core).coerceAtMost(1f)
                        r += k * 1.0f
                        g += k * 0.48f
                        b += k * 0.10f
                        if (border) {
                            r = 1f; g = 0.52f; b = 0.12f
                        }
                    }
                    2 -> {
                        // Vibrant lime-green telemetry pulse bars
                        val col = floor(u * 14f)
                        val cf = (u * 14f) - col
                        val barH = 0.22f + 0.68f * (0.5f + 0.5f * sin(col * 0.9f + 0.5f))
                        val inBar = cf in 0.18f..0.82f && v < barH && v > 0.08f
                        val seg = ((v * 16f) % 1f) < 0.72f
                        if (inBar && seg) {
                            r = 0.42f
                            g = 1.0f
                            b = 0.14f
                        }
                        if (border) {
                            r = 0.45f; g = 1.0f; b = 0.16f
                        }
                    }
                    else -> {
                        // Dual cyan + red horizon waveform
                        val waveA = 0.5f + 0.28f * sin(u * 18.84f)
                        val waveB = 0.5f + 0.22f * cos(u * 12.56f + 1.0f)
                        val lineA = smoothBand(v, waveA, 0.045f)
                        val lineB = smoothBand(v, waveB, 0.035f)
                        r += lineA * 1.0f + lineB * 0.06f
                        g += lineA * 0.14f + lineB * 0.85f
                        b += lineA * 0.32f + lineB * 1.0f
                        if (border) {
                            r = 0.95f; g = 0.22f; b = 0.36f
                        }
                    }
                }
                val idx = (y * size + x) * 4
                out[idx] = toByte(r)
                out[idx + 1] = toByte(g)
                out[idx + 2] = toByte(b)
                out[idx + 3] = 255.toByte()
            }
        }
        return out
    }

    /** Diagonal 2x2 twill carbon fiber weave for aero splitter, diffuser, wing & trim. */
    private fun buildCarbonWeave(size: Int): ByteArray {
        val out = ByteArray(size * size * 4)
        for (y in 0 until size) {
            for (x in 0 until size) {
                val cellX = (x / 4) % 4
                val cellY = (y / 4) % 4
                val diag = (cellX + cellY) % 4
                val lit = if (diag < 2) 0.13f else 0.055f
                val micro = ((x % 4) / 3f) * 0.025f
                val v = lit + micro
                val idx = (y * size + x) * 4
                out[idx] = toByte(v)
                out[idx + 1] = toByte(v * 1.04f)
                out[idx + 2] = toByte(v * 1.12f)
                out[idx + 3] = toByte(if (diag < 2) 0.72f else 0.42f)
            }
        }
        return out
    }

    private fun smoothBand(x: Float, center: Float, halfWidth: Float): Float {
        val d = abs(x - center)
        return 1f - GlMath.smoothstep(halfWidth * 0.35f, halfWidth, d)
    }

    private fun toByte(v: Float): Byte {
        return (GlMath.clamp(v, 0f, 1f) * 255f).toInt().toByte()
    }
}
