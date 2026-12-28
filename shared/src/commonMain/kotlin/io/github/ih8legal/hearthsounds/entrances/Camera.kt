package io.github.ih8legal.hearthsounds.entrances

import io.github.ih8legal.hearthsounds.cards.BoardLook
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign

/**
 * Looks at the board from so close that what lands there is as large as a card. While that is still on its way, it goes back
 * far enough to see all of it, or looks after it.
 *
 * @param rest how many of the game's units fit next to each other once everything is in its place
 * @param tall how much higher the picture is than it is wide
 */
class Camera(
    entrance: Entrance,
    private val look: BoardLook,
    private val rest: Float,
    private val tall: Float,
) {
    /**
     * What it sees.
     *
     * @property wide how many units fit next to each other
     * @property right the middle of that, to the right of where something lands, like [up]
     */
    class Sight(
        val wide: Float,
        val right: Float,
        val up: Float,
    )

    /** For each moment: how many times as much as at rest can be seen, and how far to the side it looks. */
    private val moments: List<FloatArray>

    init {
        val all = List(ceil(entrance.length * RATE).toInt() + 1) { wanted(entrance.card, it / RATE.toDouble()) }
        // Nothing is on the board yet, so there may be more to see around it.
        val first = all.indexOfFirst { it != null }
        val wanted = all.mapIndexed { i, now -> now ?: floatArrayOf(if (i < first) EARLY else 1f, 0f, 0f) }
        // It has to be there in time, but it moves slowly.
        val early = wanted.indices.map { i -> wanted.around(i, AHEAD).let { near -> FloatArray(3) { n -> near.map { it[n] }.maxBy(::abs) } } }
        moments = early.indices.map { i -> FloatArray(3) { n -> early.softly(i, n) } }
    }

    /** What it should see at a moment, or null if there is nothing to look at. */
    private fun wanted(
        card: MinionPath,
        moment: Double,
    ): FloatArray? {
        if (!card.isThere(moment)) return null
        val place = card.place(moment)

        fun large(column: Int) = hypot(hypot(place[column], place[column + 4]), place[column + 8])
        val near = HIGH / max(HIGH - place[7], CLOSEST)
        val large = max(large(0), large(2)) * near
        val (right, up) = place[3] * near to place[11] * near
        val (wide, high) = large * look.inScenes * (look.wide + ROOM) to large * look.inScenes * (max(look.high, -look.low) + ROOM)
        val back = max(large / LARGEST, max((abs(right) + wide) / (rest / 2), (abs(up) + high) / (rest / 2 * tall))).coerceIn(1f, FARTHEST)
        return floatArrayOf(
            back,
            sign(right) * max(0f, abs(right) + wide - rest / 2 * back),
            sign(up) * max(0f, abs(up) + high - rest / 2 * back * tall),
        )
    }

    private fun <T> List<T>.around(
        middle: Int,
        most: Int,
    ) = subList(max(0, middle - most), min(size, middle + most + 1))

    private fun List<FloatArray>.softly(
        middle: Int,
        number: Int,
    ): Float {
        var (sum, all) = 0f to 0f
        for (away in -2 * SOFT..2 * SOFT) {
            val share = exp(-(away / SOFT.toFloat()) * (away / SOFT.toFloat()) / 2)
            sum += this[(middle + away).coerceIn(indices)][number] * share
            all += share
        }
        return sum / all
    }

    fun at(moment: Double): Sight {
        val place = (moment * RATE).coerceIn(0.0, moments.lastIndex.toDouble())
        val (before, share) = place.toInt() to (place % 1).toFloat()
        val after = min(before + 1, moments.lastIndex)

        fun number(i: Int) = moments[before][i] + (moments[after][i] - moments[before][i]) * share
        return Sight(rest * number(0), number(1), number(2))
    }

    companion object {
        /** The game's camera is so many units above the board, and looks almost straight down. */
        const val HIGH = 32f

        /** Something can't come closer to it than this. */
        private const val CLOSEST = 3f

        /** So many times a second it can want something else. */
        private const val RATE = 30

        /** How much larger than in its place something may look, and how far back the camera goes for that at most. */
        private const val LARGEST = 1.15f
        private const val FARTHEST = 2.3f
        private const val EARLY = 1.5f

        /** This much more than what it looks at has to be there, in the game's unit. */
        private const val ROOM = 0.12f

        /** For how many moments before and after it is needed the camera is there, and how many it takes to go somewhere. */
        private const val AHEAD = 4
        private const val SOFT = 5
    }
}
