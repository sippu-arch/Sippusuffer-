package com.example.engine

import android.opengl.GLES30
import android.util.Log

class GlProgram(vertexSrc: String, fragmentSrc: String, private val name: String) {
    val id: Int
    private val uniformCache = HashMap<String, Int>(32)

    init {
        val vs = compile(GLES30.GL_VERTEX_SHADER, vertexSrc, "$name.vert")
        val fs = compile(GLES30.GL_FRAGMENT_SHADER, fragmentSrc, "$name.frag")
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        val linkStatus = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            val log = GLES30.glGetProgramInfoLog(prog)
            Log.e("GlProgram", "Link failed for $name: $log")
            GLES30.glDeleteProgram(prog)
            throw RuntimeException("Shader link failed for $name: $log")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        id = prog
    }

    fun use() {
        GLES30.glUseProgram(id)
    }

    private fun loc(name: String): Int {
        return uniformCache.getOrPut(name) { GLES30.glGetUniformLocation(id, name) }
    }

    fun setMat4(name: String, m: FloatArray) {
        val l = loc(name)
        if (l >= 0) GLES30.glUniformMatrix4fv(l, 1, false, m, 0)
    }

    fun setVec3(name: String, x: Float, y: Float, z: Float) {
        val l = loc(name)
        if (l >= 0) GLES30.glUniform3f(l, x, y, z)
    }

    fun setVec2(name: String, x: Float, y: Float) {
        val l = loc(name)
        if (l >= 0) GLES30.glUniform2f(l, x, y)
    }

    fun setVec4(name: String, x: Float, y: Float, z: Float, w: Float) {
        val l = loc(name)
        if (l >= 0) GLES30.glUniform4f(l, x, y, z, w)
    }

    fun setFloat(name: String, v: Float) {
        val l = loc(name)
        if (l >= 0) GLES30.glUniform1f(l, v)
    }

    fun setInt(name: String, v: Int) {
        val l = loc(name)
        if (l >= 0) GLES30.glUniform1i(l, v)
    }

    companion object {
        private fun compile(type: Int, src: String, label: String): Int {
            val shader = GLES30.glCreateShader(type)
            GLES30.glShaderSource(shader, src)
            GLES30.glCompileShader(shader)
            val status = IntArray(1)
            GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
            if (status[0] == 0) {
                val log = GLES30.glGetShaderInfoLog(shader)
                Log.e("GlProgram", "Compile failed for $label:\n$log")
                GLES30.glDeleteShader(shader)
                throw RuntimeException("Shader compile failed for $label: $log")
            }
            return shader
        }
    }
}
