package io.github.ih8legal.hearthsounds.entrances

import io.github.ih8legal.hearthsounds.cards.BoardLook
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Looks at the board from so close that what lands there is about as large as a card. For a minion that is still on its way,
 * it goes back far enough to see most of it, but it never looks to the side. A hero always has the same size: the new one
 * is first seen above the old one, so it looks up there, and follows the new one down.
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
     * @property up the middle of that, above where something lands
     */
    class Sight(
        val wide: Float,
        val up: Float,
    )

    /** For each moment: how many times as much as at rest can be seen, and how far up it looks. */
    private val moments: List<Sight>

    init {
        val times = List(ceil(entrance.length * RATE).toInt() + 1) { it / RATE.toDouble() }
        moments =
            if (look == BoardLook.HERO) {
                val above = times.filter { it < entrance.replaces && entrance.card.isThere(it) }.map { entrance.card.place(it) }.filter { it[7] > 1 }
                // Some only are a picture there, which is always at the same place and gone long before the hero is on the board.
                val new = if (above.isEmpty()) NEW_HERO else above.map { it[11] }.sorted().let { it[it.size * 3 / 4] }
                val half = rest / 2 * tall
                val height = if (entrance.replaces > 0) (new + look.high * look.inScenes + look.aside.second + ROOM - half).coerceIn(0f, half + OLD_HERO) else 0f
                val down = if (above.isEmpty()) entrance.replaces * PICTURE_STAYS else entrance.replaces - EARLIER
                times.map { Sight(1f, height * smooth((it / LOOKS_UP).toFloat()) * (1 - smooth(((it - down) / LOOKS_DOWN).toFloat()))) }
            } else {
                val all = times.map { wanted(entrance.card, it) }
                // Nothing is on the board yet, so there may be more to see around it.
                val first = all.indexOfFirst { it != null }
                val wanted = all.mapIndexed { i, now -> now ?: if (i < first) EARLY else 1f }
                // It has to be there in time, but it moves slowly.
                val early = wanted.indices.map { i -> wanted.around(i, AHEAD).max() }
                early.indices.map { i -> Sight(early.softly(i), 0f) }
            }
    }

    /** How much it should see at a moment, or null if there is nothing to look at. */
    private fun wanted(
        card: MinionPath,
        moment: Double,
    ): Float? {
        if (!card.isThere(moment)) return null
        val place = card.place(moment)

        fun large(column: Int) = hypot(hypot(place[column], place[column + 4]), place[column + 8])
        val near = HIGH / max(HIGH - place[7], CLOSEST)
        val large = max(large(0), large(2)) * near
        val (right, up) = place[3] * near to place[11] * near
        val (wide, high) = large * look.inScenes * (look.wide + ROOM) to large * look.inScenes * (max(look.high, -look.low) + ROOM)
        return max(large / LARGEST, max((abs(right) + wide) / (rest / 2), (abs(up) + high) / (rest / 2 * tall))).coerceIn(1f, FARTHEST)
    }

    private fun <T> List<T>.around(
        middle: Int,
        most: Int,
    ) = subList(max(0, middle - most), min(size, middle + most + 1))

    private fun List<Float>.softly(middle: Int): Float {
        var (sum, all) = 0f to 0f
        for (away in -2 * SOFT..2 * SOFT) {
            val share = exp(-(away / SOFT.toFloat()) * (away / SOFT.toFloat()) / 2)
            sum += this[(middle + away).coerceIn(indices)] * share
            all += share
        }
        return sum / all
    }

    fun at(moment: Double): Sight {
        val place = (moment * RATE).coerceIn(0.0, moments.lastIndex.toDouble())
        val (before, share) = moments[place.toInt()] to (place % 1).toFloat()
        val after = moments[min(place.toInt() + 1, moments.lastIndex)]
        return Sight(rest * (before.wide + (after.wide - before.wide) * share), before.up + (after.up - before.up) * share)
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

        /** How far above the old hero the new one usually is, and how far the old one may go down out of the picture. */
        private const val NEW_HERO = 2.7f
        private const val OLD_HERO = 0.2f

        /** How many seconds it takes to look up, how long before the new hero is there it starts to look down, and for how long. */
        private const val LOOKS_UP = 0.7f
        private const val EARLIER = 0.5f
        private const val LOOKS_DOWN = 0.9f

        /** The part of that time after which there is nothing to see any longer above a hero who was only a picture there. */
        private const val PICTURE_STAYS = 0.45f

        private fun smooth(share: Float) = share.coerceIn(0f, 1f).let { it * it * it * (it * (it * 6 - 15) + 10) }
    }
}
