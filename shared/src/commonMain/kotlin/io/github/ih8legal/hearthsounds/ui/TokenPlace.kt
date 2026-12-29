package io.github.ih8legal.hearthsounds.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.cards.CardBox

/** Where a card's body is in its picture. What sticks out of it, such as the mana gem, has the rest of the room. */
const val CARD_EDGE = 0.08f

/** How dark a shadow is. */
const val SHADE = 0.45f

/** The middle of a card isn't the middle of its picture, because more sticks out of it at some sides. */
fun middleOfCard(size: Size): Offset = with(CardBox.CARD) { Offset(-left / width * size.width, (1 + bottom / height) * size.height) }

/** The place on the board that a card goes to, in its picture. Heroes without a card around them only have their own middle. */
fun placeOnBoard(
    size: Size,
    look: BoardLook?,
): Offset =
    if (look == null) {
        with(CardBox.PORTRAIT) { Offset(-left / width * size.width, (1 + bottom / height) * size.height) }
    } else {
        middleOfCard(size) + Offset(look.spot.right, -look.spot.up) * (size.width / CardBox.CARD.width)
    }

/** How many pixels one of the game's units has there. */
fun unitOnBoard(
    size: Size,
    look: BoardLook?,
): Float = if (look == null) size.width / CardBox.PORTRAIT.width else size.width / CardBox.CARD.width * look.spot.size

/**
 * How much of a card and of what it is on the board can be seen while one turns into the other. That one is in front of the
 * card, so there is always all of one of them. Otherwise the board would shine through both.
 *
 * @param change 0 on the board, and 1 when it is a card
 */
fun cardShows(change: Float): Float = soft((change - 0.1f) / 0.55f)

fun tokenShows(change: Float): Float = 1 - soft((change - 0.45f) / 0.55f)

/** From 0 to 1, but it starts and ends slowly. */
fun soft(share: Float): Float = share.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

/** Shows a card while it turns into something else, or back. */
fun GraphicsLayerScope.asCard(change: Float) {
    alpha = cardShows(change)
}

/** Shows what it turns into. */
fun GraphicsLayerScope.asToken(
    look: BoardLook,
    change: Float,
) {
    alpha = tokenShows(change)
    lieOnBoard(look)
}

/** Puts a picture of what is on the board where that belongs. Without this, it is as large as the card's own one. */
fun GraphicsLayerScope.lieOnBoard(look: BoardLook) {
    val box = look.box
    val (across, down) = -box.left / box.width to 1 + box.bottom / box.height
    val there = placeOnBoard(size, look)
    transformOrigin = TransformOrigin(across, down)
    translationX = there.x - across * size.width
    translationY = there.y - down * size.height
    scaleX = look.spot.size * box.width / CardBox.CARD.width
    scaleY = scaleX
}
