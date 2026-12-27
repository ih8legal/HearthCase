package io.github.ih8legal.hearthsounds.cards

import android.opengl.GLES30

actual object Gl {
    actual val GL_NO_ERROR: Int = GLES30.GL_NO_ERROR
    actual val GL_VERTEX_SHADER: Int = GLES30.GL_VERTEX_SHADER
    actual val GL_FRAGMENT_SHADER: Int = GLES30.GL_FRAGMENT_SHADER
    actual val GL_COMPILE_STATUS: Int = GLES30.GL_COMPILE_STATUS
    actual val GL_LINK_STATUS: Int = GLES30.GL_LINK_STATUS

    actual fun glGetError(): Int = GLES30.glGetError()
    actual fun glCreateProgram(): Int = GLES30.glCreateProgram()
    actual fun glCreateShader(type: Int): Int = GLES30.glCreateShader(type)
    actual fun glShaderSource(shader: Int, source: String) = GLES30.glShaderSource(shader, source)
    actual fun glCompileShader(shader: Int) = GLES30.glCompileShader(shader)

    actual fun glGetShaderiv(shader: Int, pname: Int, params: IntArray, offset: Int) =
        GLES30.glGetShaderiv(shader, pname, params, offset)

    actual fun glGetShaderInfoLog(shader: Int): String = GLES30.glGetShaderInfoLog(shader)
    actual fun glAttachShader(program: Int, shader: Int) = GLES30.glAttachShader(program, shader)
    actual fun glDeleteShader(shader: Int) = GLES30.glDeleteShader(shader)
    actual fun glLinkProgram(program: Int) = GLES30.glLinkProgram(program)

    actual fun glGetProgramiv(program: Int, pname: Int, params: IntArray, offset: Int) =
        GLES30.glGetProgramiv(program, pname, params, offset)

    actual fun glGetProgramInfoLog(program: Int): String = GLES30.glGetProgramInfoLog(program)
}
