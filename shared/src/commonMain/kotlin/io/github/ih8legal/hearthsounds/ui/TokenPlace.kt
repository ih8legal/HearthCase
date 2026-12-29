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

/** Where something lies on the board that is as large as the card. */
fun placeOnBoard(size: Size): Offset = middleOfCard(size) - Offset(0f, BoardLook.MIDDLE * size.width / CardBox.CARD.width)

/**
 * How much of a card and of what it is on the board can be seen while one turns into the other. That one is in front of the
 * card, so there is always all of one of them. Otherwise the board would shine through both.
 *
 * @param change 0 on the board, and 1 when it is a card
 */
fun cardShows(change: Float): Float = soft((change - 0.1f) / 0.55f)

fun tokenShows(change: Float): Float = 1 - soft((change - 0.45f) / 0.55f)

/** How far both have gone to where the card belongs. They never stop on the way, so the change looks like one move. */
fun moves(change: Float): Float = change.coerceIn(0f, 1f).let { it * it * it * (it * (it * 6 - 15) + 10) }

/** From 0 to 1, but it starts and ends slowly. */
fun soft(share: Float): Float = share.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

/** Shows a card while it turns into something else, or back. */
fun GraphicsLayerScope.asCard(
    look: BoardLook,
    change: Float,
) {
    alpha = cardShows(change)
    lie(look.card(moves(change)), CardBox.CARD)
}

/** Shows what it turns into. */
fun GraphicsLayerScope.asToken(
    look: BoardLook,
    change: Float,
) {
    alpha = tokenShows(change)
    lie(look.at(moves(change)), look.box)
}

/** Puts a picture somewhere on the board. Without this, it is as large as the card's own one. */
private fun GraphicsLayerScope.lie(
    spot: BoardLook.Spot,
    box: CardBox,
) {
    val unit = size.width / CardBox.CARD.width
    val (across, down) = -box.left / box.width to 1 + box.bottom / box.height
    val there = middleOfCard(size) + Offset(spot.right, -spot.up) * unit
    transformOrigin = TransformOrigin(across, down)
    translationX = there.x - across * size.width
    translationY = there.y - down * size.height
    scaleX = spot.size * box.width / CardBox.CARD.width
    scaleY = scaleX
}
