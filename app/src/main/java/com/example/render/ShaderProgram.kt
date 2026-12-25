package com.example.render

import android.opengl.GLES20
import android.util.Log

/**
 * Null-safe OpenGL ES 2.0 shader compiler/linker wrapper.
 */
class ShaderProgram(vertexSource: String, fragmentSource: String) {
    val programId: Int

    init {
        val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        programId = linkProgram(vertexShader, fragmentShader)
        if (vertexShader != 0) GLES20.glDeleteShader(vertexShader)
        if (fragmentShader != 0) GLES20.glDeleteShader(fragmentShader)
    }

    fun use() {
        if (programId != 0) {
            GLES20.glUseProgram(programId)
        }
    }

    fun attrib(name: String): Int =
        if (programId != 0) GLES20.glGetAttribLocation(programId, name) else -1

    fun uniform(name: String): Int =
        if (programId != 0) GLES20.glGetUniformLocation(programId, name) else -1

    fun delete() {
        if (programId != 0) {
            GLES20.glDeleteProgram(programId)
        }
    }

    companion object {
        private const val TAG = "ShaderProgram"

        private fun compileShader(type: Int, source: String): Int {
            val shader = GLES20.glCreateShader(type)
            if (shader == 0) return 0
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            val status = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
            if (status[0] == 0) {
                Log.e(TAG, "Shader compile error: ${GLES20.glGetShaderInfoLog(shader)}")
                GLES20.glDeleteShader(shader)
                return 0
            }
            return shader
        }

        private fun linkProgram(vertexShader: Int, fragmentShader: Int): Int {
            if (vertexShader == 0 || fragmentShader == 0) return 0
            val program = GLES20.glCreateProgram()
            if (program == 0) return 0
            GLES20.glAttachShader(program, vertexShader)
            GLES20.glAttachShader(program, fragmentShader)
            GLES20.glLinkProgram(program)
            val status = IntArray(1)
            GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
            if (status[0] == 0) {
                Log.e(TAG, "Program link error: ${GLES20.glGetProgramInfoLog(program)}")
                GLES20.glDeleteProgram(program)
                return 0
            }
            return program
        }
    }
}
