package io.github.ih8legal.hearthsounds.ui

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import coil3.compose.AsyncImage
import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.cards.CardBox
import io.github.ih8legal.hearthsounds.cards.WholeCard
import io.github.ih8legal.hearthsounds.data.CardIndex
import kotlin.math.roundToInt

/** How dark a shadow is. */
internal const val SHADE = 0.45f

/** The middle of a card isn't the middle of its picture, because more sticks out of it at some sides. */
internal fun middleOfCard(size: Size): Offset = with(CardBox.CARD) { Offset(-left / width * size.width, (1 + bottom / height) * size.height) }

/** Where something lies on the board that is as large as the card. */
internal fun placeOnBoard(size: Size): Offset = middleOfCard(size) - Offset(0f, BoardLook.MIDDLE * size.width / CardBox.CARD.width)

/**
 * How much of a card and of what it is on the board can be seen while one turns into the other. That one is in front of the
 * card, so there is always all of one of them. Otherwise the board would shine through both.
 *
 * @param change 0 on the board, and 1 when it is a card
 */
internal fun cardShows(change: Float): Float = soft((change - 0.15f) / 0.5f)

internal fun tokenShows(change: Float): Float = 1 - soft((change - 0.5f) / 0.5f)

/** How far both have gone to where the card belongs. Most of the way is over by the time that much of it can be seen. */
internal fun moves(change: Float): Float = soft(change / 0.65f)

/** From 0 to 1, but it starts and ends slowly. */
internal fun soft(share: Float): Float = share.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

/** Shows a card while it turns into something else, or back. */
internal fun GraphicsLayerScope.asCard(
    look: BoardLook,
    change: Float,
) {
    alpha = cardShows(change)
    lie(look.card(moves(change)), CardBox.CARD)
}

/** Shows what it turns into. */
internal fun GraphicsLayerScope.asToken(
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

/** What a card looks like on the board. There is nothing to be seen before that is painted. */
@Composable
internal fun Token(
    arrival: Arrival,
    index: CardIndex,
    modifier: Modifier,
) {
    AsyncImage(
        model = WholeCard(arrival.card, index, large = true, onBoard = true),
        contentDescription = null, // The card says it all.
        modifier = modifier,
        onSuccess = { arrival.hasToken = true },
        filterQuality = FilterQuality.Medium,
    )
}

/** Shows what has just landed on the board, until it has turned back into the card. It has to be in the same place. */
@Composable
internal fun TokenOnBoard(
    arrival: Arrival,
    index: CardIndex,
    modifier: Modifier,
) {
    val look = arrival.look
    if (arrival.landing == null || look == null || arrival.isOver) return
    // It is there from the start, so that it is painted in time.
    Box(modifier.testTag("token").graphicsLayer { alpha = if (arrival.hasLanded) 1f else 0f }.pointerInput(arrival) { detectTapGestures { arrival.skip() } }) {
        Image(
            look.shadow,
            contentDescription = null,
            Modifier.fillMaxSize().graphicsLayer {
                asToken(look, arrival.change)
                alpha *= SHADE
            },
            contentScale = ContentScale.FillBounds,
        )
        Token(arrival, index, Modifier.fillMaxSize().graphicsLayer { asToken(look, arrival.change) })
    }
}

private val shadows = HashMap<BoardLook, ImageBitmap>()

/** Its shadow, in a picture of the same part of the board. It is small, because it is blurred anyway. */
internal val BoardLook.shadow: ImageBitmap
    get() =
        shadows.getOrPut(this) {
            val unit = 200 / box.width
            val picture = Bitmap.createBitmap(200, (box.height * unit).roundToInt(), Bitmap.Config.ARGB_8888)
            val soft = Paint().apply { maskFilter = BlurMaskFilter(0.08f * unit, BlurMaskFilter.Blur.NORMAL) }
            val (left, right) = (-wide - box.left) * unit to (wide - box.left) * unit
            val (top, bottom) = (box.bottom + box.height).let { (it - high) * unit to (it - low) * unit }
            val round = unit * 0.3f
            with(android.graphics.Canvas(picture)) {
                if (isRound) drawOval(left, top, right, bottom, soft) else drawRoundRect(left, top, right, bottom, round, round, soft)
            }
            picture.asImageBitmap()
        }
