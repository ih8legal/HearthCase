package io.github.ih8legal.hearthsounds.landing

import android.graphics.Bitmap
import io.github.ih8legal.hearthsounds.cards.FrameList
import io.github.ih8legal.hearthsounds.cards.of
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.DrawingLists
import io.github.ih8legal.hearthsounds.data.Loads
import io.github.ih8legal.hearthsounds.data.PartStore
import kotlinx.coroutines.CoroutineScope
import java.io.IOException

/** What is around a card on its page: a board of the game, and what a card leaves there when it lands. */
class LandingPictures(
    private val lists: DrawingLists<FrameList>,
    private val parts: PartStore,
    scope: CoroutineScope,
) {
    private val pictures = Loads<String, Bitmap>(scope, most = 5)

    /**
     * Clouds of dust. There are four, two by two.
     *
     * @throws IOException if they can't be loaded, like the others
     */
    suspend fun dust(index: CardIndex): Bitmap = load("dust", index, FrameList::dust) { it.picture(LandingPixels.DUST) }

    /** Cracks that glow. This is light, so it is black where nothing is. */
    suspend fun cracks(index: CardIndex): Bitmap = load("cracks", index, FrameList::cracks) { it.picture(LandingPixels.GLOW) }

    /** The closed doors in front of a weapon, with some of what is around them. */
    suspend fun doors(index: CardIndex): Bitmap = load("doors", index, FrameList::doors) { it.picture(LandingPixels.WHITE) }

    /** The ground for the cards on the board that came with a card set, or on the first board. */
    suspend fun board(
        set: String,
        index: CardIndex,
    ): Bitmap =
        load("board $set", index, { it.board(set) }) {
            val part = LandingPixels.BOARD
            val colors = it.colors(LandingPixels.WHITE, part)
            picture(Ground.withoutLine(colors, part.width(), part.top), part.width())
        }

    /** Loads the ground that came with a card set from the internet, if it isn't on the phone. */
    suspend fun fetchBoardAhead(
        set: String,
        index: CardIndex,
        parts: PartStore,
        fetch: (String) -> ByteArray,
    ) {
        val list = lists.of(index, fetch).content
        list.board(set)?.let { parts.fetchAhead(list.texture(it).place, list.servers) }
    }

    private suspend fun load(
        name: String,
        index: CardIndex,
        number: (FrameList) -> Int?,
        draw: (Texture) -> Bitmap,
    ): Bitmap =
        pictures.get("$name ${index.frames}") {
            val list = lists.of(index).content
            val source = list.texture(number(list) ?: throw IOException("The list has no $name"))
            parts.load(source.place, list.servers) { bytes -> draw(Texture(source.width, source.height, source.pixels(bytes))) }
        }

    /** @property rgba its pixels, the lowest row first */
    private class Texture(
        val width: Int,
        val height: Int,
        val rgba: ByteArray,
    ) {
        /** The colors of a part of it, the highest row first. */
        fun colors(
            light: LandingLight,
            part: LandingPart,
        ): IntArray = LandingPixels.colors(width, height, rgba, light, part)

        fun picture(light: LandingLight): Bitmap = picture(colors(light, LandingPart(0, 0, width, height)), width)
    }

    private companion object {
        fun picture(
            colors: IntArray,
            width: Int,
        ): Bitmap = Bitmap.createBitmap(colors, width, colors.size / width, Bitmap.Config.ARGB_8888)
    }
}
