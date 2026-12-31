package io.github.ih8legal.hearthsounds.entrances

import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.entrances.Jump.Companion.HEIGHT
import io.github.ih8legal.hearthsounds.entrances.Jump.Companion.RIGHT
import io.github.ih8legal.hearthsounds.entrances.Jump.Companion.UP
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Where something goes at the top of its jump. */
enum class Aim { NOWHERE, UP, DOWN }

/**
 * Where a minion can be seen on its way, counted from its place on the board in the game's units.
 *
 * @property aim which edge it touches at the top of its jump
 */
class FlightRoom(
    val left: Float,
    val right: Float,
    val low: Float,
    val high: Float,
    val aim: Aim,
)

/**
 * How to paint a minion at a moment.
 *
 * @property place its place, like in the game's scene
 * @property lean how far everything is moved to the right and up for each unit that it is above the board
 * @property seen how much of it can be seen, from 0 to 1
 */
class Pose(
    val place: FloatArray,
    val lean: FloatArray,
    val seen: Float,
)

/**
 * Keeps a minion on the screen while it comes into play. In the game it can come from far away, or be larger than the screen.
 * If there isn't enough room where it is, it is moved, and what is around it in the air moves with it.
 */
class Flight(
    entrance: Entrance,
    look: BoardLook,
    private val room: FlightRoom,
) {
    private val card = entrance.card
    private val largest = min(Jump.LARGE, min((room.right - room.left) / (WEST + EAST), (room.high - room.low) / (NORTH + SOUTH)))
    private val jump = Jump(entrance, look, largest)

    /** One divided by how many units the eye is above the board. */
    val near: Float get() = jump.near

    /** @return null if the minion isn't there */
    fun at(moment: Double): Pose? {
        if (!card.isThere(moment)) return null
        val place = card.place(moment).copyOf()
        val size = place.seenFrom()
        val fits = min(1f, min((room.right - room.left) / (size.right - size.left), (room.high - room.low) / (size.high - size.low)))
        if (fits < 1) for (i in place.indices) if (i % ROW < RIGHT) place[i] *= fits
        val now = place.seenFrom()
        val aside = inside(now.left, now.right, room.left, room.right)
        val rises = if (jump.top > 1) smooth((place.large() / depth(place) - 1) / (jump.top - 1)) else 0f
        val wanted =
            when (room.aim) {
                Aim.NOWHERE -> 0f
                Aim.UP -> room.high - now.high
                Aim.DOWN -> room.low - now.low
            } * rises
        val back = inside(now.low + wanted, now.high + wanted, room.low, room.high)
        // It appears at the edge while it is still far behind that.
        val far = max(abs(aside) / (room.right - room.left), abs(back) / (room.high - room.low))
        val height = place[HEIGHT]

        /** What is high up moves because the eye does. The rest only counts for the minion itself. */
        fun move(
            way: Float,
            axis: Int,
        ): Float {
            val units = way * depth(place)
            val lean = (units * height / (height * height + 1)).coerceIn(-LEANS, LEANS)
            place[axis] += units - lean * height
            return lean
        }
        val lean = floatArrayOf(move(aside, RIGHT), move(wanted + back, UP))
        return Pose(place, lean, 1 - smooth((far - APPEARS) / APPEARS_FOR))
    }

    /** How much larger everything is there than on the board, as one divided by that. */
    private fun depth(place: FloatArray) = max(1 - place[HEIGHT] * near, 1 - DEEPEST)

    private class Edges(
        val left: Float,
        val right: Float,
        val low: Float,
        val high: Float,
    )

    /** What it covers on the screen. */
    private fun FloatArray.seenFrom(): Edges {
        val corners = listOf(-WEST to -SOUTH, -WEST to NORTH, EAST to -SOUTH, EAST to NORTH)

        fun along(
            axis: Int,
            corner: Pair<Float, Float>,
        ) = this[axis] + this[axis - RIGHT] * corner.first + this[axis - RIGHT + 2] * corner.second
        val seen =
            corners.map { corner ->
                val deep = max(1 - along(HEIGHT, corner) * near, 1 - DEEPEST)
                along(RIGHT, corner) / deep to along(UP, corner) / deep
            }
        return Edges(seen.minOf { it.first }, seen.maxOf { it.first }, seen.minOf { it.second }, seen.maxOf { it.second })
    }

    /** How far something has to move to be between two edges. */
    private fun inside(
        from: Float,
        to: Float,
        first: Float,
        last: Float,
    ): Float =
        when {
            to - from >= last - first -> (first + last - from - to) / 2
            from < first -> first - from
            to > last -> last - to
            else -> 0f
        }

    private fun smooth(share: Float) = share.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

    private companion object {
        /** How many numbers each row of a place has. */
        const val ROW = 4

        /** How far the frame of a legendary minion reaches from its place, with the wing of the dragon around it. */
        const val WEST = 0.63f
        const val EAST = 0.98f
        const val NORTH = 0.92f
        const val SOUTH = 0.97f

        /** Nothing gets closer to the eye than this share of the way. */
        const val DEEPEST = 0.9f

        /** The eye doesn't move farther than this for each unit. What is higher up than the minion would fly away. */
        const val LEANS = 0.12f

        /** It can't be seen while it would be so many times the size of the screen farther out, and appears in between. */
        const val APPEARS = 0.1f
        const val APPEARS_FOR = 0.3f
    }
}
