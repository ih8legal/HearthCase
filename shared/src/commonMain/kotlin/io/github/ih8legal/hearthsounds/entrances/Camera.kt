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
 * Looks at the board from so close that what lands there is as large as it is at the end. For minions it never moves, even if
 * they jump up so high that they are larger than the board. For heroes it looks at the old one and the new one at the same
 * time, and only goes back if there is no room for both. When the card takes their place, it doesn't move any longer.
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

    /** One divided by how many units it is above the board. The lower it is, the larger is what jumps up. */
    val near: Float = if (look == BoardLook.HERO) 1 / HIGH else nearFor(entrance)

    /** For each moment: how many times as much as at rest can be seen, and where it looks. */
    private val moments: List<Sight> = if (look == BoardLook.HERO) follow(entrance) else listOf(Sight(1f, 0f, 0f))

    /**
     * It looks better if something that jumps in the game comes even closer here. What hardly leaves the board stays as it is,
     * and nothing gets so close that it is only a blur.
     */
    private fun nearFor(entrance: Entrance): Float {
        val places = entrance.times().filter(entrance.card::isThere).map(entrance.card::place)
        val flight = places.filter { it[7] > LOW && it.isSeen() }.map { it[7] to it.large() }
        val most = flight.maxOfOrNull { (high, large) -> large * HIGH / max(HIGH - high, CLOSEST) } ?: return 1 / HIGH
        if (most <= JUMPS) return 1 / HIGH
        val wanted = (most + (LARGE - most).coerceAtLeast(0f) * ((most - JUMPS) / JUMPS_MORE).coerceAtMost(1f)).coerceAtMost(LARGEST)
        // Nothing flies past the eye, even before it can be seen.
        val nearest = min(1 / LOWEST, PASSES / places.maxOf { it[7] }).coerceAtLeast(1 / HIGH)
        return flight.minOf { (high, large) -> (1 - large / wanted) / high }.coerceIn(0f, nearest)
    }

    /** Some come from far away, and are only large before they get here. */
    private fun FloatArray.isSeen(): Boolean {
        val near = HIGH / max(HIGH - this[7], CLOSEST)
        return abs(this[3]) * near < ASIDE && abs(this[11]) * near < ASIDE
    }

    private fun Entrance.times() = List(ceil(length * RATE).toInt() + 1) { it / RATE.toDouble() }

    private fun follow(entrance: Entrance): List<Sight> {
        val times = entrance.times()
        val old = part(0f, 0f, 1f)
        // Finding this goes through the whole entrance, so once has to be enough.
        val replaces = entrance.replaces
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
        return times.indices.map {
            val half = rest / 2 * wide[it]
            Sight(wide[it], onBoard(right[it], -half, half, SIDES), onBoard(up[it], -below * wide[it], above * wide[it], ENDS))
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
        if (moment > replaces * PICTURE_STAYS) return null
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
        val near = HIGH / max(HIGH - place[7], CLOSEST)
        return part(place[3] * near, place[11] * near, place.large() * near)
    }

    /** How many times as large as at the end something is, without a camera. */
    private fun FloatArray.large(): Float {
        fun side(column: Int) = hypot(hypot(this[column], this[column + 4]), this[column + 8])
        return max(side(0), side(2))
    }

    /** How many times as much as at rest there has to be for it. */
    private fun size(part: Part): Float {
        val high = (part.high - part.low) / (above + below)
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

        /** What is closer to the board than this isn't on its way through the air. */
        private const val LOW = 0.5f

        /** Who is so far away from the middle can't be seen. */
        private const val ASIDE = 3.5f

        /** Whatever is so many times as large as at the end jumps, and so much more until it is sure. */
        private const val JUMPS = 1.1f
        private const val JUMPS_MORE = 0.2f

        /** How large something is at the top of its jump then, or at most, and how far above the board the eye still is. */
        private const val LARGE = 2.3f
        private const val LARGEST = 4f
        private const val LOWEST = 16f

        /** How far up to the eye something gets at most, if it wouldn't get farther in the game. */
        private const val PASSES = 0.8f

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
