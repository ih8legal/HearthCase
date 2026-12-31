package io.github.ih8legal.hearthsounds.entrances

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLUtils
import android.view.Surface
import io.github.ih8legal.hearthsounds.cards.Gl
import io.github.ih8legal.hearthsounds.cards.GlContext
import io.github.ih8legal.hearthsounds.cards.checkGl
import io.github.ih8legal.hearthsounds.cards.glName

/**
 * Paints how a card comes into play on a part of the screen, which can be seen through where nothing is. The drawing is
 * [EntranceGl]. This only keeps the phone's window. It belongs to the thread that makes it.
 */
internal class EntranceStage(
    window: Surface,
    scene: EntranceScene,
) {
    private val gl = GlContext(window, isDeep = true)
    private var drawn: EntranceGl? = null

    init {
        try {
            val minion = upload(scene.minion)
            val before = scene.before?.let(::upload)
            drawn = EntranceGl(scene.entrance, scene.textures, scene.meshes, scene.look, minion, before)
            checkGl()
            gl.show()
        } catch (e: IllegalStateException) {
            close()
            throw e
        }
    }

    /**
     * Shows a moment. They have to come one after the other.
     *
     * @param width of the window, in pixels
     * @param middle where the minion lands in the window, both from 0 to 1 and from its lower left corner
     * @param wide how many units of the game's board fit next to each other
     * @param near one divided by how many units the eye is above the board
     * @param frame the part of the window with the board, if there is more
     * @param pose how to paint a minion now
     */
    fun draw(
        width: Int,
        height: Int,
        middle: Pair<Float, Float>,
        wide: Float,
        moment: Double,
        near: Float,
        frame: BoardFrame?,
        pose: Pose?,
    ) {
        checkNotNull(drawn).draw(width, height, middle, wide, moment, near, frame, pose)
        checkGl()
        gl.show()
    }

    fun close() {
        drawn?.close()
        drawn = null
        gl.close()
    }

    /** The picture already has its alpha in its colors, which is how the board paints it. */
    private fun upload(bitmap: Bitmap): Int {
        val picture = glName(Gl::glGenTextures)
        Gl.glBindTexture(Gl.GL_TEXTURE_2D, picture)
        Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_WRAP_S, Gl.GL_CLAMP_TO_EDGE)
        Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_WRAP_T, Gl.GL_CLAMP_TO_EDGE)
        Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_MIN_FILTER, Gl.GL_LINEAR_MIPMAP_LINEAR)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
        Gl.glGenerateMipmap(Gl.GL_TEXTURE_2D)
        return picture
    }
}
