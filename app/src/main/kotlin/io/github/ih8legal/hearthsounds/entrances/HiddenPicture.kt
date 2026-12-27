package io.github.ih8legal.hearthsounds.entrances

import android.opengl.GLES30
import io.github.ih8legal.hearthsounds.cards.glName
import kotlinx.serialization.Serializable

/**
 * A picture of some of an entrance's things. Nobody sees these things themselves: something else shows the picture, such
 * as a square with a hole's shape. So it has to be taken again for each moment, before everything else is painted.
 */
@Serializable
class HiddenPicture(
    /** How many pixels wide and high it is in the game. */
    private val size: List<Int>,
    /** The middle of what it shows. */
    private val middle: List<Float>,
    /** How wide and high that is. Both are less than 0 if the picture is turned half around. */
    private val wide: List<Float>,
    /** The highest and the lowest place that can be seen on it. */
    private val heights: List<Float>,
    /** What is there before anything is painted: red, green, blue, and alpha. Without that, nothing can be seen through it. */
    val clear: List<Float>,
) {
    /** On a phone the game's own would look blurred, so there are more pixels here. */
    val pixels: Pair<Int, Int> get() = size[0] * SHARPER to size[1] * SHARPER

    /** Its camera is right above it, and what is closer to it isn't larger. */
    val lens: Lens
        get() {
            val (across, up) = 2 / wide[0] to 2 / wide[1]
            val (top, bottom) = heights
            return Lens(
                view = floatArrayOf(across, -middle[0] * across, up, -middle[2] * up),
                near = 0f,
                raised = -(top + bottom) / 2,
                deep = (top - bottom) / 2,
            )
        }
}

private const val SHARPER = 2

/** How a picture shows what is on the board, with the numbers for the program that paints it, see ModelProgram.VERTEX. */
class Lens(
    val view: FloatArray,
    near: Float,
    raised: Float,
    deep: Float,
) {
    val near = floatArrayOf(near)
    val raised = floatArrayOf(raised)
    val deep = floatArrayOf(deep)
}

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
