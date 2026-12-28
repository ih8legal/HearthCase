package io.github.ih8legal.hearthsounds.models

import io.github.ih8legal.hearthsounds.art.ArtVersion
import io.github.ih8legal.hearthsounds.cards.BrowserCards
import io.github.ih8legal.hearthsounds.cards.BrowserDiamondFrame
import io.github.ih8legal.hearthsounds.cards.CardBox
import io.github.ih8legal.hearthsounds.cards.Gl
import io.github.ih8legal.hearthsounds.cards.LoadedPixels
import io.github.ih8legal.hearthsounds.cards.PageGl
import io.github.ih8legal.hearthsounds.cards.glProgram
import io.github.ih8legal.hearthsounds.data.BrowserDrawingLists
import io.github.ih8legal.hearthsounds.data.BrowserParts
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.GameParts
import io.github.ih8legal.hearthsounds.data.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.yield
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

/** A diamond card the website can draw. The [clock] is the same one on the page and in full screen. */
class BrowserDiamondScene(
    val model: Model,
    val frame: BrowserDiamondFrame,
    val textures: Map<Int, LoadedPixels>,
    val meshes: Map<Int, ModelPoints>,
    val clock: ModelClock,
)

/**
 * Loads diamond cards the way the phone's `DiamondCards` does: one list, then the meshes and textures of one scene,
 * then the two pictures of its frame.
 */
class BrowserDiamonds(
    private val cards: BrowserCards,
    private val lists: BrowserDrawingLists<ModelList> =
        BrowserDrawingLists({ Json { ignoreUnknownKeys = true }.decodeFromString<ModelList>(it) }),
    private val parts: GameParts = BrowserParts(),
) {
    private val gate = Mutex()
    private var keptKey: String? = null
    private var kept: BrowserDiamondScene? = null

    /** The page and the full screen share this, so the scene goes on from the same moment. */
    suspend fun load(
        card: Card,
        index: CardIndex,
    ): BrowserDiamondScene {
        val key = "${card.id} ${index.built}"
        return gate.withLock {
            if (keptKey == key) return@withLock checkNotNull(kept)
            val list = lists.get(MODELS, index.models, index.schema)
            make(card, index, list.content, SHARP).also {
                kept = it
                keptKey = key
            }
        }
    }

    /**
     * Tries every diamond card: each program has to compile, and each picture has to change from one moment to the next.
     * Prints `DIAMOND-FAIL` for the ones that don't.
     */
    suspend fun checkAll(index: CardIndex) {
        val cards = index.cards.filter { ArtVersion.DIAMOND in ArtVersion.of(it) }
        println("DIAMOND-COUNT ${cards.size}")
        PageGl.draw { } // Throws if the page's context is not ready yet. The check tries again.
        val found = lists.get(MODELS, index.models, index.schema)
        val list = found.content
        val programs = LinkedHashSet<String>()
        for (card in cards) {
            val model = list.model(card.id)
            if (model == null) {
                println("DIAMOND-FAIL ${card.id}: no scene")
                continue
            }
            for (thing in model.things) {
                programs +=
                    ModelProgram(thing.paint) { number ->
                        list.texture(number).let { it.tilesAcross to it.tilesUp }
                    }.fragment
            }
        }
        try {
            PageGl.draw {
                for (fragment in programs) {
                    try {
                        Gl.glDeleteProgram(glProgram(ModelProgram.VERTEX, fragment))
                    } catch (e: IllegalStateException) {
                        println("DIAMOND-FAIL program: ${e.message}")
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            println("DIAMOND-FAIL programs: ${e.message}")
        }
        for (card in cards) {
            val model = list.model(card.id) ?: continue
            var stage: WebDiamondStage? = null
            try {
                val scene = make(card, index, list, CHECK_WIDE)
                stage = WebDiamondStage(scene)
                val high = (CHECK_WIDE / CardBox.RATIO).roundToInt()
                val first = stage.pixels(model.length * 0.05, 1.0, CHECK_WIDE, high)
                val second = stage.pixels(model.length * 0.8, 2.4, CHECK_WIDE, high)
                when {
                    !showsACard(first, CHECK_WIDE, high) -> println("DIAMOND-FAIL ${card.id}: nothing was drawn")
                    !moved(first, second) -> println("DIAMOND-FAIL ${card.id}: the picture did not change")
                    else -> println("DIAMOND-OK ${card.id}")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                println("DIAMOND-FAIL ${card.id}: ${e.message}")
            } finally {
                stage?.close()
                yield()
            }
        }
        println("DIAMOND-CHECK-DONE")
    }

    private suspend fun make(
        card: Card,
        index: CardIndex,
        list: ModelList,
        width: Int,
    ): BrowserDiamondScene {
        val model = list.model(card.id) ?: throw IOException("The list has no scene for ${card.id}")
        val textures = model.textures + listOfNotNull(model.backdrop)
        return parts.loadScene(list, textures, model.meshes + listOfNotNull(model.plane, model.wall)) { loads ->
            val frame =
                cards.diamondFrame(
                    card,
                    index,
                    width,
                    backdrop = model.backdrop?.let { loads.texture(it) },
                    window = model.plane?.let { loads.mesh(it) },
                    wall = model.wall?.let { loads.mesh(it) },
                )
            BrowserDiamondScene(
                model,
                frame,
                model.textures.loadedWith(loads::texture),
                model.meshes.loadedWith(loads::points),
                ModelClock(model.length, model.idle),
            )
        }
    }

    private companion object {
        const val MODELS = "diamonds"

        /** The same sharpness the phone asks for. The view on screen can be smaller; the frame stays sharp. */
        const val SHARP = 1200
        const val CHECK_WIDE = 300
    }
}

/** A corner of a diamond card is empty, and the picture itself is not. */
private fun showsACard(
    pixels: ByteArray,
    width: Int,
    height: Int,
): Boolean {
    if (pixels.size < width * height * 4) return false
    if ((pixels[3].toInt() and 255) > 16) return false
    val x = width / 2
    val y = height / 3
    return (pixels[(y * width + x) * 4 + 3].toInt() and 255) > 200
}

private fun moved(
    before: ByteArray,
    after: ByteArray,
): Boolean {
    if (before.size != after.size) return true
    var changed = 0
    for (i in before.indices) {
        val difference = (before[i].toInt() and 255) - (after[i].toInt() and 255)
        if (difference > 12 || difference < -12) {
            changed++
            if (changed > 80) return true
        }
    }
    return false
}
