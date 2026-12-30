package io.github.ih8legal.hearthsounds.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.ih8legal.hearthsounds.entrances.Camera
import io.github.ih8legal.hearthsounds.entrances.PlayedEntrance

/**
 * How the board is seen while a camera moves over it.
 *
 * @property wide how many times as much as usual can be seen
 * @property moved how far away everything is moved, in shares of the window's width, to the right and down
 */
class BoardView(
    val wide: Float,
    val moved: Offset,
) {
    val isAway get() = wide != 1f || moved != Offset.Zero

    companion object {
        val REST = BoardView(1f, Offset.Zero)
    }
}

/**
 * Where to paint an entrance, so that what lands there is where the card has its art.
 *
 * @param window the part of the screen that shows it
 * @param card where the card is on the screen
 */
class EntranceStand(
    private val played: PlayedEntrance,
    private val window: Rect,
    card: Rect,
) {
    private val cardWidth = card.width

    /** Where it lands, from the upper left corner of the window. */
    private val place = card.topLeft + placeOnBoard(card.size, played.look) - window.topLeft

    /** How many of the game's units fit next to each other at the end. */
    private val rest = window.width / unitOnBoard(card.size, played.look) * played.look.inScenes
    private val camera =
        (window.width / rest).let { unit -> Camera(played.entrance, played.look, rest, above = place.y * SEEN / unit, below = (window.height - place.y) / unit) }

    fun isFor(
        window: Rect,
        card: Rect,
    ) = window == this.window && card.width == cardWidth

    /** @param change how much it has turned into the card. The camera is at rest then, even if somebody was in a hurry. */
    fun at(
        moment: Double,
        change: Float,
    ): Shot {
        val sight = camera.at(moment)
        val still = soft(change * 2)
        val wide = sight.wide + (rest - sight.wide) * still
        val unit = window.width / wide
        val seen = Offset(sight.right, -sight.up) * ((1 - still) * unit)
        val (aside, above) = played.look.aside
        val middle = place - seen - Offset(aside, -above) * unit
        return Shot(middle.x / window.width to 1 - middle.y / window.height, wide, BoardView(wide / rest, -seen / window.width))
    }

    /**
     * @property middle where something lands, from the lower left corner and both from 0 to 1
     * @property wide how many units fit next to each other
     * @property view the same for the board
     */
    class Shot(
        val middle: Pair<Float, Float>,
        val wide: Float,
        val view: BoardView,
    )

    private companion object {
        /** The rest of what is above that place is behind the clock. */
        const val SEEN = 0.8f
    }
}
