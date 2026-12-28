@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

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

    /**
     * Runs [block] while Compose's context is current, then binds Compose's framebuffer again.
     * @throws IOException if the page has not drawn yet, or has no WebGL 2
     */
    fun <T> draw(block: () -> T): T {
        val renderTarget = target ?: throw IOException("WebGL isn't ready")
        context = renderTarget.webGLContext
        var held: Held<T>? = null
        var problem: Throwable? = null
        val ran =
            renderTarget.render {
                try {
                    held = Held(block())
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
