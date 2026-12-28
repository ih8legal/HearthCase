package io.github.ih8legal.hearthsounds.models

import android.graphics.Bitmap
import io.github.ih8legal.hearthsounds.cards.Gl
import android.opengl.GLUtils
import android.view.Surface
import io.github.ih8legal.hearthsounds.cards.GlContext
import io.github.ih8legal.hearthsounds.cards.checkGl
import io.github.ih8legal.hearthsounds.cards.glName
import io.github.ih8legal.hearthsounds.cards.glProgram
import kotlin.math.roundToInt

/**
 * Draws a diamond card on a part of the screen: what is behind the scene, a picture of the scene as it is at the
 * moment, and what covers it. It belongs to the thread that makes it.
 */
internal class DiamondStage(
    window: Surface,
    private val scene: DiamondScene,
) {
    private val gl = GlContext(window)
    private val painter: ModelPainter
    private val program: Int
    private val behind: Int
    private val front: Int
    private val card: Triangles
    private val opening: Triangles
    private var sheet: Sheet? = null

    init {
        try {
            painter = ModelPainter(scene.model, scene.textures, scene.meshes)
            program = glProgram(VERTEX, FRAGMENT)
            behind = upload(scene.frame.behind)
            front = upload(scene.frame.front)
            // Pictures from Android start with their upper row.
            card = Triangles(floatArrayOf(0f, 0f, 0f, 1f, 1f, 0f, 1f, 1f, 0f, 1f, 0f, 0f, 0f, 1f, 0f, 0f, 1f, 0f, 1f, 1f, 1f, 1f, 1f, 0f))
            opening = Triangles(scene.frame.window)
            checkGl()
        } catch (e: IllegalStateException) {
            gl.close()
            throw e
        }
    }

    /**
     * Shows a moment.
     *
     * @param width of the window, in pixels
     * @param seconds how long the card has been shown
     */
    fun draw(
        width: Int,
        height: Int,
        moment: Double,
        seconds: Double,
    ) {
        val side = (width * opening.scale).roundToInt().coerceIn(SMALLEST, LARGEST)
        val sheet = sheet?.takeIf { it.side == side } ?: newSheet(side)
        sheet.begin()
        painter.paint(moment, seconds)
        sheet.finish()

        Gl.glBindFramebuffer(Gl.GL_FRAMEBUFFER, 0)
        Gl.glViewport(0, 0, width, height)
        Gl.glClearColor(0f, 0f, 0f, 0f)
        Gl.glClear(Gl.GL_COLOR_BUFFER_BIT)
        Gl.glEnable(Gl.GL_BLEND)
        Gl.glUseProgram(program)
        Gl.glActiveTexture(Gl.GL_TEXTURE0)
        lay(behind, card, Gl.GL_ONE)
        // The game takes the scene's colors as if they didn't have their alpha in them, so glows end at the opening.
        lay(sheet.picture, opening, Gl.GL_SRC_ALPHA)
        lay(front, card, Gl.GL_ONE)
        checkGl()
        gl.show()
    }

    private fun lay(
        picture: Int,
        on: Triangles,
        share: Int,
    ) {
        Gl.glBlendFuncSeparate(share, Gl.GL_ONE_MINUS_SRC_ALPHA, Gl.GL_ONE, Gl.GL_ONE_MINUS_SRC_ALPHA)
        Gl.glBindTexture(Gl.GL_TEXTURE_2D, picture)
        on.draw()
    }

    private fun newSheet(side: Int): Sheet {
        sheet?.delete()
        sheet = null
        return Sheet(side).also { sheet = it }
    }

    fun close() = gl.close()

    private fun upload(picture: Bitmap): Int {
        val name = newTexture(Gl.GL_LINEAR_MIPMAP_LINEAR)
        GLUtils.texImage2D(Gl.GL_TEXTURE_2D, 0, picture, 0)
        Gl.glGenerateMipmap(Gl.GL_TEXTURE_2D)
        return name
    }

    private fun newTexture(whenSmaller: Int): Int {
        val name = glName(Gl::glGenTextures)
        Gl.glBindTexture(Gl.GL_TEXTURE_2D, name)
        Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_WRAP_S, Gl.GL_CLAMP_TO_EDGE)
        Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_WRAP_T, Gl.GL_CLAMP_TO_EDGE)
        Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_MIN_FILTER, whenSmaller)
        Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_MAG_FILTER, Gl.GL_LINEAR)
        return name
    }

    /** @param corners for each its place on the card and on the picture, both to the right and up */
    private class Triangles(
        corners: FloatArray,
    ) {
        private val name = glName(Gl::glGenVertexArrays)
        private val count = corners.size / CORNER

        /** How large the picture is, compared with the card's width. */
        val scale: Float

        init {
            val rows = corners.toList().chunked(CORNER)
            val left = rows.minBy { it[2] }
            val right = rows.maxBy { it[2] }
            scale = (right[0] - left[0]) / (right[2] - left[2])
            Gl.glBindVertexArray(name)
            Gl.glBindBuffer(Gl.GL_ARRAY_BUFFER, glName(Gl::glGenBuffers))
            Gl.glBufferData(Gl.GL_ARRAY_BUFFER, corners.littleEndian(), Gl.GL_STATIC_DRAW)
            for (place in 0..1) {
                Gl.glEnableVertexAttribArray(place)
                Gl.glVertexAttribPointer(place, 2, Gl.GL_FLOAT, false, CORNER * 4, place * 8)
            }
            Gl.glBindVertexArray(0)
        }

        fun draw() {
            Gl.glBindVertexArray(name)
            Gl.glDrawArrays(Gl.GL_TRIANGLES, 0, count)
            Gl.glBindVertexArray(0)
        }
    }

    /** What the scene is painted on. It has smooth edges, and has to be copied before it can be used. */
    private inner class Sheet(
        val side: Int,
    ) {
        private val buffers = IntArray(2).also { Gl.glGenRenderbuffers(2, it, 0) }
        private val frames = IntArray(2).also { Gl.glGenFramebuffers(2, it, 0) }
        val picture = newTexture(Gl.GL_LINEAR)

        init {
            Gl.glTexStorage2D(Gl.GL_TEXTURE_2D, 1, Gl.GL_RGBA8, side, side)
            Gl.glBindFramebuffer(Gl.GL_FRAMEBUFFER, frames[0])
            buffer(0, Gl.GL_COLOR_ATTACHMENT0, Gl.GL_RGBA8)
            buffer(1, Gl.GL_DEPTH_ATTACHMENT, Gl.GL_DEPTH_COMPONENT24)
            checkFrame()
            Gl.glBindFramebuffer(Gl.GL_FRAMEBUFFER, frames[1])
            Gl.glFramebufferTexture2D(Gl.GL_FRAMEBUFFER, Gl.GL_COLOR_ATTACHMENT0, Gl.GL_TEXTURE_2D, picture, 0)
            checkFrame()
        }

        private fun buffer(
            number: Int,
            place: Int,
            kind: Int,
        ) {
            Gl.glBindRenderbuffer(Gl.GL_RENDERBUFFER, buffers[number])
            Gl.glRenderbufferStorageMultisample(Gl.GL_RENDERBUFFER, SAMPLES, kind, side, side)
            Gl.glFramebufferRenderbuffer(Gl.GL_FRAMEBUFFER, place, Gl.GL_RENDERBUFFER, buffers[number])
        }

        private fun checkFrame() {
            val state = Gl.glCheckFramebufferStatus(Gl.GL_FRAMEBUFFER)
            check(state == Gl.GL_FRAMEBUFFER_COMPLETE) { "Can't paint a scene of $side by $side: $state" }
        }

        fun begin() {
            Gl.glBindFramebuffer(Gl.GL_FRAMEBUFFER, frames[0])
            Gl.glViewport(0, 0, side, side)
            val (red, green, blue) = scene.model.clear
            Gl.glClearColor(red, green, blue, 0f)
            Gl.glClear(Gl.GL_COLOR_BUFFER_BIT or Gl.GL_DEPTH_BUFFER_BIT)
        }

        fun finish() {
            Gl.glBindFramebuffer(Gl.GL_DRAW_FRAMEBUFFER, frames[1])
            Gl.glBlitFramebuffer(0, 0, side, side, 0, 0, side, side, Gl.GL_COLOR_BUFFER_BIT, Gl.GL_NEAREST)
            // Nobody needs these any longer, so they don't have to be kept.
            Gl.glInvalidateFramebuffer(Gl.GL_READ_FRAMEBUFFER, 2, intArrayOf(Gl.GL_COLOR_ATTACHMENT0, Gl.GL_DEPTH_ATTACHMENT), 0)
        }

        fun delete() {
            Gl.glDeleteFramebuffers(2, frames, 0)
            Gl.glDeleteRenderbuffers(2, buffers, 0)
            Gl.glDeleteTextures(1, intArrayOf(picture), 0)
        }
    }

    private companion object {
        fun FloatArray.littleEndian(): ByteArray {
            val bytes = ByteArray(size * 4)
            forEachIndexed { i, number ->
                val bits = number.toRawBits()
                val at = i * 4
                bytes[at] = bits.toByte()
                bytes[at + 1] = (bits ushr 8).toByte()
                bytes[at + 2] = (bits ushr 16).toByte()
                bytes[at + 3] = (bits ushr 24).toByte()
            }
            return bytes
        }

        const val SAMPLES = 4
        const val SMALLEST = 64
        const val LARGEST = 1536

        /** Two numbers for the place on the card and two for the one on the picture. */
        const val CORNER = 4

        const val VERTEX = """#version 300 es
layout(location = 0) in vec2 at;
layout(location = 1) in vec2 uv;
out vec2 a;
void main() {
    a = uv;
    gl_Position = vec4(at * 2.0 - 1.0, 0.0, 1.0);
}
"""

        const val FRAGMENT = """#version 300 es
precision highp float;
uniform sampler2D picture;
in vec2 a;
out vec4 o;
void main() {
    o = texture(picture, a);
}
"""
    }
}
