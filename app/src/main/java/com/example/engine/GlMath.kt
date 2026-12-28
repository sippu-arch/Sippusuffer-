package com.example.engine

import android.opengl.Matrix
import kotlin.math.cos
import kotlin.math.sin

object GlMath {
    fun setTransform(
        out: FloatArray,
        tx: Float,
        ty: Float,
        tz: Float,
        yawRad: Float,
        pitchRad: Float,
        rollRad: Float,
        sx: Float = 1f,
        sy: Float = 1f,
        sz: Float = 1f,
    ) {
        val radToDeg = (180.0 / Math.PI).toFloat()
        Matrix.setIdentityM(out, 0)
        Matrix.translateM(out, 0, tx, ty, tz)
        if (yawRad != 0f) Matrix.rotateM(out, 0, yawRad * radToDeg, 0f, 1f, 0f)
        if (pitchRad != 0f) Matrix.rotateM(out, 0, pitchRad * radToDeg, 1f, 0f, 0f)
        if (rollRad != 0f) Matrix.rotateM(out, 0, rollRad * radToDeg, 0f, 0f, 1f)
        if (sx != 1f || sy != 1f || sz != 1f) Matrix.scaleM(out, 0, sx, sy, sz)
    }

    /** Perspective projection matrix with custom vertical FOV degrees. */
    fun setPerspective(
        out: FloatArray,
        fovDeg: Float,
        aspect: Float,
        near: Float,
        far: Float,
    ) {
        Matrix.perspectiveM(out, 0, fovDeg, aspect.coerceAtLeast(0.1f), near, far)
    }

    fun normalize3(x: Float, y: Float, z: Float): FloatArray {
        val len = kotlin.math.sqrt(x * x + y * y + z * z).coerceAtLeast(1e-6f)
        return floatArrayOf(x / len, y / len, z / len)
    }

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun clamp(v: Float, lo: Float, hi: Float): Float = if (v < lo) lo else if (v > hi) hi else v

    fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = clamp((x - edge0) / (edge1 - edge0), 0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** Deterministic fast hash returning [0, 1). */
    fun hash(seed: Int): Float {
        var x = seed * 374761393 + 668265263
        x = (x xor (x ushr 13)) * 1274126177
        x = x xor (x ushr 16)
        return ((x and 0x7FFFFFFF).toDouble() / 0x7FFFFFFF.toDouble()).toFloat()
    }

    fun rotateY(x: Float, z: Float, rad: Float): Pair<Float, Float> {
        val c = cos(rad)
        val s = sin(rad)
        return Pair(x * c + z * s, -x * s + z * c)
    }
}
