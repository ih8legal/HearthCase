@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.ih8legal.hearthsounds.cards

import kotlin.js.JsAny
import org.khronos.webgl.Float32Array
import org.khronos.webgl.Uint8Array
import org.khronos.webgl.WebGLBuffer
import org.khronos.webgl.WebGLFramebuffer
import org.khronos.webgl.WebGLProgram
import org.khronos.webgl.WebGLRenderbuffer
import org.khronos.webgl.WebGLRenderingContext
import org.khronos.webgl.WebGLShader
import org.khronos.webgl.WebGLTexture
import org.khronos.webgl.WebGLUniformLocation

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
private val uniforms = HashMap<Int, WebGLUniformLocation>()
private val textureObjects = HashMap<Int, WebGLTexture>()
private val bufferObjects = HashMap<Int, WebGLBuffer>()
private val frameObjects = HashMap<Int, WebGLFramebuffer>()
private val renderbufferObjects = HashMap<Int, WebGLRenderbuffer>()
private val arrayObjects = HashMap<Int, JsAny>()
private var nextName = 1

private fun context(): WebGLRenderingContext = WebGl.context ?: error("WebGL 2 isn't available")

private fun fresh(): Int = nextName++

private fun <T> keep(into: HashMap<Int, T>, value: T?): Int {
    val made = value ?: error("WebGL could not make that")
    return fresh().also { into[it] = made }
}

/** Gives a framebuffer that Compose has made a number too, for as long as [block] runs. */
internal fun <T> named(
    frame: WebGLFramebuffer,
    block: (Int) -> T,
): T {
    val name = keep(frameObjects, frame)
    try {
        return block(name)
    } finally {
        frameObjects.remove(name)
    }
}

private fun <T> take(from: HashMap<Int, T>, names: IntArray, offset: Int, count: Int, drop: (T) -> Unit) {
    for (i in 0 until count) {
        val name = names[offset + i]
        if (name != 0) from.remove(name)?.let(drop)
    }
}

/** WebGL gives back true, false, or a number. GLES always wants a number. */
@JsFun("(v) => { if (v === true) return 1; if (!v) return 0; return v | 0 }")
private external fun jsNumber(value: JsAny?): Int

@JsFun("(gl, shader, pname) => gl.getShaderParameter(shader, pname)")
private external fun jsShaderParam(gl: WebGLRenderingContext, shader: WebGLShader, pname: Int): JsAny?

@JsFun("(gl, program, pname) => gl.getProgramParameter(program, pname)")
private external fun jsProgramParam(gl: WebGLRenderingContext, program: WebGLProgram, pname: Int): JsAny?

@JsFun("(gl) => gl.createVertexArray()")
private external fun jsCreateVertexArray(gl: WebGLRenderingContext): JsAny?

@JsFun("(gl, array) => gl.bindVertexArray(array)")
private external fun jsBindVertexArray(gl: WebGLRenderingContext, array: JsAny?)

@JsFun("(gl, array) => gl.deleteVertexArray(array)")
private external fun jsDeleteVertexArray(gl: WebGLRenderingContext, array: JsAny?)

@JsFun("(gl, target, levels, internalformat, width, height) => gl.texStorage2D(target, levels, internalformat, width, height)")
private external fun jsTexStorage2D(gl: WebGLRenderingContext, target: Int, levels: Int, internalformat: Int, width: Int, height: Int)

@JsFun("(gl) => gl.getParameter(0x8D57) | 0")
private external fun jsMaxSamples(gl: WebGLRenderingContext): Int

@JsFun("(gl, target, samples, internalformat, width, height) => gl.renderbufferStorageMultisample(target, samples, internalformat, width, height)")
private external fun jsRenderbufferStorageMultisample(
    gl: WebGLRenderingContext,
    target: Int,
    samples: Int,
    internalformat: Int,
    width: Int,
    height: Int,
)

@JsFun(
    "(gl, srcX0, srcY0, srcX1, srcY1, dstX0, dstY0, dstX1, dstY1, mask, filter) => gl.blitFramebuffer(srcX0, srcY0, srcX1, srcY1, dstX0, dstY0, dstX1, dstY1, mask, filter)",
)
private external fun jsBlitFramebuffer(
    gl: WebGLRenderingContext,
    srcX0: Int,
    srcY0: Int,
    srcX1: Int,
    srcY1: Int,
    dstX0: Int,
    dstY0: Int,
    dstX1: Int,
    dstY1: Int,
    mask: Int,
    filter: Int,
)

@JsFun("(gl, target, csv) => gl.invalidateFramebuffer(target, csv.length ? csv.split(',').map(Number) : [])")
private external fun jsInvalidateFramebuffer(gl: WebGLRenderingContext, target: Int, csv: String)

/** One trip across, instead of one call per byte. Chars stay in 0..255. */
@JsFun("(s) => { const u = new Uint8Array(s.length); for (let i = 0; i < s.length; i++) u[i] = s.charCodeAt(i) & 255; return u }")
private external fun jsBytes(latin1: String): Uint8Array

@JsFun(
    "(u) => { let s = ''; const n = 0x8000; for (let i = 0; i < u.length; i += n) { const part = u.subarray(i, Math.min(i + n, u.length)); s += String.fromCharCode.apply(null, part); } return s }",
)
private external fun jsLatin1(bytes: Uint8Array): String

private fun bytesOf(data: ByteArray): Uint8Array = jsBytes(CharArray(data.size) { (data[it].toInt() and 0xff).toChar() }.concatToString())

private fun copyOut(from: Uint8Array, into: ByteArray) {
    val text = jsLatin1(from)
    val n = minOf(text.length, into.size)
    for (i in 0 until n) into[i] = text[i].code.toByte()
}

@JsFun("(n) => new Float32Array(n)")
private external fun jsFloat32(count: Int): Float32Array

@JsFun("(a, i, v) => { a[i] = v }")
private external fun jsSetFloat(array: Float32Array, index: Int, value: Float)

private fun vector(values: FloatArray, offset: Int, count: Int): Float32Array {
    val out = jsFloat32(count)
    for (i in 0 until count) jsSetFloat(out, i, values[offset + i])
    return out
}

private fun newTexture(gl: WebGLRenderingContext): Int = keep(textureObjects, gl.createTexture())

private fun uniform(location: Int): WebGLUniformLocation? = uniforms[location]

actual object Gl {
    actual val GL_NO_ERROR: Int = 0
    actual val GL_VERTEX_SHADER: Int = 0x8B31
    actual val GL_FRAGMENT_SHADER: Int = 0x8B30
    actual val GL_COMPILE_STATUS: Int = 0x8B81
    actual val GL_LINK_STATUS: Int = 0x8B82
    actual val GL_ACTIVE_UNIFORMS: Int = 0x8B86
    actual val GL_FLOAT_VEC2: Int = 0x8B50
    actual val GL_FLOAT_VEC3: Int = 0x8B51
    actual val GL_FLOAT_VEC4: Int = 0x8B52

    actual val GL_TEXTURE_2D: Int = 0x0DE1
    actual val GL_TEXTURE0: Int = 0x84C0
    actual val GL_TEXTURE_WRAP_S: Int = 0x2802
    actual val GL_TEXTURE_WRAP_T: Int = 0x2803
    actual val GL_TEXTURE_MIN_FILTER: Int = 0x2801
    actual val GL_TEXTURE_MAG_FILTER: Int = 0x2800
    actual val GL_REPEAT: Int = 0x2901
    actual val GL_CLAMP_TO_EDGE: Int = 0x812F
    actual val GL_LINEAR: Int = 0x2601
    actual val GL_LINEAR_MIPMAP_LINEAR: Int = 0x2703
    actual val GL_NEAREST: Int = 0x2600
    actual val GL_RGBA: Int = 0x1908
    actual val GL_RGBA8: Int = 0x8058
    actual val GL_RGB8: Int = 0x8051
    actual val GL_UNSIGNED_BYTE: Int = 0x1401
    actual val GL_UNSIGNED_SHORT: Int = 0x1403
    actual val GL_UNSIGNED_INT: Int = 0x1405
    actual val GL_FLOAT: Int = 0x1406
    actual val GL_HALF_FLOAT: Int = 0x140B

    actual val GL_ARRAY_BUFFER: Int = 0x8892
    actual val GL_ELEMENT_ARRAY_BUFFER: Int = 0x8893
    actual val GL_STATIC_DRAW: Int = 0x88E4
    actual val GL_STREAM_DRAW: Int = 0x88E0

    actual val GL_FRAMEBUFFER: Int = 0x8D40
    actual val GL_READ_FRAMEBUFFER: Int = 0x8CA8
    actual val GL_DRAW_FRAMEBUFFER: Int = 0x8CA9
    actual val GL_RENDERBUFFER: Int = 0x8D41
    actual val GL_COLOR_ATTACHMENT0: Int = 0x8CE0
    actual val GL_DEPTH_ATTACHMENT: Int = 0x8D00
    actual val GL_DEPTH_COMPONENT16: Int = 0x81A5
    actual val GL_DEPTH_COMPONENT24: Int = 0x81A6
    actual val GL_FRAMEBUFFER_COMPLETE: Int = 0x8CD5
    actual val GL_COLOR_BUFFER_BIT: Int = 0x4000
    actual val GL_DEPTH_BUFFER_BIT: Int = 0x0100

    actual val GL_TRIANGLES: Int = 0x0004
    actual val GL_DEPTH_TEST: Int = 0x0B71
    actual val GL_BLEND: Int = 0x0BE2
    actual val GL_CULL_FACE: Int = 0x0B44
    actual val GL_SCISSOR_TEST: Int = 0x0C11
    actual val GL_STENCIL_TEST: Int = 0x0B90
    actual val GL_STENCIL_BUFFER_BIT: Int = 0x0400
    actual val GL_ALWAYS: Int = 0x0207
    actual val GL_EQUAL: Int = 0x0202
    actual val GL_KEEP: Int = 0x1E00
    actual val GL_REPLACE: Int = 0x1E01
    actual val GL_FRONT: Int = 0x0404
    actual val GL_BACK: Int = 0x0405
    actual val GL_CW: Int = 0x0900
    actual val GL_LEQUAL: Int = 0x0203
    actual val GL_ONE: Int = 1
    actual val GL_ZERO: Int = 0
    actual val GL_SRC_ALPHA: Int = 0x0302
    actual val GL_ONE_MINUS_SRC_ALPHA: Int = 0x0303
    actual val GL_DST_COLOR: Int = 0x0306
    actual val GL_SRC_COLOR: Int = 0x0300
    actual val GL_ONE_MINUS_DST_COLOR: Int = 0x0307
    actual val GL_ONE_MINUS_SRC_COLOR: Int = 0x0301
    actual val GL_DST_ALPHA: Int = 0x0304
    actual val GL_ONE_MINUS_DST_ALPHA: Int = 0x0305
    actual val GL_SRC_ALPHA_SATURATE: Int = 0x0308

    actual fun glGetError(): Int = context().getError()

    actual fun glCreateProgram(): Int = keep(programs, context().createProgram())

    actual fun glCreateShader(type: Int): Int = keep(shaders, context().createShader(type))

    actual fun glShaderSource(shader: Int, source: String) = context().shaderSource(shaders.getValue(shader), source)

    actual fun glCompileShader(shader: Int) = context().compileShader(shaders.getValue(shader))

    actual fun glGetShaderiv(shader: Int, pname: Int, params: IntArray, offset: Int) {
        params[offset] = jsNumber(jsShaderParam(context(), shaders.getValue(shader), pname))
    }

    actual fun glGetShaderInfoLog(shader: Int): String = context().getShaderInfoLog(shaders.getValue(shader)).orEmpty()

    actual fun glAttachShader(program: Int, shader: Int) = context().attachShader(programs.getValue(program), shaders.getValue(shader))

    actual fun glDeleteShader(shader: Int) {
        shaders.remove(shader)?.let { context().deleteShader(it) }
    }

    actual fun glDeleteProgram(program: Int) {
        programs.remove(program)?.let { context().deleteProgram(it) }
    }

    actual fun glLinkProgram(program: Int) = context().linkProgram(programs.getValue(program))

    actual fun glGetProgramiv(program: Int, pname: Int, params: IntArray, offset: Int) {
        params[offset] = jsNumber(jsProgramParam(context(), programs.getValue(program), pname))
    }

    actual fun glGetProgramInfoLog(program: Int): String = context().getProgramInfoLog(programs.getValue(program)).orEmpty()

    actual fun glUseProgram(program: Int) = context().useProgram(if (program == 0) null else programs[program])

    actual fun glGetUniformLocation(program: Int, name: String): Int {
        val found = context().getUniformLocation(programs.getValue(program), name) ?: return -1
        return fresh().also { uniforms[it] = found }
    }

    actual fun glGetActiveUniform(
        program: Int,
        index: Int,
        size: IntArray,
        sizeOffset: Int,
        type: IntArray,
        typeOffset: Int,
    ): String {
        val info = context().getActiveUniform(programs.getValue(program), index) ?: return ""
        size[sizeOffset] = info.size
        type[typeOffset] = info.type
        return info.name
    }

    actual fun glUniform1i(location: Int, x: Int) = context().uniform1i(uniform(location), x)

    actual fun glUniform2i(location: Int, x: Int, y: Int) = context().uniform2i(uniform(location), x, y)

    actual fun glUniform4i(location: Int, x: Int, y: Int, z: Int, w: Int) = context().uniform4i(uniform(location), x, y, z, w)

    actual fun glUniform1f(location: Int, x: Float) = context().uniform1f(uniform(location), x)

    actual fun glUniform4f(location: Int, x: Float, y: Float, z: Float, w: Float) = context().uniform4f(uniform(location), x, y, z, w)

    actual fun glUniform1fv(location: Int, count: Int, values: FloatArray, offset: Int) =
        context().uniform1fv(uniform(location), vector(values, offset, count))

    actual fun glUniform2fv(location: Int, count: Int, values: FloatArray, offset: Int) =
        context().uniform2fv(uniform(location), vector(values, offset, count * 2))

    actual fun glUniform3fv(location: Int, count: Int, values: FloatArray, offset: Int) =
        context().uniform3fv(uniform(location), vector(values, offset, count * 3))

    actual fun glUniform4fv(location: Int, count: Int, values: FloatArray, offset: Int) =
        context().uniform4fv(uniform(location), vector(values, offset, count * 4))

    actual fun glGenTextures(n: Int, textures: IntArray, offset: Int) {
        val gl = context()
        for (i in 0 until n) textures[offset + i] = newTexture(gl)
    }

    actual fun glBindTexture(target: Int, texture: Int) = context().bindTexture(target, if (texture == 0) null else textureObjects[texture])

    actual fun glTexParameteri(target: Int, pname: Int, param: Int) = context().texParameteri(target, pname, param)

    actual fun glTexImage2D(
        target: Int,
        level: Int,
        internalformat: Int,
        width: Int,
        height: Int,
        border: Int,
        format: Int,
        type: Int,
        pixels: ByteArray,
    ) = context().texImage2D(target, level, internalformat, width, height, border, format, type, bytesOf(pixels))

    actual fun glTexStorage2D(target: Int, levels: Int, internalformat: Int, width: Int, height: Int) =
        jsTexStorage2D(context(), target, levels, internalformat, width, height)

    actual fun glGenerateMipmap(target: Int) = context().generateMipmap(target)

    actual fun glDeleteTextures(n: Int, textures: IntArray, offset: Int) = take(textureObjects, textures, offset, n) { context().deleteTexture(it) }

    actual fun glActiveTexture(texture: Int) = context().activeTexture(texture)

    actual fun glGenBuffers(n: Int, buffers: IntArray, offset: Int) {
        val gl = context()
        for (i in 0 until n) buffers[offset + i] = keep(bufferObjects, gl.createBuffer())
    }

    actual fun glBindBuffer(target: Int, buffer: Int) = context().bindBuffer(target, if (buffer == 0) null else bufferObjects[buffer])

    actual fun glBufferData(target: Int, data: ByteArray, usage: Int) = context().bufferData(target, bytesOf(data), usage)

    actual fun glDeleteBuffers(n: Int, buffers: IntArray, offset: Int) = take(bufferObjects, buffers, offset, n) { context().deleteBuffer(it) }

    actual fun glGenVertexArrays(n: Int, arrays: IntArray, offset: Int) {
        val gl = context()
        for (i in 0 until n) arrays[offset + i] = keep(arrayObjects, jsCreateVertexArray(gl))
    }

    actual fun glBindVertexArray(array: Int) = jsBindVertexArray(context(), if (array == 0) null else arrayObjects[array])

    actual fun glDeleteVertexArrays(n: Int, arrays: IntArray, offset: Int) = take(arrayObjects, arrays, offset, n) { jsDeleteVertexArray(context(), it) }

    actual fun glEnableVertexAttribArray(index: Int) = context().enableVertexAttribArray(index)

    actual fun glVertexAttribPointer(index: Int, size: Int, type: Int, normalized: Boolean, stride: Int, offset: Int) =
        context().vertexAttribPointer(index, size, type, normalized, stride, offset)

    actual fun glVertexAttrib4f(index: Int, x: Float, y: Float, z: Float, w: Float) = context().vertexAttrib4f(index, x, y, z, w)

    actual fun glGenFramebuffers(n: Int, framebuffers: IntArray, offset: Int) {
        val gl = context()
        for (i in 0 until n) framebuffers[offset + i] = keep(frameObjects, gl.createFramebuffer())
    }

    actual fun glBindFramebuffer(target: Int, framebuffer: Int) =
        context().bindFramebuffer(target, if (framebuffer == 0) null else frameObjects[framebuffer])

    actual fun glDeleteFramebuffers(n: Int, framebuffers: IntArray, offset: Int) = take(frameObjects, framebuffers, offset, n) { context().deleteFramebuffer(it) }

    actual fun glCheckFramebufferStatus(target: Int): Int = context().checkFramebufferStatus(target)

    actual fun glFramebufferTexture2D(target: Int, attachment: Int, textarget: Int, texture: Int, level: Int) =
        context().framebufferTexture2D(target, attachment, textarget, if (texture == 0) null else textureObjects[texture], level)

    actual fun glFramebufferRenderbuffer(target: Int, attachment: Int, renderbuffertarget: Int, renderbuffer: Int) =
        context().framebufferRenderbuffer(target, attachment, renderbuffertarget, if (renderbuffer == 0) null else renderbufferObjects[renderbuffer])

    actual fun glBlitFramebuffer(
        srcX0: Int,
        srcY0: Int,
        srcX1: Int,
        srcY1: Int,
        dstX0: Int,
        dstY0: Int,
        dstX1: Int,
        dstY1: Int,
        mask: Int,
        filter: Int,
    ) = jsBlitFramebuffer(context(), srcX0, srcY0, srcX1, srcY1, dstX0, dstY0, dstX1, dstY1, mask, filter)

    actual fun glInvalidateFramebuffer(target: Int, count: Int, attachments: IntArray, offset: Int) {
        val csv = (0 until count).joinToString(",") { attachments[offset + it].toString() }
        jsInvalidateFramebuffer(context(), target, csv)
    }

    actual fun glGenRenderbuffers(n: Int, renderbuffers: IntArray, offset: Int) {
        val gl = context()
        for (i in 0 until n) renderbuffers[offset + i] = keep(renderbufferObjects, gl.createRenderbuffer())
    }

    actual fun glBindRenderbuffer(target: Int, renderbuffer: Int) =
        context().bindRenderbuffer(target, if (renderbuffer == 0) null else renderbufferObjects[renderbuffer])

    actual fun glRenderbufferStorage(target: Int, internalformat: Int, width: Int, height: Int) =
        context().renderbufferStorage(target, internalformat, width, height)

    actual fun glRenderbufferStorageMultisample(target: Int, samples: Int, internalformat: Int, width: Int, height: Int) {
        val gl = context()
        // WebGL rejects zero samples. GLES treats that as one copy, which is renderbufferStorage.
        // SwiftShader may allow fewer samples than the phone, so stay inside what this context has.
        val allowed = if (samples <= 0) 0 else minOf(samples, jsMaxSamples(gl))
        if (allowed <= 0) gl.renderbufferStorage(target, internalformat, width, height)
        else jsRenderbufferStorageMultisample(gl, target, allowed, internalformat, width, height)
    }

    actual fun glDeleteRenderbuffers(n: Int, renderbuffers: IntArray, offset: Int) =
        take(renderbufferObjects, renderbuffers, offset, n) { context().deleteRenderbuffer(it) }

    actual fun glViewport(x: Int, y: Int, width: Int, height: Int) = context().viewport(x, y, width, height)

    actual fun glScissor(x: Int, y: Int, width: Int, height: Int) = context().scissor(x, y, width, height)

    actual fun glStencilFunc(func: Int, ref: Int, mask: Int) = context().stencilFunc(func, ref, mask)

    actual fun glStencilOp(fail: Int, depthFail: Int, pass: Int) = context().stencilOp(fail, depthFail, pass)

    actual fun glStencilMask(mask: Int) = context().stencilMask(mask)

    actual fun glClearColor(red: Float, green: Float, blue: Float, alpha: Float) = context().clearColor(red, green, blue, alpha)

    actual fun glClear(mask: Int) = context().clear(mask)

    actual fun glColorMask(red: Boolean, green: Boolean, blue: Boolean, alpha: Boolean) = context().colorMask(red, green, blue, alpha)

    actual fun glDepthMask(flag: Boolean) = context().depthMask(flag)

    actual fun glEnable(cap: Int) = context().enable(cap)

    actual fun glDisable(cap: Int) = context().disable(cap)

    actual fun glDepthFunc(func: Int) = context().depthFunc(func)

    actual fun glFrontFace(mode: Int) = context().frontFace(mode)

    actual fun glCullFace(mode: Int) = context().cullFace(mode)

    actual fun glBlendFunc(sfactor: Int, dfactor: Int) = context().blendFunc(sfactor, dfactor)

    actual fun glBlendFuncSeparate(srcRGB: Int, dstRGB: Int, srcAlpha: Int, dstAlpha: Int) =
        context().blendFuncSeparate(srcRGB, dstRGB, srcAlpha, dstAlpha)

    actual fun glDrawArrays(mode: Int, first: Int, count: Int) = context().drawArrays(mode, first, count)

    actual fun glDrawElements(mode: Int, count: Int, type: Int, offset: Int) = context().drawElements(mode, count, type, offset)

    actual fun glReadPixels(x: Int, y: Int, width: Int, height: Int, format: Int, type: Int, pixels: ByteArray) {
        val out = Uint8Array(pixels.size)
        context().readPixels(x, y, width, height, format, type, out)
        copyOut(out, pixels)
    }

    actual fun glFinish() = context().finish()
}
