package io.github.ih8legal.hearthsounds.entrances

import android.graphics.Bitmap
import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.cards.CardPictures
import io.github.ih8legal.hearthsounds.cards.LoadedPixels
import io.github.ih8legal.hearthsounds.cards.boardLook
import io.github.ih8legal.hearthsounds.cards.heroBefore
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.Loads
import io.github.ih8legal.hearthsounds.data.PUBLISHED
import io.github.ih8legal.hearthsounds.data.PartStore
import io.github.ih8legal.hearthsounds.data.keep
import io.github.ih8legal.hearthsounds.models.ModelPoints
import io.github.ih8legal.hearthsounds.models.loadScene
import io.github.ih8legal.hearthsounds.models.loadedWith
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * Everything it takes to show how a card comes into play.
 *
 * @property minion what the card looks like on the board
 * @property look what kind of thing that is
 * @property before the hero that has to go for this one, if it is one
 */
class EntranceScene(
    override val entrance: Entrance,
    override val look: BoardLook,
    val minion: Bitmap,
    val before: Bitmap?,
    val textures: Map<Int, LoadedPixels>,
    val meshes: Map<Int, ModelPoints>,
) : PlayedEntrance

/**
 * Loads how the game's best cards come into play: the file that says what happens, and the textures and meshes for it.
 *
 * @param bundled opens one of the app's own files
 * @param folder where the files are kept that didn't come with the app
 * @param fetch loads something from the internet
 * @param read makes an entrance from its text, or throws an [IllegalArgumentException] if that makes no sense
 */
class Entrances(
    private val bundled: (String) -> InputStream,
    private val folder: File,
    private val fetch: (String) -> ByteArray,
    private val read: (String) -> Entrance,
    private val parts: PartStore,
    private val pictures: CardPictures,
    scope: CoroutineScope,
) {
    /** They take a lot of memory, and nobody watches two of them at once. */
    private val scenes = Loads<String, EntranceScene>(scope, most = 1)

    /** @throws IOException if something for it can't be loaded, or if the card just comes into play like most others */
    suspend fun load(
        card: Card,
        index: CardIndex,
    ): EntranceScene {
        val name = card.scene
        val look = card.boardLook
        if (name == null || look == null) throw IOException("${card.id} has no entrance of its own")
        return scenes.get("${card.id} ${index.built}") {
            coroutineScope {
                val minion = async { pictures.drawOnce(card, index, WIDTH, onBoard = true) }
                val before = async { index.heroBefore(card)?.let { pictures.drawOnce(it, index, WIDTH, onBoard = true) } }
                val entrance = find(name, index.schema)
                parts.loadScene(entrance, entrance.usedTextures, entrance.usedMeshes) { loads ->
                    EntranceScene(
                        entrance,
                        look,
                        minion.await(),
                        before.await(),
                        entrance.usedTextures.loadedWith(loads::texture),
                        entrance.usedMeshes.loadedWith(loads::points),
                    )
                }
            }
        }
    }

    /**
     * Loads what the entrance needs from the internet, if it isn't on the phone. After that it starts almost right away.
     *
     * @param fetch loads something from the internet, but only as long as that is allowed for this
     * @throws IOException if something can't be loaded
     */
    suspend fun fetchAhead(
        name: String,
        index: CardIndex,
        parts: PartStore,
        fetch: (String) -> ByteArray,
    ) {
        val entrance = withContext(Dispatchers.IO) { find(name, index.schema, fetch) }
        val textures = entrance.usedTextures.map { entrance.texture(it).place }
        val pieces = entrance.usedMeshes.map(entrance::mesh).flatMap { listOf(it.pointsPiece, it.cornersPiece) }.distinct().map(entrance::piece)
        try {
            coroutineScope { for (place in textures + pieces) launch { parts.fetchAhead(place, entrance.servers) } }
        } finally {
            parts.makeRoom()
        }
    }

    /** Its name comes from what is in it, so there is never a newer one with the same name. */
    private fun find(
        name: String,
        schema: Int,
        fetch: (String) -> ByteArray = this.fetch,
    ): Entrance {
        val saved = File(folder, "$name.json")
        val onPhone = listOf(saved::inputStream) + { bundled("entrances/$name.json") }
        val found = onPhone.firstNotNullOfOrNull { open -> runCatching { open().use { it.readBytes() } }.getOrNull() }
        val bytes = found ?: fetch("$PUBLISHED/entrances-$schema/$name.json.gz").also(saved::keep)
        return try {
            read(bytes.decodeToString())
        } catch (e: IllegalArgumentException) {
            saved.delete()
            throw IOException("The entrance $name can't be read", e)
        }
    }

    private companion object {
        /** The card's page and the board on it need the same pictures. Then each of them is only painted once. */
        const val WIDTH = 1200
    }
}
