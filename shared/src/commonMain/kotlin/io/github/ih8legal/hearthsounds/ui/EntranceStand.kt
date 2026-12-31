package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.entrances.BoardFrame
import io.github.ih8legal.hearthsounds.entrances.Camera
import io.github.ih8legal.hearthsounds.entrances.Flight
import io.github.ih8legal.hearthsounds.entrances.FlightRoom
import io.github.ih8legal.hearthsounds.entrances.Jump
import io.github.ih8legal.hearthsounds.entrances.PlayedEntrance
import io.github.ih8legal.hearthsounds.entrances.Pose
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

/** Whether something jumps across the lower edge of the board. Its canvas has to be larger for that, which takes longer to paint. */
fun PlayedEntrance.jumpsOut(): Boolean = Jump(entrance, look).top > 1

/** How much of what is below the board something can cover, and how large the canvas is there, in shares of the board's width. */
private const val DIVES = 0.12f
private const val BELOW = 0.16f

/** Whatever jumps stays so far away from the edges of the screen. */
private val MARGIN = 8.dp

/** Makes the canvas of an entrance larger than the board, which it has to be in the upper left corner of. */
fun Modifier.reachingOut(): Modifier =
    layout { content, room ->
        val board = (room.maxWidth / WHOLE_ART).roundToInt()
        val placed = content.measure(Constraints.fixed(room.maxWidth, board + (room.maxWidth * BELOW).roundToInt()))
        layout(room.maxWidth, board) { placed.place(0, 0) }
    }

/** How round the lower corners of the board are. */
val BOARD_ROUND = 28.dp

/** The shape of the board where the page goes on below it. */
val boardShape = RoundedCornerShape(bottomStart = BOARD_ROUND, bottomEnd = BOARD_ROUND)

/** How high the board is in the window of an entrance. */
fun boardIn(
    window: Rect,
    isLarger: Boolean,
): Float = if (isLarger) window.width / WHOLE_ART else window.height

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
    density: Density,
) {
    private val cardWidth = card.width

    /** Where it lands, from the upper left corner of the window. */
    private val place = card.topLeft + placeOnBoard(card.size, played.look) - window.topLeft

    /** How many of the game's units fit next to each other at the end. */
    private val rest = window.width / unitOnBoard(card.size, played.look) * played.look.inScenes
    private val camera =
        (window.width / rest).let { unit -> Camera(played.entrance, played.look, rest, above = place.y * SEEN / unit, below = (high - place.y) / unit) }

    private val flight =
        if (played.look == BoardLook.HERO) {
            null
        } else {
            val unit = window.width / rest
            val margin = with(density) { MARGIN.toPx() }
            val isLarger = high < window.height
            val low = high - place.y + if (isLarger) DIVES * window.width else -margin
            Flight(
                played.entrance,
                played.look,
                FlightRoom((margin - place.x) / unit, (window.width - margin - place.x) / unit, -low / unit, (place.y - margin) / unit, dives = isLarger),
            )
        }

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
        return Shot(middle.x / window.width to 1 - middle.y / window.height, wide, flight?.near ?: (1 / Camera.HIGH), BoardView(wide / rest, -seen / window.width), flight?.at(moment))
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
     * @property pose how to paint a minion then
     */
    class Shot(
        val middle: Pair<Float, Float>,
        val wide: Float,
        val near: Float,
        val view: BoardView,
        val pose: Pose?,
    )

    private companion object {
        /** The rest of what is above that place is behind the clock. */
        const val SEEN = 0.8f
    }
}
