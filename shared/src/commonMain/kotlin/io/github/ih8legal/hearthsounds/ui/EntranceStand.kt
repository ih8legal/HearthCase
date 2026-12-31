package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import io.github.ih8legal.hearthsounds.entrances.BoardFrame
import io.github.ih8legal.hearthsounds.entrances.Camera
import io.github.ih8legal.hearthsounds.entrances.Jump
import io.github.ih8legal.hearthsounds.entrances.PlayedEntrance
import kotlin.math.roundToInt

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

/** How much of what is below the board something can fly over, in shares of the board's width. */
private const val BELOW = 0.6f

/**
 * Makes the canvas of an entrance as large as the board, and larger if there is something below it that a minion can fly over.
 */
fun Modifier.asHighAsAnEntrance(): Modifier = wrapContentHeight(Alignment.Top, unbounded = true).fillMaxWidth().aspectRatio(1 / (1 / WHOLE_ART + BELOW))

/** Whether it takes such a large canvas to show an entrance. A larger one takes longer to paint. */
fun PlayedEntrance.leavesBoard(): Boolean = Jump(entrance, look).lowest > LEAVES

/** So many of the game's units fit below what lands on the board, or a bit more. */
private const val LEAVES = 1.8f

/** How round the lower corners of the board are. */
val BOARD_ROUND = 28.dp

/** The shape of the board where the page goes on below it. */
val boardShape = RoundedCornerShape(bottomStart = BOARD_ROUND, bottomEnd = BOARD_ROUND)

/** How high the board is in the window of an entrance. */
fun boardIn(
    window: Rect,
    leaves: Boolean,
): Float = if (leaves) window.width / WHOLE_ART else window.height

/**
 * Where to paint an entrance, so that what lands there is where the card has its art.
 *
 * @param window the part of the screen that shows it
 * @param high how high the board is at the top of that
 * @param card where the card is on the screen
 */
class EntranceStand(
    private val played: PlayedEntrance,
    private val window: Rect,
    private val high: Float,
    card: Rect,
) {
    private val cardWidth = card.width

    /** Where it lands, from the upper left corner of the window. */
    private val place = card.topLeft + placeOnBoard(card.size, played.look) - window.topLeft

    /** How many of the game's units fit next to each other at the end. */
    private val rest = window.width / unitOnBoard(card.size, played.look) * played.look.inScenes
    private val camera =
        (window.width / rest).let { unit -> Camera(played.entrance, played.look, rest, above = place.y * SEEN / unit, below = (high - place.y) / unit) }

    fun isFor(
        window: Rect,
        high: Float,
        card: Rect,
    ) = window == this.window && high == this.high && card.width == cardWidth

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
        return Shot(middle.x / window.width to 1 - middle.y / window.height, wide, camera.near, BoardView(wide / rest, -seen / window.width))
    }

    /**
     * The board on a canvas, or null if there is nothing else on it.
     *
     * @param pixels how wide that is
     * @param round how round the board's lower corners are, in pixels of the screen
     */
    fun frame(
        pixels: Int,
        round: Float,
    ): BoardFrame? {
        if (high >= window.height) return null
        val sharp = pixels / window.width
        return BoardFrame((high * sharp).roundToInt(), round * sharp)
    }

    /**
     * @property middle where something lands, from the lower left corner and both from 0 to 1
     * @property wide how many units fit next to each other
     * @property near one divided by how many units the eye is above the board
     * @property view the same for the board
     */
    class Shot(
        val middle: Pair<Float, Float>,
        val wide: Float,
        val near: Float,
        val view: BoardView,
    )

    private companion object {
        /** The rest of what is above that place is behind the clock. */
        const val SEEN = 0.8f
    }
}
