package io.github.ih8legal.hearthsounds.cards

fun checkGl() {
    val error = Gl.glGetError()
    check(error == Gl.GL_NO_ERROR) { "OpenGL error $error" }
}

/** Builds a program from its two parts. */
fun glProgram(
    vertex: String,
    fragment: String,
): Int {
    val program = Gl.glCreateProgram()
    val state = IntArray(1)
    for ((kind, source) in listOf(Gl.GL_VERTEX_SHADER to vertex, Gl.GL_FRAGMENT_SHADER to fragment)) {
        val shader = Gl.glCreateShader(kind)
        Gl.glShaderSource(shader, source)
        Gl.glCompileShader(shader)
        Gl.glGetShaderiv(shader, Gl.GL_COMPILE_STATUS, state, 0)
        check(state[0] != 0) { "A program for OpenGL doesn't compile: ${Gl.glGetShaderInfoLog(shader)}" }
        Gl.glAttachShader(program, shader)
        Gl.glDeleteShader(shader) // It stays as long as the program needs it.
    }
    Gl.glLinkProgram(program)
    Gl.glGetProgramiv(program, Gl.GL_LINK_STATUS, state, 0)
    check(state[0] != 0) { "A program for OpenGL doesn't link: ${Gl.glGetProgramInfoLog(program)}" }
    return program
}

/** One number from the functions that make names for new things. */
inline fun glName(make: (Int, IntArray, Int) -> Unit): Int = IntArray(1).also { make(1, it, 0) }[0]
