package io.github.ih8legal.hearthsounds.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.cards.CardBox
import io.github.ih8legal.hearthsounds.entrances.Camera
import io.github.ih8legal.hearthsounds.entrances.PlayedEntrance
import kotlin.math.min

/**
 * Where to paint an entrance, so that what lands there is as large as the card.
 *
 * @param window the part of the screen that shows it
 * @param card where the card is on the screen
 */
class EntranceStand(
    private val played: PlayedEntrance,
    private val window: Rect,
    card: Rect,
) {
    private val unit = card.width / CardBox.CARD.width

    /** The middle of the card, from the lower left corner of the window. */
    private val middle = (card.topLeft + middleOfCard(card.size)).let { Offset(it.x - window.left, window.bottom - it.y) }

    private val size = played.look.at(0f).size
    private val camera: Camera

    init {
        val up = middle.y + BoardLook.MIDDLE * unit
        val rest = window.width / unit * played.look.inScenes / size
        camera = Camera(played.entrance, played.look, rest, tall = 2 * min(up, window.height - up) / window.width)
    }

    fun isFor(
        window: Rect,
        card: Rect,
    ) = window == this.window && card.width / CardBox.CARD.width == unit

    /** Gives where it lands, both from 0 to 1, and how many units fit next to each other. */
    fun at(
        moment: Double,
        change: Float,
    ): Pair<Pair<Float, Float>, Float> {
        val sight = camera.at(moment)
        // While it turns into the card, both have to be in the same place.
        val spot = played.look.at(moves(change))
        val wide = sight.wide * size / spot.size
        val (aside, above) = played.look.aside
        val right = (middle.x + spot.right * unit) / window.width - aside / wide
        val up = (middle.y + spot.up * unit - (sight.up + above) / wide * window.width) / window.height
        return (right to up) to wide
    }
}
