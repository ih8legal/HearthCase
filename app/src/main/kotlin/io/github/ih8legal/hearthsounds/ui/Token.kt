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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import coil3.compose.AsyncImage
import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.cards.WholeCard
import io.github.ih8legal.hearthsounds.data.CardIndex
import kotlin.math.roundToInt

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
