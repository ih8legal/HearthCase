package io.github.ih8legal.hearthsounds.entrances

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.webgl.WebGLRenderTarget
import io.github.ih8legal.hearthsounds.cards.Gl
import io.github.ih8legal.hearthsounds.cards.PageGl

/** Paints one entrance onto what the page shows, with the page's one WebGL context. The phone has a `Surface` for that. */
@OptIn(ExperimentalComposeUiApi::class)
class WebEntranceStage(
    scene: WebEntranceScene,
) {
    private var drawn: EntranceGl? = null
    private var minion = 0
    private var before = 0

    init {
        PageGl.draw { screen ->
            minion = uploadBoard(scene.minion, scene.minionWide, scene.minionHigh)
            before =
                if (scene.before == null) {
                    0
                } else {
                    uploadBoard(scene.before, scene.beforeWide, scene.beforeHigh)
                }
            drawn =
                EntranceGl(
                    scene.entrance,
                    scene.textures,
                    scene.meshes,
                    scene.look,
                    minion,
                    before.takeIf { it != 0 },
                    screen,
                )
        }
    }

    /** Paints a moment on what the page shows. */
    fun draw(
        on: WebGLRenderTarget,
        middle: Pair<Float, Float>,
        wide: Float,
        moment: Double,
        near: Float,
        frame: BoardFrame?,
        pose: Pose?,
    ) = PageGl.drawOn(on) { screen ->
        val painter = checkNotNull(drawn)
        painter.screen = screen
        painter.draw(on.size.width, on.size.height, middle, wide, moment, near, frame, pose)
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
            }
        }
    }
}
