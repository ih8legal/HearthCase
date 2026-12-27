@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.ih8legal.hearthsounds.cards

import org.khronos.webgl.WebGLProgram
import org.khronos.webgl.WebGLRenderingContext
import org.khronos.webgl.WebGLShader

/**
 * Names the page's WebGL objects with the numbers the painters already use.
 * Kotlin's bindings call this [WebGLRenderingContext] even when the browser made it with "webgl2".
 * There is one context for the whole page, the same one Compose draws with.
 */
object WebGl {
    var context: WebGLRenderingContext? = null
}

private val shaders = HashMap<Int, WebGLShader>()
private val programs = HashMap<Int, WebGLProgram>()
private var nextName = 1

private fun context(): WebGLRenderingContext = WebGl.context ?: error("WebGL 2 isn't available")

private fun fresh(): Int = nextName++

private fun flag(value: Any?): Int = if (value == null || value == false || value.toString() == "false") 0 else 1

actual object Gl {
    actual val GL_NO_ERROR: Int = 0
    actual val GL_VERTEX_SHADER: Int = 0x8B31
    actual val GL_FRAGMENT_SHADER: Int = 0x8B30
    actual val GL_COMPILE_STATUS: Int = 0x8B81
    actual val GL_LINK_STATUS: Int = 0x8B82

    actual fun glGetError(): Int = context().getError()

    actual fun glCreateProgram(): Int {
        val program = context().createProgram() ?: error("WebGL could not make a program")
        return fresh().also { programs[it] = program }
    }

    actual fun glCreateShader(type: Int): Int {
        val shader = context().createShader(type) ?: error("WebGL could not make a shader")
        return fresh().also { shaders[it] = shader }
    }

    actual fun glShaderSource(shader: Int, source: String) {
        context().shaderSource(shaders.getValue(shader), source)
    }

    actual fun glCompileShader(shader: Int) {
        context().compileShader(shaders.getValue(shader))
    }

    actual fun glGetShaderiv(shader: Int, pname: Int, params: IntArray, offset: Int) {
        params[offset] = flag(context().getShaderParameter(shaders.getValue(shader), pname))
    }

    actual fun glGetShaderInfoLog(shader: Int): String = context().getShaderInfoLog(shaders.getValue(shader)).orEmpty()

    actual fun glAttachShader(program: Int, shader: Int) {
        context().attachShader(programs.getValue(program), shaders.getValue(shader))
    }

    actual fun glDeleteShader(shader: Int) {
        shaders.remove(shader)?.let { context().deleteShader(it) }
    }

    actual fun glLinkProgram(program: Int) {
        context().linkProgram(programs.getValue(program))
    }

    actual fun glGetProgramiv(program: Int, pname: Int, params: IntArray, offset: Int) {
        params[offset] = flag(context().getProgramParameter(programs.getValue(program), pname))
    }

    actual fun glGetProgramInfoLog(program: Int): String = context().getProgramInfoLog(programs.getValue(program)).orEmpty()
}
