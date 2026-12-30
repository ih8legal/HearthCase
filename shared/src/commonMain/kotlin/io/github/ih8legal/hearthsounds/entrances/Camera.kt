package io.github.ih8legal.hearthsounds.entrances

import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.cards.CardBox
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Looks at the board from so close that what lands there is as large as it is at the end. It follows what is on its way, and
 * looks at the old hero and the new one at the same time. It only goes back for what would look larger than at the end, or
 * if there is no room for both heroes. When the card takes their place, it doesn't move any longer.
 *
 * @param rest how many of the game's units fit next to each other once everything is in its place
 * @param above how many of them fit above that place then, and [below] it
 */
class Camera(
    entrance: Entrance,
    private val look: BoardLook,
    private val rest: Float,
    private val above: Float,
    private val below: Float,
) {
    /**
     * What it sees.
     *
     * @property wide how many units fit next to each other
     * @property right how far it looks to the right of where something lands
     * @property up how far it looks above that
     */
    class Sight(
        val wide: Float,
        val right: Float,
        val up: Float,
    )

    /** What has to be seen at a moment. */
    private class Part(
        val left: Float,
        val right: Float,
        val low: Float,
        val high: Float,
        /** How large it seems, compared with the end. */
        val large: Float,
    ) {
        operator fun plus(other: Part) =
            Part(min(left, other.left), max(right, other.right), min(low, other.low), max(high, other.high), max(large, other.large))
    }

    /** For each moment: how many times as much as at rest can be seen, and where it looks. */
    private val moments: List<Sight>

    init {
        val times = List(ceil(entrance.length * RATE).toInt() + 1) { it / RATE.toDouble() }
        val old = part(0f, 0f, 1f).takeIf { look == BoardLook.HERO }
        // Finding this goes through the whole entrance, so once has to be enough.
        val replaces = if (look == BoardLook.HERO) entrance.replaces else 0.0
        // It has to be back before the card takes the place of what is there.
        val back = entrance.isOver - SETTLES
        val parts =
            times.map { moment ->
                val new = if (entrance.card.isThere(moment)) part(entrance.card.place(moment)) else entrance.pictureAbove(moment, replaces)?.let(::part)
                val before = old.takeIf { moment < replaces }
                if (moment > back) null else listOfNotNull(new, before).reduceOrNull(Part::plus)
            }
        val sizes = parts.map { it?.let(::size) ?: 1f }
        // It has to be there in time, but it moves slowly.
        val early = sizes.indices.map { i -> sizes.around(i, AHEAD).max() }
        val wide = early.softly()
        val ways = parts.mapIndexed { i, part -> part?.let { way(it, wide[i]) } ?: (0f to 0f) }
        val (right, up) = ways.map { it.first }.softly() to ways.map { it.second }.softly()
        moments =
            times.indices.map {
                val (aside, half) = right[it] to rest / 2 * wide[it]
                if (look == BoardLook.HERO) {
                    Sight(wide[it], onBoard(aside, -half, half, SIDES), onBoard(up[it], -below * wide[it], above * wide[it], ENDS))
                } else {
                    Sight(wide[it], aside, up[it])
                }
            }
    }

    /** How far it can look to one side without seeing more than there is of the board. */
    private fun onBoard(
        way: Float,
        first: Float,
        last: Float,
        board: ClosedFloatingPointRange<Float>,
    ): Float {
        val (least, most) = board.start * look.inScenes - first to board.endInclusive * look.inScenes - last
        return if (least < most) way.coerceIn(least, most) else (least + most) / 2
    }

    /**
     * Some new heroes are only a picture above the old one, which is gone long before they are on the board themselves.
     *
     * @param replaces when it takes the place of the old one
     * @return its place
     */
    private fun Entrance.pictureAbove(
        moment: Double,
        replaces: Double,
    ): FloatArray? {
        if (look != BoardLook.HERO || moment > replaces * PICTURE_STAYS) return null
        return things
            .asSequence()
            .filter { it.system == null && it.film == null && (it.mesh ?: -1) >= 0 && it.isThere(moment) }
            .map { it.place(moment) }
            .find { abs(it[3]) < PICTURE_ASIDE && it[11] in PICTURE_UP }
            ?.let { floatArrayOf(1f, 0f, 0f, it[3], 0f, 1f, 0f, it[7], 0f, 0f, 1f, it[11]) }
    }

    /** Something at a place that is so many times as large as at the end. */
    private fun part(
        right: Float,
        up: Float,
        large: Float,
    ): Part {
        val (aside, higher) = look.aside
        val size = large * look.inScenes
        val (x, y) = right + aside * large to up + higher * large
        return Part(x - size * look.wide - ROOM, x + size * look.wide + ROOM, y + size * look.low - ROOM, y + size * look.high + ROOM, large)
    }

    private fun part(place: FloatArray): Part {
        fun large(column: Int) = hypot(hypot(place[column], place[column + 4]), place[column + 8])
        val near = HIGH / max(HIGH - place[7], CLOSEST)
        return part(place[3] * near, place[11] * near, max(large(0), large(2)) * near)
    }

    /** How many times as much as at rest there has to be for it. */
    private fun size(part: Part): Float {
        // One thing alone always has enough room.
        val high = if (look == BoardLook.HERO) (part.high - part.low) / (above + below) else 1f
        return max(part.large, high).coerceIn(1f, FARTHEST)
    }

    /** How far it has to look aside, so that all of it can be seen. */
    private fun way(
        part: Part,
        wide: Float,
    ): Pair<Float, Float> =
        way(part.left, part.right, -rest / 2 * wide, rest / 2 * wide) to way(part.low, part.high, -below * wide, above * wide)

    private fun way(
        from: Float,
        to: Float,
        first: Float,
        last: Float,
    ): Float =
        when {
            to - from > last - first -> (from + to - first - last) / 2
            from < first -> from - first
            to > last -> to - last
            else -> 0f
        }.coerceIn(-MOST, MOST)

    private fun <T> List<T>.around(
        middle: Int,
        most: Int,
    ) = subList(max(0, middle - most), min(size, middle + most + 1))

    private fun List<Float>.softly(): List<Float> =
        indices.map { middle ->
            var (sum, all) = 0f to 0f
            for (away in -2 * SOFT..2 * SOFT) {
                val share = exp(-(away / SOFT.toFloat()) * (away / SOFT.toFloat()) / 2)
                sum += this[(middle + away).coerceIn(indices)] * share
                all += share
            }
            sum / all
        }

    fun at(moment: Double): Sight {
        val place = (moment * RATE).coerceIn(0.0, moments.lastIndex.toDouble())
        val (before, share) = moments[place.toInt()] to (place % 1).toFloat()
        val after = moments[min(place.toInt() + 1, moments.lastIndex)]

        fun between(what: (Sight) -> Float) = what(before) + (what(after) - what(before)) * share
        return Sight(rest * between(Sight::wide), between(Sight::right), between(Sight::up))
    }

    companion object {
        /** The game's camera is so many units above the board, and looks almost straight down. */
        const val HIGH = 32f

        /** Something can't come closer to it than this. */
        private const val CLOSEST = 3f

        /** So many times a second it can want something else. */
        private const val RATE = 30

        /** How far back and to the side it goes at most. What comes from further away flies into the picture. */
        private const val FARTHEST = 2.3f
        private const val MOST = 3f

        /** What there is of the board to the left and right of the hero, and below and above. */
        private val SIDES = (CardBox.BOARD.left + EDGE)..(CardBox.BOARD.left + CardBox.BOARD.width - EDGE)
        private val ENDS = (CardBox.BOARD.bottom + EDGE)..(CardBox.BOARD.bottom + CardBox.BOARD.height - EDGE)
        private const val EDGE = 0.3f

        /** This much more than what it looks at has to be there, in the game's unit. */
        private const val ROOM = 0.12f

        /** For how many moments before and after it is needed the camera is there, and how many it takes to go somewhere. */
        private const val AHEAD = 4
        private const val SOFT = 6

        /** The part of the time until the new hero is there for good in which its picture can be seen, and where that is. */
        private const val PICTURE_STAYS = 0.45f
        private const val PICTURE_ASIDE = 0.1f
        private val PICTURE_UP = 2f..3f

        /** It takes so many seconds until it has come to rest. */
        private const val SETTLES = 0.6f
    }
}
