package io.github.ih8legal.hearthsounds.cards

import android.opengl.GLES30
import java.nio.ByteBuffer
import java.nio.ByteOrder

actual object Gl {
    actual val GL_NO_ERROR: Int = GLES30.GL_NO_ERROR
    actual val GL_VERTEX_SHADER: Int = GLES30.GL_VERTEX_SHADER
    actual val GL_FRAGMENT_SHADER: Int = GLES30.GL_FRAGMENT_SHADER
    actual val GL_COMPILE_STATUS: Int = GLES30.GL_COMPILE_STATUS
    actual val GL_LINK_STATUS: Int = GLES30.GL_LINK_STATUS
    actual val GL_ACTIVE_UNIFORMS: Int = GLES30.GL_ACTIVE_UNIFORMS
    actual val GL_FLOAT_VEC2: Int = GLES30.GL_FLOAT_VEC2
    actual val GL_FLOAT_VEC3: Int = GLES30.GL_FLOAT_VEC3
    actual val GL_FLOAT_VEC4: Int = GLES30.GL_FLOAT_VEC4

    actual val GL_TEXTURE_2D: Int = GLES30.GL_TEXTURE_2D
    actual val GL_TEXTURE0: Int = GLES30.GL_TEXTURE0
    actual val GL_TEXTURE_WRAP_S: Int = GLES30.GL_TEXTURE_WRAP_S
    actual val GL_TEXTURE_WRAP_T: Int = GLES30.GL_TEXTURE_WRAP_T
    actual val GL_TEXTURE_MIN_FILTER: Int = GLES30.GL_TEXTURE_MIN_FILTER
    actual val GL_TEXTURE_MAG_FILTER: Int = GLES30.GL_TEXTURE_MAG_FILTER
    actual val GL_REPEAT: Int = GLES30.GL_REPEAT
    actual val GL_CLAMP_TO_EDGE: Int = GLES30.GL_CLAMP_TO_EDGE
    actual val GL_LINEAR: Int = GLES30.GL_LINEAR
    actual val GL_LINEAR_MIPMAP_LINEAR: Int = GLES30.GL_LINEAR_MIPMAP_LINEAR
    actual val GL_NEAREST: Int = GLES30.GL_NEAREST
    actual val GL_RGBA: Int = GLES30.GL_RGBA
    actual val GL_RGBA8: Int = GLES30.GL_RGBA8
    actual val GL_RGB8: Int = GLES30.GL_RGB8
    actual val GL_UNSIGNED_BYTE: Int = GLES30.GL_UNSIGNED_BYTE
    actual val GL_UNSIGNED_SHORT: Int = GLES30.GL_UNSIGNED_SHORT
    actual val GL_UNSIGNED_INT: Int = GLES30.GL_UNSIGNED_INT
    actual val GL_FLOAT: Int = GLES30.GL_FLOAT
    actual val GL_HALF_FLOAT: Int = GLES30.GL_HALF_FLOAT

    actual val GL_ARRAY_BUFFER: Int = GLES30.GL_ARRAY_BUFFER
    actual val GL_ELEMENT_ARRAY_BUFFER: Int = GLES30.GL_ELEMENT_ARRAY_BUFFER
    actual val GL_STATIC_DRAW: Int = GLES30.GL_STATIC_DRAW
    actual val GL_STREAM_DRAW: Int = GLES30.GL_STREAM_DRAW

    actual val GL_FRAMEBUFFER: Int = GLES30.GL_FRAMEBUFFER
    actual val GL_READ_FRAMEBUFFER: Int = GLES30.GL_READ_FRAMEBUFFER
    actual val GL_DRAW_FRAMEBUFFER: Int = GLES30.GL_DRAW_FRAMEBUFFER
    actual val GL_RENDERBUFFER: Int = GLES30.GL_RENDERBUFFER
    actual val GL_COLOR_ATTACHMENT0: Int = GLES30.GL_COLOR_ATTACHMENT0
    actual val GL_DEPTH_ATTACHMENT: Int = GLES30.GL_DEPTH_ATTACHMENT
    actual val GL_DEPTH_COMPONENT16: Int = GLES30.GL_DEPTH_COMPONENT16
    actual val GL_DEPTH_COMPONENT24: Int = GLES30.GL_DEPTH_COMPONENT24
    actual val GL_FRAMEBUFFER_COMPLETE: Int = GLES30.GL_FRAMEBUFFER_COMPLETE
    actual val GL_COLOR_BUFFER_BIT: Int = GLES30.GL_COLOR_BUFFER_BIT
    actual val GL_DEPTH_BUFFER_BIT: Int = GLES30.GL_DEPTH_BUFFER_BIT

    actual val GL_TRIANGLES: Int = GLES30.GL_TRIANGLES
    actual val GL_DEPTH_TEST: Int = GLES30.GL_DEPTH_TEST
    actual val GL_BLEND: Int = GLES30.GL_BLEND
    actual val GL_CULL_FACE: Int = GLES30.GL_CULL_FACE
    actual val GL_SCISSOR_TEST: Int = GLES30.GL_SCISSOR_TEST
    actual val GL_STENCIL_TEST: Int = GLES30.GL_STENCIL_TEST
    actual val GL_STENCIL_BUFFER_BIT: Int = GLES30.GL_STENCIL_BUFFER_BIT
    actual val GL_ALWAYS: Int = GLES30.GL_ALWAYS
    actual val GL_EQUAL: Int = GLES30.GL_EQUAL
    actual val GL_KEEP: Int = GLES30.GL_KEEP
    actual val GL_REPLACE: Int = GLES30.GL_REPLACE
    actual val GL_FRONT: Int = GLES30.GL_FRONT
    actual val GL_BACK: Int = GLES30.GL_BACK
    actual val GL_CW: Int = GLES30.GL_CW
    actual val GL_LEQUAL: Int = GLES30.GL_LEQUAL
    actual val GL_ONE: Int = GLES30.GL_ONE
    actual val GL_ZERO: Int = GLES30.GL_ZERO
    actual val GL_SRC_ALPHA: Int = GLES30.GL_SRC_ALPHA
    actual val GL_ONE_MINUS_SRC_ALPHA: Int = GLES30.GL_ONE_MINUS_SRC_ALPHA
    actual val GL_DST_COLOR: Int = GLES30.GL_DST_COLOR
    actual val GL_SRC_COLOR: Int = GLES30.GL_SRC_COLOR
    actual val GL_ONE_MINUS_DST_COLOR: Int = GLES30.GL_ONE_MINUS_DST_COLOR
    actual val GL_ONE_MINUS_SRC_COLOR: Int = GLES30.GL_ONE_MINUS_SRC_COLOR
    actual val GL_DST_ALPHA: Int = GLES30.GL_DST_ALPHA
    actual val GL_ONE_MINUS_DST_ALPHA: Int = GLES30.GL_ONE_MINUS_DST_ALPHA
    actual val GL_SRC_ALPHA_SATURATE: Int = GLES30.GL_SRC_ALPHA_SATURATE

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
    actual fun glDeleteProgram(program: Int) = GLES30.glDeleteProgram(program)
    actual fun glLinkProgram(program: Int) = GLES30.glLinkProgram(program)

    actual fun glGetProgramiv(program: Int, pname: Int, params: IntArray, offset: Int) =
        GLES30.glGetProgramiv(program, pname, params, offset)

    actual fun glGetProgramInfoLog(program: Int): String = GLES30.glGetProgramInfoLog(program)
    actual fun glUseProgram(program: Int) = GLES30.glUseProgram(program)
    actual fun glGetUniformLocation(program: Int, name: String): Int = GLES30.glGetUniformLocation(program, name)

    actual fun glGetActiveUniform(
        program: Int,
        index: Int,
        size: IntArray,
        sizeOffset: Int,
        type: IntArray,
        typeOffset: Int,
    ): String = GLES30.glGetActiveUniform(program, index, size, sizeOffset, type, typeOffset)

    actual fun glUniform1i(location: Int, x: Int) = GLES30.glUniform1i(location, x)
    actual fun glUniform2i(location: Int, x: Int, y: Int) = GLES30.glUniform2i(location, x, y)
    actual fun glUniform4i(location: Int, x: Int, y: Int, z: Int, w: Int) = GLES30.glUniform4i(location, x, y, z, w)
    actual fun glUniform1f(location: Int, x: Float) = GLES30.glUniform1f(location, x)
    actual fun glUniform4f(location: Int, x: Float, y: Float, z: Float, w: Float) = GLES30.glUniform4f(location, x, y, z, w)

    actual fun glUniform1fv(location: Int, count: Int, values: FloatArray, offset: Int) =
        GLES30.glUniform1fv(location, count, values, offset)

    actual fun glUniform2fv(location: Int, count: Int, values: FloatArray, offset: Int) =
        GLES30.glUniform2fv(location, count, values, offset)

    actual fun glUniform3fv(location: Int, count: Int, values: FloatArray, offset: Int) =
        GLES30.glUniform3fv(location, count, values, offset)

    actual fun glUniform4fv(location: Int, count: Int, values: FloatArray, offset: Int) =
        GLES30.glUniform4fv(location, count, values, offset)

    actual fun glGenTextures(n: Int, textures: IntArray, offset: Int) = GLES30.glGenTextures(n, textures, offset)
    actual fun glBindTexture(target: Int, texture: Int) = GLES30.glBindTexture(target, texture)
    actual fun glTexParameteri(target: Int, pname: Int, param: Int) = GLES30.glTexParameteri(target, pname, param)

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
    ) = GLES30.glTexImage2D(target, level, internalformat, width, height, border, format, type, pixels.direct())

    actual fun glTexStorage2D(target: Int, levels: Int, internalformat: Int, width: Int, height: Int) =
        GLES30.glTexStorage2D(target, levels, internalformat, width, height)

    actual fun glGenerateMipmap(target: Int) = GLES30.glGenerateMipmap(target)
    actual fun glDeleteTextures(n: Int, textures: IntArray, offset: Int) = GLES30.glDeleteTextures(n, textures, offset)
    actual fun glActiveTexture(texture: Int) = GLES30.glActiveTexture(texture)

    actual fun glGenBuffers(n: Int, buffers: IntArray, offset: Int) = GLES30.glGenBuffers(n, buffers, offset)
    actual fun glBindBuffer(target: Int, buffer: Int) = GLES30.glBindBuffer(target, buffer)
    actual fun glBufferData(target: Int, data: ByteArray, usage: Int) = GLES30.glBufferData(target, data.size, data.direct(), usage)
    actual fun glDeleteBuffers(n: Int, buffers: IntArray, offset: Int) = GLES30.glDeleteBuffers(n, buffers, offset)

    actual fun glGenVertexArrays(n: Int, arrays: IntArray, offset: Int) = GLES30.glGenVertexArrays(n, arrays, offset)
    actual fun glBindVertexArray(array: Int) = GLES30.glBindVertexArray(array)
    actual fun glDeleteVertexArrays(n: Int, arrays: IntArray, offset: Int) = GLES30.glDeleteVertexArrays(n, arrays, offset)
    actual fun glEnableVertexAttribArray(index: Int) = GLES30.glEnableVertexAttribArray(index)

    actual fun glVertexAttribPointer(index: Int, size: Int, type: Int, normalized: Boolean, stride: Int, offset: Int) =
        GLES30.glVertexAttribPointer(index, size, type, normalized, stride, offset)

    actual fun glVertexAttrib4f(index: Int, x: Float, y: Float, z: Float, w: Float) = GLES30.glVertexAttrib4f(index, x, y, z, w)

    actual fun glGenFramebuffers(n: Int, framebuffers: IntArray, offset: Int) = GLES30.glGenFramebuffers(n, framebuffers, offset)
    actual fun glBindFramebuffer(target: Int, framebuffer: Int) = GLES30.glBindFramebuffer(target, framebuffer)
    actual fun glDeleteFramebuffers(n: Int, framebuffers: IntArray, offset: Int) = GLES30.glDeleteFramebuffers(n, framebuffers, offset)
    actual fun glCheckFramebufferStatus(target: Int): Int = GLES30.glCheckFramebufferStatus(target)

    actual fun glFramebufferTexture2D(target: Int, attachment: Int, textarget: Int, texture: Int, level: Int) =
        GLES30.glFramebufferTexture2D(target, attachment, textarget, texture, level)

    actual fun glFramebufferRenderbuffer(target: Int, attachment: Int, renderbuffertarget: Int, renderbuffer: Int) =
        GLES30.glFramebufferRenderbuffer(target, attachment, renderbuffertarget, renderbuffer)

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
    ) = GLES30.glBlitFramebuffer(srcX0, srcY0, srcX1, srcY1, dstX0, dstY0, dstX1, dstY1, mask, filter)

    actual fun glInvalidateFramebuffer(target: Int, count: Int, attachments: IntArray, offset: Int) =
        GLES30.glInvalidateFramebuffer(target, count, attachments, offset)

    actual fun glGenRenderbuffers(n: Int, renderbuffers: IntArray, offset: Int) = GLES30.glGenRenderbuffers(n, renderbuffers, offset)
    actual fun glBindRenderbuffer(target: Int, renderbuffer: Int) = GLES30.glBindRenderbuffer(target, renderbuffer)

    actual fun glRenderbufferStorage(target: Int, internalformat: Int, width: Int, height: Int) =
        GLES30.glRenderbufferStorage(target, internalformat, width, height)

    actual fun glRenderbufferStorageMultisample(target: Int, samples: Int, internalformat: Int, width: Int, height: Int) =
        GLES30.glRenderbufferStorageMultisample(target, samples, internalformat, width, height)

    actual fun glDeleteRenderbuffers(n: Int, renderbuffers: IntArray, offset: Int) =
        GLES30.glDeleteRenderbuffers(n, renderbuffers, offset)

    actual fun glViewport(x: Int, y: Int, width: Int, height: Int) = GLES30.glViewport(x, y, width, height)
    actual fun glScissor(x: Int, y: Int, width: Int, height: Int) = GLES30.glScissor(x, y, width, height)
    actual fun glStencilFunc(func: Int, ref: Int, mask: Int) = GLES30.glStencilFunc(func, ref, mask)
    actual fun glStencilOp(fail: Int, depthFail: Int, pass: Int) = GLES30.glStencilOp(fail, depthFail, pass)
    actual fun glStencilMask(mask: Int) = GLES30.glStencilMask(mask)
    actual fun glClearColor(red: Float, green: Float, blue: Float, alpha: Float) = GLES30.glClearColor(red, green, blue, alpha)
    actual fun glClear(mask: Int) = GLES30.glClear(mask)
    actual fun glColorMask(red: Boolean, green: Boolean, blue: Boolean, alpha: Boolean) = GLES30.glColorMask(red, green, blue, alpha)
    actual fun glDepthMask(flag: Boolean) = GLES30.glDepthMask(flag)
    actual fun glEnable(cap: Int) = GLES30.glEnable(cap)
    actual fun glDisable(cap: Int) = GLES30.glDisable(cap)
    actual fun glDepthFunc(func: Int) = GLES30.glDepthFunc(func)
    actual fun glFrontFace(mode: Int) = GLES30.glFrontFace(mode)
    actual fun glCullFace(mode: Int) = GLES30.glCullFace(mode)
    actual fun glBlendFunc(sfactor: Int, dfactor: Int) = GLES30.glBlendFunc(sfactor, dfactor)

    actual fun glBlendFuncSeparate(srcRGB: Int, dstRGB: Int, srcAlpha: Int, dstAlpha: Int) =
        GLES30.glBlendFuncSeparate(srcRGB, dstRGB, srcAlpha, dstAlpha)

    actual fun glDrawArrays(mode: Int, first: Int, count: Int) = GLES30.glDrawArrays(mode, first, count)
    actual fun glDrawElements(mode: Int, count: Int, type: Int, offset: Int) = GLES30.glDrawElements(mode, count, type, offset)

    actual fun glReadPixels(x: Int, y: Int, width: Int, height: Int, format: Int, type: Int, pixels: ByteArray) {
        val buffer = ByteBuffer.allocateDirect(pixels.size).order(ByteOrder.nativeOrder())
        GLES30.glReadPixels(x, y, width, height, format, type, buffer)
        (buffer as java.nio.Buffer).rewind()
        buffer.get(pixels)
    }

    actual fun glFinish() = GLES30.glFinish()
}

/** What GLES reads. Its position stays at the start, which is where those calls read from. */
private fun ByteArray.direct(): ByteBuffer {
    val buffer = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder()).put(this)
    (buffer as java.nio.Buffer).rewind()
    return buffer
}
