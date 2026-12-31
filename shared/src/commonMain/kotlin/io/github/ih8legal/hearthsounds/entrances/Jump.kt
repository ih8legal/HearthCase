package io.github.ih8legal.hearthsounds.entrances

import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.entrances.Camera.Companion.CLOSEST
import io.github.ih8legal.hearthsounds.entrances.Camera.Companion.HIGH
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/** How close what lands on the board gets to whoever watches before that. */
class Jump(
    entrance: Entrance,
    private val look: BoardLook,
) {
    private val places = if (look == BoardLook.HERO) emptyList() else entrance.times().filter(entrance.card::isThere).map(entrance.card::place)

    /** One divided by how many units the eye is above the board. The lower it is, the larger is what jumps up. */
    val near: Float = findNear()

    /** How many units below its place on the board it reaches meanwhile. Heroes never leave the board. */
    val lowest: Float =
        places.filter { it.isSeen() }.maxOfOrNull { (it.large() * look.inScenes * -look.low - it[UP]) / max(1 - it[HEIGHT] * near, CLOSEST / HIGH) } ?: 0f

    /**
     * It looks better if something that jumps in the game comes even closer here. What hardly leaves the board stays as it is,
     * and nothing gets so close that it is only a blur.
     */
    private fun findNear(): Float {
        val flight = places.filter { it[HEIGHT] > LOW && it.isSeen() }.map { it[HEIGHT] to it.large() }
        val most = flight.maxOfOrNull { (high, large) -> large * HIGH / max(HIGH - high, CLOSEST) } ?: return 1 / HIGH
        if (most <= JUMPS) return 1 / HIGH
        val wanted = (most + (LARGE - most).coerceAtLeast(0f) * ((most - JUMPS) / JUMPS_MORE).coerceAtMost(1f)).coerceAtMost(LARGEST)
        // Nothing flies past the eye, even before it can be seen.
        val nearest = min(1 / LOWEST, PASSES / places.maxOf { it[HEIGHT] }).coerceAtLeast(1 / HIGH)
        return flight.minOf { (high, large) -> (1 - large / wanted) / high }.coerceIn(0f, nearest)
    }

    /** Some come from far away, and are only large before they get here. */
    private fun FloatArray.isSeen(): Boolean {
        val near = HIGH / max(HIGH - this[HEIGHT], CLOSEST)
        return abs(this[RIGHT]) * near < ASIDE && abs(this[UP]) * near < ASIDE
    }

    private companion object {
        /** Where a place says how far something is to the right, above the board, and away from us. */
        const val RIGHT = 3
        const val HEIGHT = 7
        const val UP = 11

        /** What is closer to the board than this isn't on its way through the air. */
        const val LOW = 0.5f

        /** Who is so far away from the middle can't be seen. */
        const val ASIDE = 3.5f

        /** Whatever is so many times as large as at the end jumps, and so much more until it is sure. */
        const val JUMPS = 1.1f
        const val JUMPS_MORE = 0.2f

        /** How large something is at the top of its jump then, or at most, and how far above the board the eye still is. */
        const val LARGE = 2.3f
        const val LARGEST = 4f
        const val LOWEST = 16f

        /** How far up to the eye something gets at most, if it wouldn't get farther in the game. */
        const val PASSES = 0.8f
    }
}

/** Enough moments of it to not miss anything. */
internal fun Entrance.times() = List(ceil(length * Camera.RATE).toInt() + 1) { it / Camera.RATE.toDouble() }

/** How many times as large as at the end something is at a place, without a camera. */
internal fun FloatArray.large(): Float {
    fun side(column: Int) = hypot(hypot(this[column], this[column + 4]), this[column + 8])
    return max(side(0), side(2))
}
