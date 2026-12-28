package io.github.ih8legal.hearthsounds.entrances

import android.opengl.GLES30
import io.github.ih8legal.hearthsounds.cards.glName

/** What a hidden picture is painted on. It belongs to the thread and the context that make it. */
internal class HiddenCanvas(
    about: HiddenPicture,
) {
    val lens = about.lens
    private val clear = about.clear
    private val width = about.pixels.first
    private val height = about.pixels.second

    /** OpenGL's name of the texture that has the picture. */
    val texture = glName(GLES30::glGenTextures)
    private val frame = glName(GLES30::glGenFramebuffers)

    init {
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
        // Without an alpha of its own, everything on it can be seen, and only the mask says how much.
        GLES30.glTexStorage2D(GLES30.GL_TEXTURE_2D, 1, if (clear.size > 3) GLES30.GL_RGBA8 else GLES30.GL_RGB8, width, height)
        for (side in listOf(GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_TEXTURE_WRAP_T)) {
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, side, GLES30.GL_CLAMP_TO_EDGE)
        }
        for (way in listOf(GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_TEXTURE_MAG_FILTER)) {
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, way, GLES30.GL_LINEAR)
        }
        val depths = glName(GLES30::glGenRenderbuffers)
        GLES30.glBindRenderbuffer(GLES30.GL_RENDERBUFFER, depths)
        GLES30.glRenderbufferStorage(GLES30.GL_RENDERBUFFER, GLES30.GL_DEPTH_COMPONENT16, width, height)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, frame)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, texture, 0)
        GLES30.glFramebufferRenderbuffer(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT, GLES30.GL_RENDERBUFFER, depths)
        val state = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        check(state == GLES30.GL_FRAMEBUFFER_COMPLETE) { "Can't take a hidden picture of $width by $height: $state" }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    /** Everything goes onto this one from now on. */
    fun use() {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, frame)
        GLES30.glViewport(0, 0, width, height)
    }

    /** Takes away what was painted before. Nothing may be switched off that keeps it from that. */
    fun clean() {
        use()
        GLES30.glClearColor(clear[0], clear[1], clear[2], clear.getOrElse(3) { 1f })
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
    }
}
