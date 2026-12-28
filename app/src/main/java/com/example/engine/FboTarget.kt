package com.example.engine

import android.opengl.GLES30

class FboTarget(
    val width: Int,
    val height: Int,
    val useHalfFloat: Boolean,
    withDepth: Boolean,
) {
    val fboId: Int
    val colorTex: Int
    private val depthRbo: Int

    init {
        val fbos = IntArray(1)
        GLES30.glGenFramebuffers(1, fbos, 0)
        fboId = fbos[0]
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)

        val texs = IntArray(1)
        GLES30.glGenTextures(1, texs, 0)
        colorTex = texs[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, colorTex)
        val internalFmt = if (useHalfFloat) GLES30.GL_RGBA16F else GLES30.GL_RGBA8
        val dataType = if (useHalfFloat) GLES30.GL_HALF_FLOAT else GLES30.GL_UNSIGNED_BYTE
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D,
            0,
            internalFmt,
            width,
            height,
            0,
            GLES30.GL_RGBA,
            dataType,
            null,
        )
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glFramebufferTexture2D(
            GLES30.GL_FRAMEBUFFER,
            GLES30.GL_COLOR_ATTACHMENT0,
            GLES30.GL_TEXTURE_2D,
            colorTex,
            0,
        )

        if (withDepth) {
            val rbos = IntArray(1)
            GLES30.glGenRenderbuffers(1, rbos, 0)
            depthRbo = rbos[0]
            GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, depthRbo)
            GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT24, width, height)
            GLES30.glFramebufferRenderbuffer(
                GLES30.GL_FRAMEBUFFER,
                GLES30.GL_DEPTH_ATTACHMENT,
                GLES30.GL_RENDERBUFFER,
                depthRbo,
            )
        } else {
            depthRbo = 0
        }

        val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        if (status != GLES30.GL_FRAMEBUFFER_COMPLETE) {
            release()
            throw IllegalStateException("FBO incomplete: status=0x${Integer.toHexString(status)} halfFloat=$useHalfFloat")
        }
    }

    fun bind() {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fboId)
        GLES30.glViewport(0, 0, width, height)
    }

    fun release() {
        if (colorTex != 0) GLES30.glDeleteTextures(1, intArrayOf(colorTex), 0)
        if (depthRbo != 0) GLES30.glDeleteRenderbuffers(1, intArrayOf(depthRbo), 0)
        if (fboId != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(fboId), 0)
    }

    companion object {
        fun createSafe(width: Int, height: Int, preferHdr: Boolean, withDepth: Boolean): FboTarget {
            val w = width.coerceAtLeast(16)
            val h = height.coerceAtLeast(16)
            if (preferHdr) {
                try {
                    return FboTarget(w, h, useHalfFloat = true, withDepth = withDepth)
                } catch (_: Throwable) {
                    // Graceful fallback to RGBA8 on GPUs without half-float render target support
                }
            }
            return FboTarget(w, h, useHalfFloat = false, withDepth = withDepth)
        }
    }
}
