package io.github.ih8legal.hearthsounds.cards

/**
 * The graphics calls the painters make, under the names OpenGL ES 3 uses.
 * Android talks to GLES. The website talks to the page's one WebGL 2 context.
 * More calls are added as the painters move here. The numbers are the same on both.
 */
expect object Gl {
    val GL_NO_ERROR: Int
    val GL_VERTEX_SHADER: Int
    val GL_FRAGMENT_SHADER: Int
    val GL_COMPILE_STATUS: Int
    val GL_LINK_STATUS: Int

    fun glGetError(): Int
    fun glCreateProgram(): Int
    fun glCreateShader(type: Int): Int
    fun glShaderSource(shader: Int, source: String)
    fun glCompileShader(shader: Int)
    fun glGetShaderiv(shader: Int, pname: Int, params: IntArray, offset: Int)
    fun glGetShaderInfoLog(shader: Int): String
    fun glAttachShader(program: Int, shader: Int)
    fun glDeleteShader(shader: Int)
    fun glLinkProgram(program: Int)
    fun glGetProgramiv(program: Int, pname: Int, params: IntArray, offset: Int)
    fun glGetProgramInfoLog(program: Int): String
}
