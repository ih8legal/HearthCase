package io.github.ih8legal.hearthsounds.cards

/**
 * The graphics calls the painters make, under the names OpenGL ES 3 uses.
 * Android talks to GLES. The website talks to the page's one WebGL 2 context.
 * The numbers mean the same on both. Bytes are the pixels or the mesh, not a Java buffer:
 * the website has no `ByteBuffer`.
 */
expect object Gl {
    val GL_NO_ERROR: Int
    val GL_VERTEX_SHADER: Int
    val GL_FRAGMENT_SHADER: Int
    val GL_COMPILE_STATUS: Int
    val GL_LINK_STATUS: Int
    val GL_ACTIVE_UNIFORMS: Int
    val GL_FLOAT_VEC2: Int
    val GL_FLOAT_VEC3: Int
    val GL_FLOAT_VEC4: Int

    val GL_TEXTURE_2D: Int
    val GL_TEXTURE0: Int
    val GL_TEXTURE_WRAP_S: Int
    val GL_TEXTURE_WRAP_T: Int
    val GL_TEXTURE_MIN_FILTER: Int
    val GL_TEXTURE_MAG_FILTER: Int
    val GL_REPEAT: Int
    val GL_CLAMP_TO_EDGE: Int
    val GL_LINEAR: Int
    val GL_LINEAR_MIPMAP_LINEAR: Int
    val GL_NEAREST: Int
    val GL_RGBA: Int
    val GL_RGBA8: Int
    val GL_RGB8: Int
    val GL_UNSIGNED_BYTE: Int
    val GL_UNSIGNED_SHORT: Int
    val GL_UNSIGNED_INT: Int
    val GL_FLOAT: Int
    val GL_HALF_FLOAT: Int

    val GL_ARRAY_BUFFER: Int
    val GL_ELEMENT_ARRAY_BUFFER: Int
    val GL_STATIC_DRAW: Int
    val GL_STREAM_DRAW: Int

    val GL_FRAMEBUFFER: Int
    val GL_READ_FRAMEBUFFER: Int
    val GL_DRAW_FRAMEBUFFER: Int
    val GL_RENDERBUFFER: Int
    val GL_COLOR_ATTACHMENT0: Int
    val GL_DEPTH_ATTACHMENT: Int
    val GL_DEPTH_COMPONENT16: Int
    val GL_DEPTH_COMPONENT24: Int
    val GL_FRAMEBUFFER_COMPLETE: Int
    val GL_COLOR_BUFFER_BIT: Int
    val GL_DEPTH_BUFFER_BIT: Int

    val GL_TRIANGLES: Int
    val GL_DEPTH_TEST: Int
    val GL_BLEND: Int
    val GL_CULL_FACE: Int
    val GL_SCISSOR_TEST: Int
    val GL_STENCIL_TEST: Int
    val GL_STENCIL_BUFFER_BIT: Int
    val GL_ALWAYS: Int
    val GL_EQUAL: Int
    val GL_KEEP: Int
    val GL_REPLACE: Int
    val GL_FRONT: Int
    val GL_BACK: Int
    val GL_CW: Int
    val GL_LEQUAL: Int
    val GL_ONE: Int
    val GL_ZERO: Int
    val GL_SRC_ALPHA: Int
    val GL_ONE_MINUS_SRC_ALPHA: Int
    val GL_DST_COLOR: Int
    val GL_SRC_COLOR: Int
    val GL_ONE_MINUS_DST_COLOR: Int
    val GL_ONE_MINUS_SRC_COLOR: Int
    val GL_DST_ALPHA: Int
    val GL_ONE_MINUS_DST_ALPHA: Int
    val GL_SRC_ALPHA_SATURATE: Int

    fun glGetError(): Int
    fun glCreateProgram(): Int
    fun glCreateShader(type: Int): Int
    fun glShaderSource(shader: Int, source: String)
    fun glCompileShader(shader: Int)
    fun glGetShaderiv(shader: Int, pname: Int, params: IntArray, offset: Int)
    fun glGetShaderInfoLog(shader: Int): String
    fun glAttachShader(program: Int, shader: Int)
    fun glDeleteShader(shader: Int)
    fun glDeleteProgram(program: Int)
    fun glLinkProgram(program: Int)
    fun glGetProgramiv(program: Int, pname: Int, params: IntArray, offset: Int)
    fun glGetProgramInfoLog(program: Int): String
    fun glUseProgram(program: Int)
    fun glGetUniformLocation(program: Int, name: String): Int
    fun glGetActiveUniform(
        program: Int,
        index: Int,
        size: IntArray,
        sizeOffset: Int,
        type: IntArray,
        typeOffset: Int,
    ): String
    fun glUniform1i(location: Int, x: Int)
    fun glUniform2i(location: Int, x: Int, y: Int)
    fun glUniform4i(location: Int, x: Int, y: Int, z: Int, w: Int)
    fun glUniform1f(location: Int, x: Float)
    fun glUniform4f(location: Int, x: Float, y: Float, z: Float, w: Float)
    fun glUniform1fv(location: Int, count: Int, values: FloatArray, offset: Int)
    fun glUniform2fv(location: Int, count: Int, values: FloatArray, offset: Int)
    fun glUniform3fv(location: Int, count: Int, values: FloatArray, offset: Int)
    fun glUniform4fv(location: Int, count: Int, values: FloatArray, offset: Int)

    fun glGenTextures(n: Int, textures: IntArray, offset: Int)
    fun glBindTexture(target: Int, texture: Int)
    fun glTexParameteri(target: Int, pname: Int, param: Int)
    fun glTexImage2D(
        target: Int,
        level: Int,
        internalformat: Int,
        width: Int,
        height: Int,
        border: Int,
        format: Int,
        type: Int,
        pixels: ByteArray,
    )
    fun glTexStorage2D(target: Int, levels: Int, internalformat: Int, width: Int, height: Int)
    fun glGenerateMipmap(target: Int)
    fun glDeleteTextures(n: Int, textures: IntArray, offset: Int)
    fun glActiveTexture(texture: Int)

    fun glGenBuffers(n: Int, buffers: IntArray, offset: Int)
    fun glBindBuffer(target: Int, buffer: Int)
    fun glBufferData(target: Int, data: ByteArray, usage: Int)
    fun glDeleteBuffers(n: Int, buffers: IntArray, offset: Int)

    fun glGenVertexArrays(n: Int, arrays: IntArray, offset: Int)
    fun glBindVertexArray(array: Int)
    fun glDeleteVertexArrays(n: Int, arrays: IntArray, offset: Int)
    fun glEnableVertexAttribArray(index: Int)
    fun glVertexAttribPointer(index: Int, size: Int, type: Int, normalized: Boolean, stride: Int, offset: Int)
    fun glVertexAttrib4f(index: Int, x: Float, y: Float, z: Float, w: Float)

    fun glGenFramebuffers(n: Int, framebuffers: IntArray, offset: Int)
    fun glBindFramebuffer(target: Int, framebuffer: Int)
    fun glDeleteFramebuffers(n: Int, framebuffers: IntArray, offset: Int)
    fun glCheckFramebufferStatus(target: Int): Int
    fun glFramebufferTexture2D(target: Int, attachment: Int, textarget: Int, texture: Int, level: Int)
    fun glFramebufferRenderbuffer(target: Int, attachment: Int, renderbuffertarget: Int, renderbuffer: Int)
    fun glBlitFramebuffer(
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
    fun glInvalidateFramebuffer(target: Int, count: Int, attachments: IntArray, offset: Int)

    fun glGenRenderbuffers(n: Int, renderbuffers: IntArray, offset: Int)
    fun glBindRenderbuffer(target: Int, renderbuffer: Int)
    fun glRenderbufferStorage(target: Int, internalformat: Int, width: Int, height: Int)
    fun glRenderbufferStorageMultisample(target: Int, samples: Int, internalformat: Int, width: Int, height: Int)
    fun glDeleteRenderbuffers(n: Int, renderbuffers: IntArray, offset: Int)

    fun glViewport(x: Int, y: Int, width: Int, height: Int)
    fun glScissor(x: Int, y: Int, width: Int, height: Int)
    fun glStencilFunc(func: Int, ref: Int, mask: Int)
    fun glStencilOp(fail: Int, depthFail: Int, pass: Int)
    fun glStencilMask(mask: Int)
    fun glClearColor(red: Float, green: Float, blue: Float, alpha: Float)
    fun glClear(mask: Int)
    fun glColorMask(red: Boolean, green: Boolean, blue: Boolean, alpha: Boolean)
    fun glDepthMask(flag: Boolean)
    fun glEnable(cap: Int)
    fun glDisable(cap: Int)
    fun glDepthFunc(func: Int)
    fun glFrontFace(mode: Int)
    fun glCullFace(mode: Int)
    fun glBlendFunc(sfactor: Int, dfactor: Int)
    fun glBlendFuncSeparate(srcRGB: Int, dstRGB: Int, srcAlpha: Int, dstAlpha: Int)
    fun glDrawArrays(mode: Int, first: Int, count: Int)
    fun glDrawElements(mode: Int, count: Int, type: Int, offset: Int)
    fun glReadPixels(x: Int, y: Int, width: Int, height: Int, format: Int, type: Int, pixels: ByteArray)
    fun glFinish()
}
