package io.github.ih8legal.hearthsounds.art

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.painter.Painter
import io.github.ih8legal.hearthsounds.data.BrowserDrawingLists
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.GameServers
import io.github.ih8legal.hearthsounds.data.IOException
import io.github.ih8legal.hearthsounds.data.Loads
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.yield
import kotlinx.serialization.json.Json
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader

private const val OPAQUE = 0xFF000000.toInt()

/** Everything it takes to draw a golden or signature version, the same parts as the app's [LoadedLook]. */
class BrowserLoadedLook(
    val look: Look,
    val textures: Map<Int, BrowserTexture>,
    /** The picture inside the bars, in pixels of the main texture and from the top of the screen. */
    val inside: ArtTrim.Bounds,
) {
    private var shownAt = 0L

    /** How long this has been moving. The full screen goes on where the card's page was. */
    fun seconds(now: Long): Double {
        if (shownAt == 0L) shownAt = now
        return (now - shownAt) / 1e9
    }
}

/** Raw pixels, lowest row first, and the picture Skia samples. Skia premultiplies them as it samples, like Android. */
class BrowserTexture(
    val pixels: ByteArray,
    val image: Image,
    val source: TextureSource,
)

/**
 * Loads golden and signature art for the website: the set's list from `lists/art/`, then the textures through the relay.
 * Textures are fetched one after another. The page has one thread, so a pause is worth more than doing them together.
 */
class BrowserArtStore(
    scope: CoroutineScope,
    private val lists: BrowserDrawingLists<ArtList> =
        BrowserDrawingLists({ Json { ignoreUnknownKeys = true }.decodeFromString<ArtList>(it) }),
    private val servers: GameServers = GameServers(),
) {
    private val looks = Loads<String, BrowserLoadedLook>(scope, most = 6)

    suspend fun load(
        card: Card,
        version: ArtVersion,
        index: CardIndex,
    ): Result<BrowserLoadedLook> {
        val mark = index.set(card.set)?.art.orEmpty()
        val result =
            runCatching {
                looks.get("${card.id} ${version.code} $mark") {
                    make(card, version, lists.get(card.set, mark, index.schema).content)
                }
            }
        currentCoroutineContext().ensureActive()
        return result
    }

    private suspend fun make(
        card: Card,
        version: ArtVersion,
        list: ArtList,
    ): BrowserLoadedLook {
        val look = list.look(card.id, version.code) ?: throw IOException("The list doesn't say how to draw ${card.id} ${version.code}")
        val loaded = LinkedHashMap<Int, BrowserTexture>()
        for (number in look.textures) {
            yield()
            loaded[number] = texture(list.texture(number), list.servers)
        }
        val main = loaded.getValue(look.main)
        val inside =
            ArtTrim.bounds(main.source.width, main.source.height, inside = 3) { x, y ->
                main.color(x, main.source.height - 1 - y) or OPAQUE
            }
        return BrowserLoadedLook(look, loaded, inside)
    }

    private suspend fun texture(
        source: TextureSource,
        from: List<String>,
    ): BrowserTexture {
        val packed = servers.fetch(from, source.place) { it }
        val pixels = TextureFormat.decodePausing(packed, source.width, source.height, source.format)
        val info = ImageInfo(source.width, source.height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
        val image = Image.makeRaster(info, pixels, source.width * 4)
        return BrowserTexture(pixels, image, source)
    }
}

/** Draws golden or signature art as it is after a number of [seconds]. The program is the app's. */
class BrowserLookPainter(
    val art: BrowserLoadedLook,
    withBars: Boolean = false,
) : Painter() {
    var seconds by mutableDoubleStateOf(0.0)

    private val program =
        LookShader(art.look) { texture ->
            val source = art.textures.getValue(texture).source
            source.width to source.height
        }

    private val effect = RuntimeEffect.makeForShader(program.source)

    private val children: Map<String, Shader> =
        program.textures.mapValues { (_, texture) ->
            val loaded = art.textures.getValue(texture)
            val across = if (loaded.source.tilesAcross) FilterTileMode.REPEAT else FilterTileMode.CLAMP
            val up = if (loaded.source.tilesUp) FilterTileMode.REPEAT else FilterTileMode.CLAMP
            loaded.image.makeShader(across, up, SamplingMode.LINEAR)
        }

    private val builder =
        RuntimeShaderBuilder(effect).apply {
            for ((name, shader) in children) child(name, shader)
        }

    private val paint = Paint()

    private val main = art.textures.getValue(art.look.main).source
    private val inside = if (withBars) ArtTrim.Bounds(0, 0, main.width, main.height) else art.inside
    private val left = inside.left.toFloat() / main.width
    private val top = inside.top.toFloat() / main.height
    private val width = (inside.right - inside.left).toFloat() / main.width
    private val height = (inside.bottom - inside.top).toFloat() / main.height

    override val intrinsicSize = Size(width * SIDE, height * SIDE)

    override fun DrawScope.onDraw() {
        // Up is up for the game, but down on a screen. The same numbers as the app's LookPainter.
        builder.uniform("window", left, 1 - top, width / size.width, -height / size.height)
        for ((name, numbers) in program.numbers(seconds)) builder.uniform(name, numbers)
        val shader = builder.makeShader()
        paint.shader = shader
        drawIntoCanvas { it.nativeCanvas.drawRect(Rect.makeWH(size.width, size.height), paint) }
        shader.close()
    }

    private companion object {
        const val SIDE = 512
    }
}

/** A pixel of [pixels] as ARGB. [y] counts from the first stored row, which is the bottom of the picture. */
private fun BrowserTexture.color(x: Int, y: Int): Int {
    val i = (y * source.width + x) * 4
    val red = pixels[i].toInt() and 255
    val green = pixels[i + 1].toInt() and 255
    val blue = pixels[i + 2].toInt() and 255
    val alpha = pixels[i + 3].toInt() and 255
    return (alpha shl 24) or (red shl 16) or (green shl 8) or blue
}
