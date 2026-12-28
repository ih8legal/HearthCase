@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.ih8legal.hearthsounds.entrances

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import io.github.ih8legal.hearthsounds.cards.BrowserCards
import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.cards.Gl
import io.github.ih8legal.hearthsounds.cards.LoadedPixels
import io.github.ih8legal.hearthsounds.cards.PageGl
import io.github.ih8legal.hearthsounds.cards.boardLook
import io.github.ih8legal.hearthsounds.cards.glName
import io.github.ih8legal.hearthsounds.cards.glProgram
import io.github.ih8legal.hearthsounds.cards.heroBefore
import io.github.ih8legal.hearthsounds.data.BrowserCache
import io.github.ih8legal.hearthsounds.data.BrowserParts
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.GameParts
import io.github.ih8legal.hearthsounds.data.IOException
import io.github.ih8legal.hearthsounds.data.Loads
import io.github.ih8legal.hearthsounds.data.PUBLISHED_LISTS
import io.github.ih8legal.hearthsounds.data.browserFetchGunzipText
import io.github.ih8legal.hearthsounds.data.browserFetchText
import io.github.ih8legal.hearthsounds.models.ModelPoints
import io.github.ih8legal.hearthsounds.models.ModelProgram
import io.github.ih8legal.hearthsounds.models.loadScene
import io.github.ih8legal.hearthsounds.models.loadedWith
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.yield
import kotlinx.serialization.json.Json
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo

/**
 * One entrance the website can draw. [minion] and [before] are the pictures on the board. Their pixels are already
 * multiplied by their alpha, which is how the phone uploads them.
 */
class WebEntranceScene(
    override val entrance: Entrance,
    override val look: BoardLook,
    val minion: ByteArray,
    val minionWide: Int,
    val minionHigh: Int,
    val before: ByteArray?,
    val beforeWide: Int,
    val beforeHigh: Int,
    val textures: Map<Int, LoadedPixels>,
    val meshes: Map<Int, ModelPoints>,
) : PlayedEntrance

/**
 * Loads an entrance the way the phone does: the file from `lists/entrances` or the published list, then its textures
 * and meshes through the relay. Nothing of the art is kept in the repo.
 */
class BrowserEntrances(
    private val cards: BrowserCards,
    private val parts: GameParts = BrowserParts(),
    scope: CoroutineScope,
) {
    private val scenes = Loads<String, WebEntranceScene>(scope, most = 1L)
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = BrowserCache("hearthsounds-entrances")

    /** @throws IOException if it has no entrance, or something for it can't be loaded */
    suspend fun load(
        card: Card,
        index: CardIndex,
    ): WebEntranceScene {
        val name = card.scene
        val look = card.boardLook
        if (name == null || look == null) throw IOException("${card.id} has no entrance of its own")
        return scenes.get("${card.id} ${index.built}") {
            coroutineScope {
                val minion = async { rgba(cards.card(card, index, BOARD, onBoard = true)) }
                val before =
                    async {
                        index.heroBefore(card)?.let { rgba(cards.card(it, index, BOARD, onBoard = true)) }
                    }
                val entrance = read(name, index.schema)
                parts.loadScene(entrance, entrance.usedTextures, entrance.usedMeshes) { loads ->
                    val hero = before.await()
                    val token = minion.await()
                    WebEntranceScene(
                        entrance,
                        look,
                        token.first,
                        token.second,
                        token.third,
                        hero?.first,
                        hero?.second ?: 0,
                        hero?.third ?: 0,
                        entrance.usedTextures.loadedWith(loads::texture),
                        entrance.usedMeshes.loadedWith(loads::points),
                    )
                }
            }
        }
    }

    /**
     * Tries every entrance's programs. The pictures are not drawn: there are about 800, and each one downloads meshes.
     * Prints `ENTRANCE-FAIL` for a file that can't be read or a program that doesn't compile.
     */
    suspend fun checkAll(index: CardIndex) {
        val names = index.cards.mapNotNull { it.scene }.distinct()
        println("ENTRANCE-COUNT ${names.size}")
        var tries = 0
        while (true) {
            try {
                PageGl.draw { }
                break
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (tries++ > 10) {
                    println("ENTRANCE-FAIL check: ${e.message}")
                    markEntranceCheck("done")
                    return
                }
            }
        }
        var failed = 0
        val programs = LinkedHashMap<Pair<String, Boolean>, MutableList<String>>()
        for (name in names) {
            try {
                val entrance = read(name, index.schema)
                for (thing in entrance.things) {
                    val fragment =
                        ModelProgram(thing.paint) { number ->
                            val source = runCatching { entrance.texture(number) }.getOrNull()
                            (source?.tilesAcross == true) to (source?.tilesUp == true)
                        }.fragment
                    programs.getOrPut(fragment to (thing.bones != null)) { mutableListOf() }.add(name)
                }
                println("ENTRANCE-OK $name")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed++
                println("ENTRANCE-FAIL $name: ${e.message}")
            }
            yield()
        }
        try {
            PageGl.draw {
                for ((program, usedBy) in programs) {
                    val (fragment, bones) = program
                    try {
                        val vertex = if (bones) ModelProgram.VERTEX_WITH_BONES else ModelProgram.VERTEX
                        Gl.glDeleteProgram(glProgram(vertex, fragment))
                    } catch (e: IllegalStateException) {
                        failed++
                        val who = usedBy.distinct().take(3).joinToString()
                        println("ENTRANCE-FAIL program ($who): ${e.message}")
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failed++
            println("ENTRANCE-FAIL programs: ${e.message}")
        }
        println("ENTRANCE-CHECK-DONE $failed")
        markEntranceCheck("done")
    }

    private suspend fun read(
        name: String,
        schema: Int,
    ): Entrance {
        val text = text(name, schema)
        return try {
            json.decodeFromString<Entrance>(text)
        } catch (e: Exception) {
            cache.delete("$name.json")
            throw IOException("The entrance $name can't be read", e)
        }
    }

    private suspend fun text(
        name: String,
        schema: Int,
    ): String {
        val key = "$name.json"
        runCatching { cache.getText(key) }.getOrNull()?.let { return it }
        val bundled = runCatching { browserFetchText("/lists/entrances/$name.json") }.getOrNull()
        if (bundled != null && bundled.status == 200 && bundled.text.isNotEmpty()) {
            runCatching { cache.putText(key, bundled.text) }
            return bundled.text
        }
        val published = browserFetchGunzipText("$PUBLISHED_LISTS/entrances-$schema/$name.json.gz")
        if (published.status != 200 || published.text.isEmpty()) {
            throw IOException("The entrance $name answered ${published.status}")
        }
        runCatching { cache.putText(key, published.text) }
        return published.text
    }

    private companion object {
        const val BOARD = 900
    }
}

/** RGBA, the top row first, with the color already multiplied by the alpha. */
internal fun rgba(image: ImageBitmap): Triple<ByteArray, Int, Int> {
    val (width, height) = image.width to image.height
    val argb = IntArray(width * height)
    image.readPixels(argb)
    val bytes = ByteArray(width * height * 4)
    for (i in argb.indices) {
        val pixel = argb[i]
        val alpha = (pixel ushr 24) and 255
        val red = (pixel ushr 16) and 255
        val green = (pixel ushr 8) and 255
        val blue = pixel and 255
        val at = i * 4
        bytes[at] = (red * alpha / 255).toByte()
        bytes[at + 1] = (green * alpha / 255).toByte()
        bytes[at + 2] = (blue * alpha / 255).toByte()
        bytes[at + 3] = alpha.toByte()
    }
    return Triple(bytes, width, height)
}

/** One picture from the page's context, the top row first. */
internal fun topFirst(pixels: ByteArray, width: Int, height: Int): ImageBitmap {
    val stride = width * 4
    val flipped = ByteArray(pixels.size)
    for (y in 0 until height) pixels.copyInto(flipped, (height - 1 - y) * stride, y * stride, y * stride + stride)
    val info = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
    val bitmap = Bitmap.makeFromImage(Image.makeRaster(info, flipped, stride))
    return bitmap.setImmutable().asComposeImageBitmap()
}

internal fun uploadBoard(pixels: ByteArray, width: Int, height: Int): Int {
    val name = glName(Gl::glGenTextures)
    Gl.glBindTexture(Gl.GL_TEXTURE_2D, name)
    Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_WRAP_S, Gl.GL_CLAMP_TO_EDGE)
    Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_WRAP_T, Gl.GL_CLAMP_TO_EDGE)
    Gl.glTexParameteri(Gl.GL_TEXTURE_2D, Gl.GL_TEXTURE_MIN_FILTER, Gl.GL_LINEAR_MIPMAP_LINEAR)
    Gl.glTexImage2D(Gl.GL_TEXTURE_2D, 0, Gl.GL_RGBA8, width, height, 0, Gl.GL_RGBA, Gl.GL_UNSIGNED_BYTE, pixels)
    Gl.glGenerateMipmap(Gl.GL_TEXTURE_2D)
    return name
}

@JsFun("(value) => { document.documentElement.dataset.entrance = value; }")
internal external fun markEntrance(value: String)

@JsFun("(value) => { document.documentElement.dataset.entranceCheck = value; }")
internal external fun markEntranceCheck(value: String)
