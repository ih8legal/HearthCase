package io.github.ih8legal.hearthsounds.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toIntSize
import androidx.compose.ui.unit.round
import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.cards.CardBox
import io.github.ih8legal.hearthsounds.cards.Seat
import io.github.ih8legal.hearthsounds.cards.Standing
import io.github.ih8legal.hearthsounds.data.Card
import kotlin.math.max
import kotlin.math.roundToInt
import androidx.compose.ui.unit.dp

/** What most of the game's boards look like from far away. */
private val GROUND = Color(0xFFA87F43)

/** The game puts more light on some parts of its boards than on others. This is close to that, without its lamps. */
private val LAMPS =
    ColorMatrix().apply {
        setToSaturation(1.12f)
        for (color in 0..2) {
            for (from in 0..2) this[color, from] *= 0.97f
            this[color, 4] = -19f
        }
    }

private val EDGE = Color(0xFF140800)

/** A card doesn't lie in the middle, because there is room for the clock above it. */
private const val MIDDLE = 0.53f

/**
 * A picture of a board.
 *
 * @property seat the place in the middle of it, or null if this is only the ground where the minions are
 */
class BoardPicture(
    val picture: ImageBitmap,
    val seat: Seat?,
)

/**
 * The board of the game that came with a card's set. It looks the same by day and by night.
 *
 * @param hasSeat if the card has a place of its own there. This is known before the picture is there.
 * @param look what the card turns into there, or null if it is a hero without a card around it
 * @param arrival if the card is just coming into play
 * @param standing what is there already, and [piece] shows one of those
 * @param far all of the board, for an entrance that needs to be seen from further away
 */
@Composable
fun Board(
    board: BoardPicture?,
    hasSeat: Boolean,
    look: BoardLook?,
    arrival: Arrival?,
    modifier: Modifier,
    standing: List<Standing> = emptyList(),
    far: ImageBitmap? = null,
    piece: @Composable (Card, Modifier) -> Unit = { _, _ -> },
) {
    // Where the card is, which is also where its place on the board has to be.
    var card by remember { mutableStateOf(Rect.Zero) }

    fun view() = (arrival?.own as? OwnEntrance)?.takeIf { arrival.hasLanded }?.view ?: BoardView.REST
    Box(modifier.clipToBounds().background(if (hasSeat) DARK else GROUND)) {
        Crossfade(board, Modifier.matchParentSize()) { shown ->
            if (shown != null) {
                Box(
                    Modifier.fillMaxSize().drawBehind {
                        if (card.isEmpty) return@drawBehind
                        val middle = card.topLeft + placeOnBoard(card.size, look)
                        val unit = unitOnBoard(card.size, look)
                        seenLike(view(), middle) {
                            if (shown.seat == null) {
                                ground(shown.picture, view())
                            } else {
                                if (far != null && view().isAway) around(far, CardBox.BOARD, shown.seat, middle, unit)
                                around(shown.picture, shown.seat.box, shown.seat, middle, unit)
                            }
                        }
                    },
                )
            }
        }
        Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) {
            Box(Modifier.placeOfCard().onPlaced { card = it.boundsInParent() }) {
                if (board?.seat != null) {
                    for (one in standing) {
                        // The entrance of a hero has the old one in it, but not before it is painted.
                        val isGone = one.leaves && (arrival == null || arrival.hasLanded && ((arrival.own as? OwnEntrance)?.moment ?: 1.0) > PAINTED)
                        if (!isGone) piece(one.card, Modifier.fillMaxSize().graphicsLayer { stands(one, look, view(), card) })
                    }
                }
            }
        }
        Box(Modifier.matchParentSize().shadedEdges())
    }
}

/** An entrance can be seen after so many seconds. */
private const val PAINTED = 0.06

/** What is next to the board, where nobody plays. */
private val DARK = Color(0xFF17100A)

/** Where a card is on its page. Everything there goes by that. */
fun Modifier.placeOfCard(): Modifier =
    composed { windowInsetsPadding(WindowInsets.statusBars) }
        .padding(top = 8.dp, bottom = 6.dp)
        .fillMaxHeight()
        .aspectRatio(CardBox.RATIO, matchHeightConstraintsFirst = true)

/** Moves everything like the camera does. */
private fun DrawScope.seenLike(
    view: BoardView,
    middle: Offset,
    draw: DrawScope.() -> Unit,
) = withTransform({
    translate(view.moved.x * size.width, view.moved.y * size.width)
    scale(1 / view.wide, 1 / view.wide, middle)
}, draw)

/**
 * Fills the window. When the camera looks elsewhere, the ground goes on there as if in a mirror. What of the picture can't
 * be seen otherwise stays out of it, because some boards have ornaments there.
 */
private fun DrawScope.ground(
    picture: ImageBitmap,
    view: BoardView,
) {
    val fits = max(size.width / picture.width, size.height / picture.height)
    val part = Size(size.width / fits, size.height / fits).toIntSize()
    val from = IntOffset((picture.width - part.width) / 2, (picture.height - part.height) / 2)
    val around = if (view.isAway) -1..1 else 0..0
    for (column in around) {
        for (row in around) {
            val at = Offset(column * size.width, row * size.height)
            withTransform({ scale(if (column == 0) 1f else -1f, if (row == 0) 1f else -1f, at + center) }) {
                paint(picture, at, size, from, part)
            }
        }
    }
}

/** @param middle where the seat is in the window */
private fun DrawScope.around(
    picture: ImageBitmap,
    box: CardBox,
    seat: Seat,
    middle: Offset,
    unit: Float,
) {
    val corner = middle + Offset(box.left - seat.fromHero, seat.above - box.bottom - box.height) * unit
    paint(picture, corner, Size(box.width, box.height) * unit)
}

private fun DrawScope.paint(
    picture: ImageBitmap,
    corner: Offset,
    size: Size,
    from: IntOffset = IntOffset.Zero,
    part: IntSize = IntSize(picture.width, picture.height),
) = drawImage(
    picture,
    from,
    part,
    dstOffset = corner.round(),
    // Without the one more there could be a line between two of them.
    dstSize = IntSize(size.width.roundToInt() + 1, size.height.roundToInt() + 1),
    colorFilter = ColorFilter.colorMatrix(LAMPS),
    filterQuality = FilterQuality.High,
)

/** Puts a hero or a weapon on the board, next to the card's own place or right there. */
private fun GraphicsLayerScope.stands(
    one: Standing,
    look: BoardLook?,
    view: BoardView,
    card: Rect,
) {
    val box = one.look.box
    val unit = unitOnBoard(size, look) / view.wide
    val (across, down) = -box.left / box.width to 1 + box.bottom / box.height
    // The window is wider than the card.
    val window = card.left * 2 + card.width
    val there = placeOnBoard(size, look) + view.moved * window + Offset(one.right * unit, 0f)
    transformOrigin = TransformOrigin(across, down)
    translationX = there.x - across * size.width
    translationY = there.y - down * size.height
    scaleX = unit * box.width / size.width
    scaleY = scaleX
}

private fun Modifier.shadedEdges(): Modifier =
    drawWithCache {
        val around =
            Brush.radialGradient(
                0.23f to Color.Transparent,
                0.65f to EDGE.copy(alpha = 0.1f),
                1f to EDGE.copy(alpha = 0.62f),
                center = Offset(size.width / 2, size.height * MIDDLE),
                radius = size.width * 0.95f,
            )
        val below = Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)), size.height - 10.dp.toPx(), size.height)
        onDrawBehind {
            drawRect(around)
            drawRect(below)
        }
    }
