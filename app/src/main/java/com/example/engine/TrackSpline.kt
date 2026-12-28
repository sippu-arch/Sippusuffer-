package com.example.engine

import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sin

/**
 * Continuous sweeping cyberpunk highway spline running along -Z with exact y = 0 deck plane
 * so planar reflections across the rain-slicked highway remain mathematically exact.
 */
object TrackSpline {
    const val ROAD_HALF_WIDTH = 13.5f

    private const val FREQ_A = 0.0082
    private const val AMP_A = 26.0
    private const val FREQ_B = 0.0175
    private const val AMP_B = 11.5

    /** Road center X at world Z (car travels toward negative Z). */
    fun centerX(z: Float): Float {
        val zd = z.toDouble()
        return (sin(zd * FREQ_A) * AMP_A + sin(zd * FREQ_B + 1.1) * AMP_B).toFloat()
    }

    /** First derivative dX/dZ. */
    fun dXdZ(z: Float): Float {
        val zd = z.toDouble()
        return (cos(zd * FREQ_A) * AMP_A * FREQ_A +
            cos(zd * FREQ_B + 1.1) * AMP_B * FREQ_B).toFloat()
    }

    /** Second derivative d²X/dZ² for dynamic car banking roll and camera lag. */
    fun curvature(z: Float): Float {
        val zd = z.toDouble()
        return (-sin(zd * FREQ_A) * AMP_A * FREQ_A * FREQ_A -
            sin(zd * FREQ_B + 1.1) * AMP_B * FREQ_B * FREQ_B).toFloat()
    }

    /**
     * Forward heading yaw angle in radians around +Y axis such that local -Z faces along road forward.
     * For OpenGL right-handed Y-up: rotating local forward (0, 0, -1) by yaw around +Y yields (-sin(yaw), 0, -cos(yaw)).
     * Matching tangent (-dX/dZ, 0, -1) gives yaw = atan(dX/dZ).
     */
    fun headingYawRad(z: Float): Float = atan(dXdZ(z))

    /** Unit right vector perpendicular to highway forward tangent on XZ plane. */
    fun rightX(z: Float): Float {
        val yaw = headingYawRad(z)
        return cos(yaw)
    }

    fun rightZ(z: Float): Float {
        val yaw = headingYawRad(z)
        return -sin(yaw)
    }
}
