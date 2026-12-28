package io.github.ih8legal.hearthsounds.models

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import io.github.ih8legal.hearthsounds.cards.Gl
import io.github.ih8legal.hearthsounds.cards.PageGl
import io.github.ih8legal.hearthsounds.cards.checkGl
import io.github.ih8legal.hearthsounds.cards.glName
import io.github.ih8legal.hearthsounds.cards.glProgram
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import kotlin.math.roundToInt

/**
 * Draws a diamond card into a picture the page can show. The scene is painted with [ModelPainter], then laid between
 * the two pictures of the frame, the same way [io.github.ih8legal.hearthsounds.models] does it on the phone.
 * The phone presents that on a `Surface`. Here it is read back, because the page has only Compose's context.
 */
class WebDiamondStage(
    private val scene: BrowserDiamondScene,
) {
    private var ready = false
    private var painter: ModelPainter? = null
    private var program = 0
    private var behind = 0
    private var front = 0
    private var cardMesh = 0
    private var openingMesh = 0
    private var openingCount = 0
    private var openingScale = 1f
    private var sheet: SceneSheet? = null
    private var cardFrame = 0
    private var cardBuffer = 0
    private var cardWide = 0
    private var cardHigh = 0
    private val spareBuffers = mutableListOf<Int>()

    /** One moment, as a picture whose first row is the top. */
    fun image(
        moment: Double,
        seconds: Double,
        width: Int,
        height: Int,
    ): ImageBitmap {
        val pixels = pixels(moment, seconds, width, height)
        val info = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
        val bitmap = Bitmap.makeFromImage(Image.makeRaster(info, pixels, width * 4))
        return bitmap.setImmutable().asComposeImageBitmap()
    }

    /** The same pixels, for a test that the picture changes. */
    fun pixels(
        moment: Double,
        seconds: Double,
        width: Int,
        height: Int,
    ): ByteArray =
        PageGl.draw {
            if (!ready) prepare()
            val side = (width * openingScale).roundToInt().coerceIn(SMALLEST, LARGEST)
            val drawn = sheet?.takeIf { it.side == side } ?: newSheet(side)
            drawn.begin()
            checkNotNull(painter).paint(moment, seconds)
            drawn.finish()
            bindCard(width, height)
            Gl.glViewport(0, 0, width, height)
            Gl.glClearColor(0f, 0f, 0f, 0f)
            Gl.glClear(Gl.GL_COLOR_BUFFER_BIT)
            Gl.glEnable(Gl.GL_BLEND)
            Gl.glDisable(Gl.GL_DEPTH_TEST)
            Gl.glUseProgram(program)
            Gl.glActiveTexture(Gl.GL_TEXTURE0)
            lay(behind, cardMesh, CARD_CORNERS, Gl.GL_ONE)
            lay(drawn.picture, openingMesh, openingCount, Gl.GL_SRC_ALPHA)
            lay(front, cardMesh, CARD_CORNERS, Gl.GL_ONE)
            val raw = ByteArray(width * height * 4)
            Gl.glReadPixels(0, 0, width, height, Gl.GL_RGBA, Gl.GL_UNSIGNED_BYTE, raw)
            tidy()
            checkGl()
            flip(raw, width, height)
        }

    fun close() {
        if (!ready && painter == null) return
        runCatching { PageGl.draw { deleteGpu() } }
        ready = false
    }

    /** The context is gone, so the names on it are gone too. The next picture makes new ones. */
    fun drop() {
        runCatching { PageGl.draw { deleteGpu() } }
        painter = null
        ready = false
    }

    private fun prepare() {
        deleteGpu()
        painter = ModelPainter(scene.model, scene.textures, scene.meshes)
        program = glProgram(VERTEX, FRAGMENT)
        behind = upload(scene.frame.width, scene.frame.height, scene.frame.behindPixels)
        front = upload(scene.frame.width, scene.frame.height, scene.frame.frontPixels)
        cardMesh = mesh(CARD).first
        val opening = if (scene.frame.window.size >= CORNER) mesh(scene.frame.window) else mesh(CARD)
        openingMesh = opening.first
        openingCount = opening.second
        openingScale = opening.third
        ready = true
        checkGl()
    }

    private fun newSheet(side: Int): SceneSheet {
        sheet?.delete()
        sheet = null
        return SceneSheet(side).also { sheet = it }
    }

    private fun bindCard(
        width: Int,
        height: Int,
    ) {
        if (cardWide == width && cardHigh == height && cardFrame != 0) {
            Gl.glBindFramebuffer(Gl.GL_FRAMEBUFFER, cardFrame)
            return
        }
        deleteCard()
        cardFrame = glName(Gl::glGenFramebuffers)
        cardBuffer = glName(Gl::glGenRenderbuffers)
        Gl.glBindFramebuffer(Gl.GL_FRAMEBUFFER, cardFrame)
        Gl.glBindRenderbuffer(Gl.GL_RENDERBUFFER, cardBuffer)
        Gl.glRenderbufferStorage(Gl.GL_RENDERBUFFER, Gl.GL_RGBA8, width, height)
        Gl.glFramebufferRenderbuffer(Gl.GL_FRAMEBUFFER, Gl.GL_COLOR_ATTACHMENT0, Gl.GL_RENDERBUFFER, cardBuffer)
        val state = Gl.glCheckFramebufferStatus(Gl.GL_FRAMEBUFFER)
        check(state == Gl.GL_FRAMEBUFFER_COMPLETE) { "Can't show a diamond card of $width by $height: $state" }
        cardWide = width
        cardHigh = height
    }

    private fun lay(
        picture: Int,
        mesh: Int,
        count: Int,
        share: Int,
    ) {
        Gl.glBlendFuncSeparate(share, Gl.GL_ONE_MINUS_SRC_ALPHA, Gl.GL_ONE, Gl.GL_ONE_MINUS_SRC_ALPHA)
        Gl.glBindTexture(Gl.GL_TEXTURE_2D, picture)
        Gl.glBindVertexArray(mesh)
        Gl.glDrawArrays(Gl.GL_TRIANGLES, 0, count)
    }

    private fun tidy() {
        Gl.glBindVertexArray(0)
        Gl.glBindTexture(Gl.GL_TEXTURE_2D, 0)
        Gl.glUseProgram(0)
        Gl.glDisable(Gl.GL_BLEND)
        Gl.glDisable(Gl.GL_DEPTH_TEST)
        Gl.glDisable(Gl.GL_CULL_FACE)
        Gl.glColorMask(true, true, true, true)
        Gl.glDepthMask(true)
        Gl.glActiveTexture(Gl.GL_TEXTURE0)
    }

    private fun deleteGpu() {
        painter?.close()
        painter = null
        if (program != 0) Gl.glDeleteProgram(program)
        program = 0
        if (behind != 0) Gl.glDeleteTextures(1, intArrayOf(behind), 0)
        if (front != 0) Gl.glDeleteTextures(1, intArrayOf(front), 0)
        behind = 0
        front = 0
        if (cardMesh != 0) Gl.glDeleteVertexArrays(1, intArrayOf(cardMesh), 0)
        if (openingMesh != 0) Gl.glDeleteVertexArrays(1, intArrayOf(openingMesh), 0)
        cardMesh = 0
        openingMesh = 0
        sheet?.delete()
        sheet = null
        deleteCard()
        if (spareBuffers.isNotEmpty()) Gl.glDeleteBuffers(spareBuffers.size, spareBuffers.toIntArray(), 0)
        spareBuffers.clear()
        ready = false
    }

    private fun deleteCard() {
        if (cardFrame != 0) Gl.glDeleteFramebuffers(1, intArrayOf(cardFrame), 0)
        if (cardBuffer != 0) Gl.glDeleteRenderbuffers(1, intArrayOf(cardBuffer), 0)
        cardFrame = 0
        cardBuffer = 0
        cardWide = 0
        cardHigh = 0
    }

    /** @return the vertex array, how many corners it has, and how wide the scene is compared with the card */
    private fun mesh(corners: FloatArray): Triple<Int, Int, Float> {
        val count = corners.size / CORNER
        if (count == 0) return mesh(CARD)
        val rows = corners.toList().chunked(CORNER)
        val left = rows.minBy { it[2] }
        val right = rows.maxBy { it[2] }
        val span = right[2] - left[2]
        val scale = if (span == 0f) 1f else (right[0] - left[0]) / span
        val name = glName(Gl::glGenVertexArrays)
        val buffer = glName(Gl::glGenBuffers).also { spareBuffers += it }
        Gl.glBindVertexArray(name)
        Gl.glBindBuffer(Gl.GL_ARRAY_BUFFER, buffer)
        Gl.glBufferData(Gl.GL_ARRAY_BUFFER, corners.littleEndian(), Gl.GL_STATIC_DRAW)
        for (place in 0..1) {
            Gl.glEnableVertexAttribArray(place)
            Gl.glVertexAttribPointer(place, 2, Gl.GL_FLOAT, false, CORNER * 4, place * 8)
        }
        Gl.glBindVertexArray(0)
        return Triple(name, count, scale)
    }

    private fun upload(
        width: Int,
        height: Int,
        pixels: ByteArray,
    ): Int {
        val name = glName(Gl::glGenTextures)
        Gl.glBindTexture(Gl.GL_TEXTURE_2D, name)
        Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_WRAP_S, Gl.GL_CLAMP_TO_EDGE)
        Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_WRAP_T, Gl.GL_CLAMP_TO_EDGE)
        Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_MIN_FILTER, Gl.GL_LINEAR_MIPMAP_LINEAR)
        Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_MAG_FILTER, Gl.GL_LINEAR)
        Gl.glTexImage2D(Gl.GL_TEXTURE_2D, 0, Gl.GL_RGBA8, width, height, 0, Gl.GL_RGBA, Gl.GL_UNSIGNED_BYTE, pixels)
        Gl.glGenerateMipmap(Gl.GL_TEXTURE_2D)
        return name
    }

    /** What the scene is painted on. It has smooth edges, and has to be copied before it can be used. */
    private inner class SceneSheet(
        val side: Int,
    ) {
        private val buffers = IntArray(2).also { Gl.glGenRenderbuffers(2, it, 0) }
        private val frames = IntArray(2).also { Gl.glGenFramebuffers(2, it, 0) }
        val picture = glName(Gl::glGenTextures)

        init {
            Gl.glBindTexture(Gl.GL_TEXTURE_2D, picture)
            Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_WRAP_S, Gl.GL_CLAMP_TO_EDGE)
            Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_WRAP_T, Gl.GL_CLAMP_TO_EDGE)
            Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_MIN_FILTER, Gl.GL_LINEAR)
            Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_MAG_FILTER, Gl.GL_LINEAR)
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
            Gl.glBindFramebuffer(Gl.GL_READ_FRAMEBUFFER, frames[0])
            Gl.glBindFramebuffer(Gl.GL_DRAW_FRAMEBUFFER, frames[1])
            Gl.glBlitFramebuffer(0, 0, side, side, 0, 0, side, side, Gl.GL_COLOR_BUFFER_BIT, Gl.GL_NEAREST)
            Gl.glInvalidateFramebuffer(Gl.GL_READ_FRAMEBUFFER, 2, intArrayOf(Gl.GL_COLOR_ATTACHMENT0, Gl.GL_DEPTH_ATTACHMENT), 0)
        }

        fun delete() {
            Gl.glDeleteFramebuffers(2, frames, 0)
            Gl.glDeleteRenderbuffers(2, buffers, 0)
            Gl.glDeleteTextures(1, intArrayOf(picture), 0)
        }
    }

    private companion object {
        const val SAMPLES = 4
        const val SMALLEST = 64
        const val LARGEST = 1536
        const val CORNER = 4
        const val CARD_CORNERS = 6

        /** Place on the card, then on the picture. Pictures start with their upper row, so the top of the card is 0 there. */
        val CARD =
            floatArrayOf(
                0f, 0f, 0f, 1f,
                1f, 0f, 1f, 1f,
                0f, 1f, 0f, 0f,
                0f, 1f, 0f, 0f,
                1f, 0f, 1f, 1f,
                1f, 1f, 1f, 0f,
            )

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

        fun flip(
            pixels: ByteArray,
            width: Int,
            height: Int,
        ): ByteArray {
            val stride = width * 4
            val out = ByteArray(pixels.size)
            for (y in 0 until height) {
                pixels.copyInto(out, (height - 1 - y) * stride, y * stride, y * stride + stride)
            }
            return out
        }
    }
}
