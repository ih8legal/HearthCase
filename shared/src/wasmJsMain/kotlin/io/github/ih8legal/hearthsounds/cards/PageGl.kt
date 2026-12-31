@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class, kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.ih8legal.hearthsounds.cards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.webgl.WebGLRenderTarget
import androidx.compose.ui.platform.webgl.rememberWebGLRenderTarget
import androidx.compose.ui.unit.IntSize
import io.github.ih8legal.hearthsounds.data.IOException
import org.khronos.webgl.WebGLRenderingContext

/**
 * Compose leaves behind what it needs to draw the page. Its samplers count more than what a texture says about itself, so
 * one that should repeat would only show its edge, and what it has switched off would stay off. Compose sets all of it
 * again for its next picture.
 */
@JsFun(
    """(gl) => {
      for (let unit = 0; unit < 16; unit++) gl.bindSampler(unit, null);
      for (const what of [gl.SCISSOR_TEST, gl.STENCIL_TEST, gl.CULL_FACE, gl.BLEND, gl.DEPTH_TEST]) gl.disable(what);
      gl.depthMask(true);
      gl.colorMask(true, true, true, true);
      gl.pixelStorei(gl.UNPACK_ALIGNMENT, 4);
      gl.pixelStorei(gl.UNPACK_ROW_LENGTH, 0);
      gl.pixelStorei(gl.UNPACK_FLIP_Y_WEBGL, false);
      gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, false);
      gl.pixelStorei(gl.PACK_ALIGNMENT, 4);
      gl.pixelStorei(gl.PACK_ROW_LENGTH, 0);
      gl.bindBuffer(gl.PIXEL_UNPACK_BUFFER, null);
      gl.bindBuffer(gl.PIXEL_PACK_BUFFER, null);
    }""",
)
private external fun startAnew(gl: WebGLRenderingContext)

/**
 * The page's one WebGL 2 context, which is also the one Compose draws with.
 * Closing it would take Compose's canvas with it, so [PageSession.close] does not.
 */
object PageGl {
    private var target: WebGLRenderTarget? = null

    var context: WebGLRenderingContext?
        get() = WebGl.context
        private set(value) {
            WebGl.context = value
        }

    fun attach(renderTarget: WebGLRenderTarget?) {
        target = renderTarget
        context = renderTarget?.webGLContext
    }

    /** Runs [block] for something that isn't shown yet. @see drawOn */
    fun <T> draw(block: (Int) -> T): T = drawOn(target ?: throw IOException("WebGL isn't ready"), block)

    /**
     * Runs [block] while Compose's context is current, then binds Compose's framebuffer again.
     *
     * @param renderTarget what is painted on. The graphics chip keeps it, so nothing has to be copied to show it on the page.
     * @param block gets the number of the framebuffer that belongs to it
     * @throws IOException if the page has not drawn yet, or has no WebGL 2
     */
    fun <T> drawOn(
        renderTarget: WebGLRenderTarget,
        block: (Int) -> T,
    ): T {
        context = renderTarget.webGLContext
        var held: Held<T>? = null
        var problem: Throwable? = null
        val ran =
            renderTarget.render {
                try {
                    startAnew(renderTarget.webGLContext)
                    held = Held(named(renderTarget.framebuffer, block))
                } catch (error: Throwable) {
                    problem = error
                } finally {
                    renderTarget.webGLContext.bindFramebuffer(WebGLRenderingContext.FRAMEBUFFER, renderTarget.framebuffer)
                }
            }
        if (!ran) throw IOException("WebGL isn't ready")
        problem?.let { throw it }
        return checkNotNull(held).value
    }
}

private class Held<T>(val value: T)

/** The session [CardPainter] keeps. It never destroys the page's context. */
object PageSession : GlSession {
    override fun use() {
        if (PageGl.context == null) error("WebGL isn't available")
    }

    override fun close() = Unit
}

/** Keeps one render target for the whole page, so every card paints into the same context. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun HoldPageGl() {
    val target = rememberWebGLRenderTarget(IntSize(2, 2))
    SideEffect { PageGl.attach(target) }
}
