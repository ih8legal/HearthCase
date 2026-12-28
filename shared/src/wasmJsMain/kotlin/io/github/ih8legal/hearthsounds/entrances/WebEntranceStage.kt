package io.github.ih8legal.hearthsounds.entrances

import androidx.compose.ui.graphics.ImageBitmap
import io.github.ih8legal.hearthsounds.cards.Gl
import io.github.ih8legal.hearthsounds.cards.PageGl
import io.github.ih8legal.hearthsounds.cards.glName

/**
 * Draws one entrance into a picture the page can show. The phone presents the same painter on a `Surface`. Here it is
 * read back, because the page must not close its one WebGL context.
 */
class WebEntranceStage(
    scene: WebEntranceScene,
) {
    private var drawn: EntranceGl? = null
    private var minion = 0
    private var before = 0
    private var frame = 0
    private var color = 0
    private var depth = 0
    private var wide = 0
    private var high = 0

    init {
        PageGl.draw {
            minion = uploadBoard(scene.minion, scene.minionWide, scene.minionHigh)
            before =
                if (scene.before == null) {
                    0
                } else {
                    uploadBoard(scene.before, scene.beforeWide, scene.beforeHigh)
                }
            val first = target(64, 64)
            drawn =
                EntranceGl(
                    scene.entrance,
                    scene.textures,
                    scene.meshes,
                    scene.look,
                    minion,
                    before.takeIf { it != 0 },
                    first,
                )
        }
    }

    fun image(
        width: Int,
        height: Int,
        middle: Pair<Float, Float>,
        wide: Float,
        moment: Double,
    ): ImageBitmap =
        PageGl.draw {
            val buffer = target(width, height)
            val painter = checkNotNull(drawn)
            painter.screen = buffer
            painter.draw(width, height, middle, wide, moment)
            val raw = ByteArray(width * height * 4)
            Gl.glReadPixels(0, 0, width, height, Gl.GL_RGBA, Gl.GL_UNSIGNED_BYTE, raw)
            topFirst(raw, width, height)
        }

    fun close() {
        runCatching {
            PageGl.draw {
                drawn?.close()
                drawn = null
                if (minion != 0) Gl.glDeleteTextures(1, intArrayOf(minion), 0)
                if (before != 0) Gl.glDeleteTextures(1, intArrayOf(before), 0)
                minion = 0
                before = 0
                dropTarget()
            }
        }
    }

    private fun target(
        width: Int,
        height: Int,
    ): Int {
        if (frame != 0 && wide == width && high == height) return frame
        dropTarget()
        frame = glName(Gl::glGenFramebuffers)
        color = glName(Gl::glGenRenderbuffers)
        depth = glName(Gl::glGenRenderbuffers)
        Gl.glBindFramebuffer(Gl.GL_FRAMEBUFFER, frame)
        Gl.glBindRenderbuffer(Gl.GL_RENDERBUFFER, color)
        Gl.glRenderbufferStorage(Gl.GL_RENDERBUFFER, Gl.GL_RGBA8, width, height)
        Gl.glFramebufferRenderbuffer(Gl.GL_FRAMEBUFFER, Gl.GL_COLOR_ATTACHMENT0, Gl.GL_RENDERBUFFER, color)
        Gl.glBindRenderbuffer(Gl.GL_RENDERBUFFER, depth)
        Gl.glRenderbufferStorage(Gl.GL_RENDERBUFFER, Gl.GL_DEPTH_COMPONENT16, width, height)
        Gl.glFramebufferRenderbuffer(Gl.GL_FRAMEBUFFER, Gl.GL_DEPTH_ATTACHMENT, Gl.GL_RENDERBUFFER, depth)
        val state = Gl.glCheckFramebufferStatus(Gl.GL_FRAMEBUFFER)
        check(state == Gl.GL_FRAMEBUFFER_COMPLETE) { "Can't show an entrance of $width by $height: $state" }
        wide = width
        high = height
        return frame
    }

    private fun dropTarget() {
        if (frame != 0) Gl.glDeleteFramebuffers(1, intArrayOf(frame), 0)
        if (color != 0) Gl.glDeleteRenderbuffers(1, intArrayOf(color), 0)
        if (depth != 0) Gl.glDeleteRenderbuffers(1, intArrayOf(depth), 0)
        frame = 0
        color = 0
        depth = 0
        wide = 0
        high = 0
    }
}
