package com.example.engine

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interleaved static mesh with layout:
 * loc 0 = position (vec3)
 * loc 1 = normal   (vec3)
 * loc 2 = uv       (vec2)
 */
class GpuMesh(
    val vao: Int,
    val vbo: Int,
    val ebo: Int,
    val indexCount: Int,
) {
    fun draw() {
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_INT, 0)
    }

    fun drawInstanced(instanceCount: Int) {
        if (instanceCount <= 0) return
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawElementsInstanced(
            GLES30.GL_TRIANGLES,
            indexCount,
            GLES30.GL_UNSIGNED_INT,
            0,
            instanceCount,
        )
    }

    fun attachInstanceMatrixBuffer(vboInst: Int, floatsPerInstance: Int) {
        // layout: loc 3..6 = 4 vec4 rows/cols of instance transform (mat4), optional loc 7 = vec4 color/seed
        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboInst)
        val strideBytes = floatsPerInstance * 4
        if (floatsPerInstance >= 16) {
            for (i in 0 until 4) {
                val loc = 3 + i
                GLES30.glEnableVertexAttribArray(loc)
                GLES30.glVertexAttribPointer(loc, 4, GLES30.GL_FLOAT, false, strideBytes, i * 16)
                GLES30.glVertexAttribDivisor(loc, 1)
            }
            if (floatsPerInstance >= 20) {
                GLES30.glEnableVertexAttribArray(7)
                GLES30.glVertexAttribPointer(7, 4, GLES30.GL_FLOAT, false, strideBytes, 16 * 4)
                GLES30.glVertexAttribDivisor(7, 1)
            }
        }
        GLES30.glBindVertexArray(0)
    }

    companion object {
        fun upload(builder: MeshBuilder): GpuMesh {
            val verts = builder.toFloatArray()
            val idx = builder.toIntArray()
            val vaos = IntArray(1)
            val vbos = IntArray(2)
            GLES30.glGenVertexArrays(1, vaos, 0)
            GLES30.glGenBuffers(2, vbos, 0)
            val vao = vaos[0]
            val vbo = vbos[0]
            val ebo = vbos[1]

            GLES30.glBindVertexArray(vao)

            val vb = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            vb.put(verts).position(0)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, verts.size * 4, vb, GLES30.GL_STATIC_DRAW)

            val ib = ByteBuffer.allocateDirect(idx.size * 4).order(ByteOrder.nativeOrder()).asIntBuffer()
            ib.put(idx).position(0)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ebo)
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, idx.size * 4, ib, GLES30.GL_STATIC_DRAW)

            val stride = 8 * 4
            GLES30.glEnableVertexAttribArray(0)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
            GLES30.glEnableVertexAttribArray(1)
            GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 12)
            GLES30.glEnableVertexAttribArray(2)
            GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 24)

            GLES30.glBindVertexArray(0)
            return GpuMesh(vao, vbo, ebo, idx.size)
        }
    }
}

class MeshBuilder {
    private val floats = ArrayList<Float>(4096)
    private val indices = ArrayList<Int>(2048)

    fun vertex(px: Float, py: Float, pz: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float): Int {
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-6f)
        val idx = floats.size / 8
        floats.add(px); floats.add(py); floats.add(pz)
        floats.add(nx / len); floats.add(ny / len); floats.add(nz / len)
        floats.add(u); floats.add(v)
        return idx
    }

    fun tri(a: Int, b: Int, c: Int) {
        indices.add(a); indices.add(b); indices.add(c)
    }

    fun quad(a: Int, b: Int, c: Int, d: Int) {
        tri(a, b, c)
        tri(a, c, d)
    }

    /** Flat-shaded quad computing geometric normal automatically. */
    fun flatQuad(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        uMax: Float = 1f,
        vMax: Float = 1f,
    ) {
        val e1x = bx - ax; val e1y = by - ay; val e1z = bz - az
        val e2x = cx - ax; val e2y = cy - ay; val e2z = cz - az
        val nx = e1y * e2z - e1z * e2y
        val ny = e1z * e2x - e1x * e2z
        val nz = e1x * e2y - e1y * e2x
        val i0 = vertex(ax, ay, az, nx, ny, nz, 0f, 0f)
        val i1 = vertex(bx, by, bz, nx, ny, nz, uMax, 0f)
        val i2 = vertex(cx, cy, cz, nx, ny, nz, uMax, vMax)
        val i3 = vertex(dx, dy, dz, nx, ny, nz, 0f, vMax)
        quad(i0, i1, i2, i3)
    }

    fun box(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, uvScaleX: Float = 1f, uvScaleY: Float = 1f) {
        val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz
        // +Z front
        flatQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, uvScaleX, uvScaleY)
        // -Z back
        flatQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, uvScaleX, uvScaleY)
        // +X right
        flatQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, uvScaleX, uvScaleY)
        // -X left
        flatQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, uvScaleX, uvScaleY)
        // +Y top
        flatQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, uvScaleX, uvScaleX)
        // -Y bottom
        flatQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, uvScaleX, uvScaleX)
    }

    /** Torus ring centered at (cx,cy,cz), facing along Z axis (for exhaust glow rings / thruster rims). */
    fun torusZ(cx: Float, cy: Float, cz: Float, majorR: Float, minorR: Float, majorSeg: Int = 36, minorSeg: Int = 12) {
        val base = floats.size / 8
        for (i in 0..majorSeg) {
            val u = i.toFloat() / majorSeg
            val theta = u * 2f * PI.toFloat()
            val ct = cos(theta); val st = sin(theta)
            for (j in 0..minorSeg) {
                val v = j.toFloat() / minorSeg
                val phi = v * 2f * PI.toFloat()
                val cp = cos(phi); val sp = sin(phi)
                val rx = majorR + minorR * cp
                val px = cx + rx * ct
                val py = cy + rx * st
                val pz = cz + minorR * sp
                val nx = cp * ct
                val ny = cp * st
                val nz = sp
                vertex(px, py, pz, nx, ny, nz, u, v)
            }
        }
        val row = minorSeg + 1
        for (i in 0 until majorSeg) {
            for (j in 0 until minorSeg) {
                val a = base + i * row + j
                val b = base + (i + 1) * row + j
                val c = base + (i + 1) * row + (j + 1)
                val d = base + i * row + (j + 1)
                quad(a, b, c, d)
            }
        }
    }

    /** Disc facing along -Y (downward) or +Z (backward) or -Z (forward). */
    fun disc(cx: Float, cy: Float, cz: Float, radius: Float, segs: Int = 28, nx: Float, ny: Float, nz: Float) {
        val center = vertex(cx, cy, cz, nx, ny, nz, 0.5f, 0.5f)
        val ringStart = floats.size / 8
        for (i in 0..segs) {
            val a = (i.toFloat() / segs) * 2f * PI.toFloat()
            val ca = cos(a); val sa = sin(a)
            if (kotlin.math.abs(ny) > 0.5f) {
                vertex(cx + ca * radius, cy, cz + sa * radius, nx, ny, nz, ca * 0.5f + 0.5f, sa * 0.5f + 0.5f)
            } else {
                vertex(cx + ca * radius, cy + sa * radius, cz, nx, ny, nz, ca * 0.5f + 0.5f, sa * 0.5f + 0.5f)
            }
        }
        for (i in 0 until segs) {
            if (ny < -0.5f || nz < -0.5f) {
                tri(center, ringStart + i, ringStart + i + 1)
            } else {
                tri(center, ringStart + i + 1, ringStart + i)
            }
        }
    }

    /** Horizontal open cylinder along Z axis (thruster barrel). */
    fun cylinderZ(cx: Float, cy: Float, zFront: Float, zBack: Float, rFront: Float, rBack: Float, segs: Int = 28) {
        val base = floats.size / 8
        for (i in 0..segs) {
            val u = i.toFloat() / segs
            val a = u * 2f * PI.toFloat()
            val ca = cos(a); val sa = sin(a)
            vertex(cx + ca * rFront, cy + sa * rFront, zFront, ca, sa, 0f, u, 0f)
            vertex(cx + ca * rBack, cy + sa * rBack, zBack, ca, sa, 0f, u, 1f)
        }
        for (i in 0 until segs) {
            val a = base + i * 2
            val b = base + i * 2 + 1
            val c = base + (i + 1) * 2 + 1
            val d = base + (i + 1) * 2
            quad(a, d, c, b)
        }
    }

    /** Vertical cylinder/cone along Y axis (volumetric light shaft / spire / hover pod). */
    fun frustumY(cx: Float, yBot: Float, yTop: Float, cz: Float, rBot: Float, rTop: Float, segs: Int = 24) {
        val base = floats.size / 8
        val dy = yTop - yBot
        val slope = (rBot - rTop) / dy.coerceAtLeast(0.001f)
        for (i in 0..segs) {
            val u = i.toFloat() / segs
            val a = u * 2f * PI.toFloat()
            val ca = cos(a); val sa = sin(a)
            vertex(cx + ca * rBot, yBot, cz + sa * rBot, ca, slope, sa, u, 0f)
            vertex(cx + ca * rTop, yTop, cz + sa * rTop, ca, slope, sa, u, 1f)
        }
        for (i in 0 until segs) {
            val a = base + i * 2
            val b = base + i * 2 + 1
            val c = base + (i + 1) * 2 + 1
            val d = base + (i + 1) * 2
            quad(a, b, c, d)
        }
    }

    /** Lofted closed cross-section along Z axis for sculpted aerodynamic supercar bodywork. */
    fun loftClosedProfile(sections: List<List<Triple<Float, Float, Float>>>, smoothNormals: Boolean = true) {
        if (sections.size < 2) return
        val nPts = sections[0].size
        val numSec = sections.size
        // Precompute vertex positions & approximate outward normals via cross products of neighbors
        val grid = Array(numSec) { IntArray(nPts) }
        for (s in 0 until numSec) {
            val sec = sections[s]
            val prevS = sections[(s - 1).coerceAtLeast(0)]
            val nextS = sections[(s + 1).coerceAtMost(numSec - 1)]
            val v = s.toFloat() / (numSec - 1)
            for (p in 0 until nPts) {
                val cur = sec[p]
                val prevP = sec[(p - 1 + nPts) % nPts]
                val nextP = sec[(p + 1) % nPts]
                val tx = nextP.first - prevP.first
                val ty = nextP.second - prevP.second
                val tz = nextP.third - prevP.third
                val bx = nextS[p].first - prevS[p].first
                val by = nextS[p].second - prevS[p].second
                val bz = nextS[p].third - prevS[p].third
                // Outward normal for CW/CCW profile going around X-Y plane starting top-center moving right->down->left
                var nx = by * tz - bz * ty
                var ny = bz * tx - bx * tz
                var nz = bx * ty - by * tx
                if (!smoothNormals) {
                    nx = cur.first; ny = cur.second; nz = 0f
                }
                val u = p.toFloat() / nPts
                grid[s][p] = vertex(cur.first, cur.second, cur.third, nx, ny, nz, u, v)
            }
        }
        for (s in 0 until numSec - 1) {
            for (p in 0 until nPts) {
                val pn = (p + 1) % nPts
                val a = grid[s][p]
                val b = grid[s + 1][p]
                val c = grid[s + 1][pn]
                val d = grid[s][pn]
                quad(a, b, c, d)
            }
        }
        // Cap front and rear ends with outward normals
        val frontSec = sections.first()
        var fcx = 0f; var fcy = 0f; var fcz = 0f
        for (pt in frontSec) { fcx += pt.first; fcy += pt.second; fcz += pt.third }
        fcx /= nPts; fcy /= nPts; fcz /= nPts
        val fc = vertex(fcx, fcy, fcz, 0f, 0f, -1f, 0.5f, 0.5f)
        val fRing = frontSec.mapIndexed { p, pt ->
            vertex(pt.first, pt.second, pt.third, 0f, 0f, -1f, p.toFloat() / nPts, 0f)
        }
        for (p in 0 until nPts) tri(fc, fRing[p], fRing[(p + 1) % nPts])

        val backSec = sections.last()
        var bcx = 0f; var bcy = 0f; var bcz = 0f
        for (pt in backSec) { bcx += pt.first; bcy += pt.second; bcz += pt.third }
        bcx /= nPts; bcy /= nPts; bcz /= nPts
        val bc = vertex(bcx, bcy, bcz, 0f, 0f, 1f, 0.5f, 0.5f)
        val bRing = backSec.mapIndexed { p, pt ->
            vertex(pt.first, pt.second, pt.third, 0f, 0f, 1f, p.toFloat() / nPts, 1f)
        }
        for (p in 0 until nPts) tri(bc, bRing[(p + 1) % nPts], bRing[p])
    }

    fun toFloatArray(): FloatArray {
        val arr = FloatArray(floats.size)
        for (i in floats.indices) arr[i] = floats[i]
        return arr
    }

    fun toIntArray(): IntArray {
        val arr = IntArray(indices.size)
        for (i in indices.indices) arr[i] = indices[i]
        return arr
    }
}

data class HoverCarMeshes(
    val body: GpuMesh,
    val carbon: GpuMesh,
    val glass: GpuMesh,
    val metal: GpuMesh,
    val cyanEmissive: GpuMesh,
    val redEmissive: GpuMesh,
    val exhaustRing: GpuMesh,
)

object MeshFactory {

    /**
     * Builds a sculpted, ultra-aggressive futuristic lime-green hover sports car
     * facing toward -Z (rear faces +Z toward the third-person chase camera!).
     */
    fun buildHoverCar(): HoverCarMeshes {
        // 1) Main sculpted aerodynamic lime-green body shell
        val body = MeshBuilder()
        val profileData = listOf(
            // (z, halfWidthBot, halfWidthMid, halfWidthTop, yBot, yWaist, yCrown, shoulderLift)
            floatArrayOf(-2.55f, 0.68f, 0.72f, 0.42f, 0.14f, 0.28f, 0.34f, 0.03f), // razor front nose
            floatArrayOf(-2.15f, 0.96f, 1.04f, 0.64f, 0.12f, 0.38f, 0.48f, 0.09f), // front splitter haunch
            floatArrayOf(-1.55f, 1.08f, 1.18f, 0.74f, 0.11f, 0.49f, 0.62f, 0.12f), // wide front hover-fenders
            floatArrayOf(-0.95f, 1.02f, 1.12f, 0.68f, 0.12f, 0.48f, 0.74f, 0.06f), // A-pillar / recessed waist
            floatArrayOf(-0.20f, 0.94f, 1.04f, 0.64f, 0.12f, 0.50f, 0.88f, 0.08f), // sculpted cockpit cabin
            floatArrayOf(0.55f, 1.06f, 1.19f, 0.68f, 0.13f, 0.56f, 0.84f, 0.12f),  // side aero intake / hips
            floatArrayOf(1.30f, 1.16f, 1.30f, 0.78f, 0.14f, 0.62f, 0.79f, 0.15f),  // muscular wide-body rear haunches
            floatArrayOf(1.98f, 1.12f, 1.24f, 0.82f, 0.16f, 0.60f, 0.74f, 0.11f),  // rear deck flare
            floatArrayOf(2.40f, 1.04f, 1.12f, 0.78f, 0.24f, 0.56f, 0.68f, 0.07f),  // sculpted Kamm tail
        )

        val sections = profileData.map { d ->
            val z = d[0]; val wB = d[1]; val wM = d[2]; val wT = d[3]
            val yB = d[4]; val yW = d[5]; val yC = d[6]; val sh = d[7]
            // 16-point symmetrical cross-section going CW from top center when viewed from rear
            listOf(
                Triple(0f, yC, z),
                Triple(wT * 0.52f, yC - 0.025f, z),
                Triple(wT, yC - 0.09f + sh * 0.35f, z),
                Triple(wM * 0.92f, yW + sh, z),
                Triple(wM, yW, z),
                Triple(wM * 0.96f, yW - 0.14f, z),
                Triple(wB, yB + 0.08f, z),
                Triple(wB * 0.68f, yB, z),
                Triple(0f, yB - 0.01f, z),
                Triple(-wB * 0.68f, yB, z),
                Triple(-wB, yB + 0.08f, z),
                Triple(-wM * 0.96f, yW - 0.14f, z),
                Triple(-wM, yW, z),
                Triple(-wM * 0.92f, yW + sh, z),
                Triple(-wT, yC - 0.09f + sh * 0.35f, z),
                Triple(-wT * 0.52f, yC - 0.025f, z),
            )
        }
        body.loftClosedProfile(sections, smoothNormals = true)

        // Aggressive rear fender aero buttresses & sculpted side haunch blades
        body.box(0.84f, 0.72f, 1.38f, 0.34f, 0.16f, 1.32f)
        body.box(-0.84f, 0.72f, 1.38f, 0.34f, 0.16f, 1.32f)
        body.box(0f, 0.76f, 1.56f, 0.44f, 0.12f, 1.05f) // center dorsal spine

        // 2) Carbon fiber aero package (front splitter, side skirts, rear diffuser, swan-neck GT wing)
        val carbon = MeshBuilder()
        carbon.box(0f, 0.10f, -2.36f, 2.08f, 0.055f, 0.62f) // front splitter
        carbon.box(1.13f, 0.13f, -0.10f, 0.16f, 0.06f, 2.65f) // right skirt
        carbon.box(-1.13f, 0.13f, -0.10f, 0.16f, 0.06f, 2.65f) // left skirt
        carbon.box(1.18f, 0.23f, -0.80f, 0.06f, 0.22f, 0.78f) // front side dive vane R
        carbon.box(-1.18f, 0.23f, -0.80f, 0.06f, 0.22f, 0.78f) // front side dive vane L
        carbon.box(0f, 0.20f, 2.26f, 2.12f, 0.20f, 0.46f) // rear diffuser housing
        // 5 vertical venturi diffuser fins
        for (i in -2..2) {
            carbon.box(i * 0.29f, 0.15f, 2.38f, 0.045f, 0.24f, 0.40f)
        }
        // Swan-neck twin rear wing pylons
        carbon.box(0.46f, 0.88f, 2.12f, 0.075f, 0.44f, 0.36f)
        carbon.box(-0.46f, 0.88f, 2.12f, 0.075f, 0.44f, 0.36f)
        // Aggressive dual-plane GT wing + endplates
        carbon.box(0f, 1.09f, 2.24f, 2.52f, 0.045f, 0.38f)
        carbon.box(0f, 1.18f, 2.36f, 2.48f, 0.032f, 0.19f)
        carbon.box(1.26f, 1.08f, 2.26f, 0.045f, 0.36f, 0.56f)
        carbon.box(-1.26f, 1.08f, 2.26f, 0.045f, 0.36f, 0.56f)
        // Exposed rear engine deck louvers
        for (k in 0..4) {
            carbon.box(0f, 0.81f - k * 0.025f, 0.90f + k * 0.19f, 0.96f - k * 0.04f, 0.025f, 0.11f)
        }

        // 3) Smoked wrap-around canopy glass
        val glass = MeshBuilder()
        val canopyProfile = listOf(
            listOf(
                Triple(0f, 0.54f, -1.28f), Triple(0.56f, 0.52f, -1.20f), Triple(0.76f, 0.47f, -1.06f),
                Triple(0f, 0.45f, -1.06f), Triple(-0.76f, 0.47f, -1.06f), Triple(-0.56f, 0.52f, -1.20f),
            ),
            listOf(
                Triple(0f, 0.99f, -0.35f), Triple(0.49f, 0.95f, -0.35f), Triple(0.72f, 0.64f, -0.35f),
                Triple(0f, 0.58f, -0.35f), Triple(-0.72f, 0.64f, -0.35f), Triple(-0.49f, 0.95f, -0.35f),
            ),
            listOf(
                Triple(0f, 1.01f, 0.32f), Triple(0.46f, 0.97f, 0.32f), Triple(0.70f, 0.66f, 0.32f),
                Triple(0f, 0.60f, 0.32f), Triple(-0.70f, 0.66f, 0.32f), Triple(-0.46f, 0.97f, 0.32f),
            ),
            listOf(
                Triple(0f, 0.85f, 1.06f), Triple(0.38f, 0.83f, 1.04f), Triple(0.54f, 0.68f, 0.98f),
                Triple(0f, 0.64f, 0.98f), Triple(-0.54f, 0.68f, 0.98f), Triple(-0.38f, 0.83f, 1.04f),
            ),
        )
        glass.loftClosedProfile(canopyProfile, smoothNormals = true)

        // 4) Titanium thruster housings & 4 underside anti-gravity hover pod cowls
        val metal = MeshBuilder()
        metal.cylinderZ(-0.58f, 0.42f, 1.80f, 2.50f, 0.30f, 0.33f, 32)
        metal.cylinderZ(0.58f, 0.42f, 1.80f, 2.50f, 0.30f, 0.33f, 32)
        metal.torusZ(-0.58f, 0.42f, 2.49f, 0.32f, 0.045f, 32, 12)
        metal.torusZ(0.58f, 0.42f, 2.49f, 0.32f, 0.045f, 32, 12)
        // Outer lateral vector thrusters
        metal.cylinderZ(-1.04f, 0.36f, 1.82f, 2.40f, 0.14f, 0.16f, 22)
        metal.cylinderZ(1.04f, 0.36f, 1.82f, 2.40f, 0.14f, 0.16f, 22)
        // 4 angled hover pods under the wheel arches
        val podCoords = arrayOf(
            floatArrayOf(-0.98f, 0.10f, -1.42f),
            floatArrayOf(0.98f, 0.10f, -1.42f),
            floatArrayOf(-1.04f, 0.10f, 1.28f),
            floatArrayOf(1.04f, 0.10f, 1.28f),
        )
        for (p in podCoords) {
            metal.frustumY(p[0], -0.02f, 0.24f, p[2], 0.38f, 0.33f, 24)
        }

        // 5) Glowing electric cyan hover cores, twin rear exhaust plasma discs/rings & headlights
        val cyan = MeshBuilder()
        // Main rear thruster plasma cores + glowing inner rings
        cyan.torusZ(-0.58f, 0.42f, 2.51f, 0.265f, 0.036f, 36, 10)
        cyan.torusZ(0.58f, 0.42f, 2.51f, 0.265f, 0.036f, 36, 10)
        cyan.disc(-0.58f, 0.42f, 2.45f, 0.24f, 28, 0f, 0f, 1f)
        cyan.disc(0.58f, 0.42f, 2.45f, 0.24f, 28, 0f, 0f, 1f)
        // Outer lateral vector nozzles
        cyan.torusZ(-1.04f, 0.36f, 2.41f, 0.125f, 0.022f, 24, 8)
        cyan.torusZ(1.04f, 0.36f, 2.41f, 0.125f, 0.022f, 24, 8)
        cyan.disc(-1.04f, 0.36f, 2.38f, 0.11f, 18, 0f, 0f, 1f)
        cyan.disc(1.04f, 0.36f, 2.38f, 0.11f, 18, 0f, 0f, 1f)
        // 4 blazing downward cyan hover pad rings
        for (p in podCoords) {
            cyan.disc(p[0], -0.025f, p[2], 0.32f, 24, 0f, -1f, 0f)
        }
        // Underbody cyan aero light strips
        cyan.box(-1.06f, 0.09f, -0.08f, 0.055f, 0.025f, 2.25f)
        cyan.box(1.06f, 0.09f, -0.08f, 0.055f, 0.025f, 2.25f)
        // Laser headlights facing forward
        cyan.box(-0.74f, 0.35f, -2.28f, 0.42f, 0.055f, 0.14f)
        cyan.box(0.74f, 0.35f, -2.28f, 0.42f, 0.055f, 0.14f)

        // 6) Continuous wrap-around crimson-red OLED rear tail light blade + wingtip brake strips
        val red = MeshBuilder()
        red.box(0f, 0.635f, 2.41f, 2.10f, 0.058f, 0.08f)
        red.box(-1.02f, 0.56f, 2.41f, 0.075f, 0.20f, 0.07f)
        red.box(1.02f, 0.56f, 2.41f, 0.075f, 0.20f, 0.07f)
        // High-mounted rear wing trailing-edge red laser strip
        red.box(0f, 1.19f, 2.46f, 1.44f, 0.024f, 0.04f)
        // Endplate rear vertical brake strobes
        red.box(1.265f, 1.08f, 2.54f, 0.032f, 0.28f, 0.035f)
        red.box(-1.265f, 1.08f, 2.54f, 0.032f, 0.28f, 0.035f)

        // 7) Expanding futuristic exhaust energy ring (instanced dynamically behind the car)
        val ring = MeshBuilder()
        ring.torusZ(0f, 0f, 0f, 0.31f, 0.034f, 40, 10)

        return HoverCarMeshes(
            body = GpuMesh.upload(body),
            carbon = GpuMesh.upload(carbon),
            glass = GpuMesh.upload(glass),
            metal = GpuMesh.upload(metal),
            cyanEmissive = GpuMesh.upload(cyan),
            redEmissive = GpuMesh.upload(red),
            exhaustRing = GpuMesh.upload(ring),
        )
    }

    /** Builds stepped supertall cyberpunk skyscraper unit mesh (height ~ 1, width ~ 1, depth ~ 1). */
    fun buildSkyscraperUnit(): GpuMesh {
        val m = MeshBuilder()
        // Lower podium / main glass shaft with clean architectural UV tiling
        m.box(0f, 0.35f, 0f, 1.0f, 0.70f, 1.0f, 1.0f, 2.4f)
        // Mid setback tower tier
        m.box(0f, 0.80f, 0f, 0.76f, 0.24f, 0.76f, 0.8f, 1.1f)
        // Upper crown monolith
        m.box(0f, 0.96f, 0f, 0.52f, 0.14f, 0.52f, 0.6f, 0.6f)
        // Corner vertical structural fins for dramatic silhouettes against the night fog
        m.box(0.49f, 0.42f, 0.49f, 0.08f, 0.84f, 0.08f, 0.2f, 2.0f)
        m.box(-0.49f, 0.42f, 0.49f, 0.08f, 0.84f, 0.08f, 0.2f, 2.0f)
        m.box(0.49f, 0.42f, -0.49f, 0.08f, 0.84f, 0.08f, 0.2f, 2.0f)
        m.box(-0.49f, 0.42f, -0.49f, 0.08f, 0.84f, 0.08f, 0.2f, 2.0f)
        return GpuMesh.upload(m)
    }

    /** Glowing billboard quad (local X width 1, Y height 1, facing +Z). */
    fun buildUnitQuad(): GpuMesh {
        val m = MeshBuilder()
        val a = m.vertex(-0.5f, -0.5f, 0f, 0f, 0f, 1f, 0f, 1f)
        val b = m.vertex(0.5f, -0.5f, 0f, 0f, 0f, 1f, 1f, 1f)
        val c = m.vertex(0.5f, 0.5f, 0f, 0f, 0f, 1f, 1f, 0f)
        val d = m.vertex(-0.5f, 0.5f, 0f, 0f, 0f, 1f, 0f, 0f)
        m.quad(a, b, c, d)
        // Back face too so it reflects/reads from any sweep angle
        val a2 = m.vertex(0.5f, -0.5f, 0f, 0f, 0f, -1f, 0f, 1f)
        val b2 = m.vertex(-0.5f, -0.5f, 0f, 0f, 0f, -1f, 1f, 1f)
        val c2 = m.vertex(-0.5f, 0.5f, 0f, 0f, 0f, -1f, 1f, 0f)
        val d2 = m.vertex(0.5f, 0.5f, 0f, 0f, 0f, -1f, 0f, 0f)
        m.quad(a2, b2, c2, d2)
        return GpuMesh.upload(m)
    }

    /** Unit cube centered at origin with outward normals. */
    fun buildUnitCube(): GpuMesh {
        val m = MeshBuilder()
        m.box(0f, 0f, 0f, 1f, 1f, 1f)
        return GpuMesh.upload(m)
    }

    /** Overhead highway gantry arch spanning the full road width. */
    fun buildGantryArch(): GpuMesh {
        val m = MeshBuilder()
        val halfSpan = TrackSpline.ROAD_HALF_WIDTH + 1.8f
        // Left & right angled support pillars
        m.box(-halfSpan, 6.2f, 0f, 0.95f, 12.4f, 1.15f)
        m.box(halfSpan, 6.2f, 0f, 0.95f, 12.4f, 1.15f)
        // Twin horizontal structural truss beams
        m.box(0f, 12.2f, 0f, halfSpan * 2f + 1.8f, 1.05f, 1.55f)
        m.box(0f, 13.4f, 0f, halfSpan * 2f + 0.8f, 0.45f, 0.90f)
        return GpuMesh.upload(m)
    }

    /** Glowing strip bar spanning underside of gantry arch. */
    fun buildGantryGlowBar(): GpuMesh {
        val m = MeshBuilder()
        val halfSpan = TrackSpline.ROAD_HALF_WIDTH + 0.8f
        m.box(0f, 11.55f, 0f, halfSpan * 2f, 0.16f, 0.28f)
        return GpuMesh.upload(m)
    }

    /** Sleek futuristic streetlamp pole curving over highway shoulder. */
    fun buildStreetlightPole(): GpuMesh {
        val m = MeshBuilder()
        m.box(0f, 4.6f, 0f, 0.28f, 9.2f, 0.34f)
        m.box(1.45f, 9.15f, 0f, 3.2f, 0.22f, 0.28f)
        return GpuMesh.upload(m)
    }

    /** Streetlight LED head emissive bar. */
    fun buildStreetlightHead(): GpuMesh {
        val m = MeshBuilder()
        m.box(2.55f, 9.0f, 0f, 1.25f, 0.12f, 0.42f)
        return GpuMesh.upload(m)
    }

    /** Soft volumetric light cone (apex at top y=1, wide base at y=0). */
    fun buildVolumetricCone(): GpuMesh {
        val m = MeshBuilder()
        m.frustumY(0f, 0f, 1f, 0f, 1.0f, 0.08f, 20)
        return GpuMesh.upload(m)
    }

    /** Streamlined futuristic hover traffic coupe hull. */
    fun buildTrafficBody(): GpuMesh {
        val m = MeshBuilder()
        m.box(0f, 0.48f, 0f, 1.92f, 0.48f, 4.35f)
        m.box(0f, 0.82f, 0.12f, 1.50f, 0.36f, 2.15f)
        return GpuMesh.upload(m)
    }

    /** Fullscreen NDC quad for post-processing passes (bloom, radial motion blur, color grading). */
    fun buildScreenQuad(): GpuMesh {
        val m = MeshBuilder()
        val a = m.vertex(-1f, -1f, 0f, 0f, 0f, 1f, 0f, 0f)
        val b = m.vertex(1f, -1f, 0f, 0f, 0f, 1f, 1f, 0f)
        val c = m.vertex(1f, 1f, 0f, 0f, 0f, 1f, 1f, 1f)
        val d = m.vertex(-1f, 1f, 0f, 0f, 0f, 1f, 0f, 1f)
        m.quad(a, b, c, d)
        return GpuMesh.upload(m)
    }

    /** Jagged multi-ridge alpine mountain peak for PAHAD mode (height ~ 1). */
    fun buildMountainPeak(): GpuMesh {
        val m = MeshBuilder()
        val baseSegs = 10
        val rings = 4
        val ringRadii = floatArrayOf(0.82f, 0.56f, 0.30f, 0.08f)
        val ringY = floatArrayOf(0.0f, 0.38f, 0.72f, 0.96f)
        val apex = m.vertex(0.04f, 1.04f, -0.03f, 0f, 1f, 0f, 0.5f, 1f)
        val grid = Array(rings) { IntArray(baseSegs) }
        for (r in 0 until rings) {
            for (s in 0 until baseSegs) {
                val a = (s.toFloat() / baseSegs) * 2f * PI.toFloat()
                val crag = 0.78f + 0.34f * kotlin.math.abs(sin(a * 2.5f + r * 0.9f))
                val rad = ringRadii[r] * crag
                val px = cos(a) * rad + (if (r > 0) sin(r * 1.4f) * 0.04f else 0f)
                val pz = sin(a) * rad
                val py = ringY[r] + (if (r in 1..2) sin(a * 3f + r) * 0.06f else 0f)
                grid[r][s] = m.vertex(px, py, pz, cos(a) * 0.78f, 0.62f, sin(a) * 0.78f, s.toFloat() / baseSegs, ringY[r])
            }
        }
        for (r in 0 until rings - 1) {
            for (s in 0 until baseSegs) {
                val sn = (s + 1) % baseSegs
                m.quad(grid[r][s], grid[r + 1][s], grid[r + 1][sn], grid[r][sn])
            }
        }
        for (s in 0 until baseSegs) {
            val sn = (s + 1) % baseSegs
            m.tri(grid[rings - 1][s], apex, grid[rings - 1][sn])
        }
        return GpuMesh.upload(m)
    }

    /** Multi-tier tropical rainforest tree for JANGAL mode (trunk + layered broad canopy crowns). */
    fun buildJungleTree(): GpuMesh {
        val m = MeshBuilder()
        // Trunk & slight buttress root flare
        m.frustumY(0f, 0f, 0.56f, 0f, 0.14f, 0.07f, 10)
        // Three broad organic canopy tiers
        m.frustumY(0f, 0.44f, 0.68f, 0f, 0.56f, 0.20f, 12)
        m.frustumY(0.05f, 0.60f, 0.84f, -0.04f, 0.46f, 0.14f, 12)
        m.frustumY(-0.03f, 0.76f, 1.0f, 0.03f, 0.30f, 0.05f, 10)
        return GpuMesh.upload(m)
    }

    /** Sculpted desert sandstone mesa & sweeping dune ridge for RET mode (height ~ 1). */
    fun buildDesertMesa(): GpuMesh {
        val m = MeshBuilder()
        // Wide sloping sand dune base
        m.frustumY(0f, 0f, 0.34f, 0f, 0.96f, 0.58f, 12)
        // Stepped wind-carved sandstone cliff
        m.frustumY(0.02f, 0.32f, 0.72f, -0.02f, 0.55f, 0.46f, 12)
        // Flat wind-eroded plateau cap
        m.frustumY(0.02f, 0.70f, 0.95f, -0.02f, 0.48f, 0.38f, 10)
        m.disc(0.02f, 0.95f, -0.02f, 0.38f, 10, 0f, 1f, 0f)
        return GpuMesh.upload(m)
    }

    /** Curved sweeping wet-highway ribbon segment grid spanning z in [-ahead, +behind]. */
    fun buildRoadGridMesh(segmentsZ: Int = 180, halfWidth: Float = TrackSpline.ROAD_HALF_WIDTH + 1.5f): GpuMesh {
        val m = MeshBuilder()
        for (i in 0..segmentsZ) {
            val v = i.toFloat() / segmentsZ
            // Left and right vertices will be warped dynamically in the shader along TrackSpline!
            m.vertex(-halfWidth, 0f, v, 0f, 1f, 0f, 0f, v)
            m.vertex(halfWidth, 0f, v, 0f, 1f, 0f, 1f, v)
        }
        for (i in 0 until segmentsZ) {
            val a = i * 2
            val b = i * 2 + 1
            val c = (i + 1) * 2 + 1
            val d = (i + 1) * 2
            m.quad(a, b, c, d)
        }
        return GpuMesh.upload(m)
    }
}
