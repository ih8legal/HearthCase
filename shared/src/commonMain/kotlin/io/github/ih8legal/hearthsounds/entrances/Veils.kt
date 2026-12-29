package io.github.ih8legal.hearthsounds.entrances

import kotlin.math.abs
import kotlin.math.hypot

/**
 * What would hide a minion for too long. On the game's board a cloud of dust is small. From as close as here, one can fill
 * the whole picture until the minion turns into its card. So whatever is in front of it gets thinner once it has landed.
 */
class Veils(
    private val entrance: Entrance,
) {
    private val hide = entrance.things.map { it.film == null && it.mixes && if (it.system == null) it.coversMinion else it.system.hasClouds(it) }
    private val shadows = entrance.things.map { if (it.isShadow) darkest(it) else 0f }

    /** What to multiply the color of a thing with, right before it goes onto the board. */
    fun at(
        thing: Int,
        moment: Double,
    ): FloatArray {
        val dark = shadows[thing].coerceAtMost(1f)
        val most = if (dark > DARKEST) DARKEST / dark else 1f
        val gone = ((moment - entrance.lands - CLEARS_AFTER) / CLEARS_FOR).toFloat().coerceIn(0f, 1f)
        if (!hide[thing] || gone == 0f) return if (most == 1f) WHITE else floatArrayOf(1f, 1f, 1f, most)
        val left = 1 - (1 - LEFT) * gone * gone * (3 - 2 * gone)
        // If its colors have its alpha in them already, they get as much darker.
        val color = if (entrance.things[thing].blend?.first() == ONE) left else 1f
        return floatArrayOf(color, color, color, left * most)
    }

    /** Whether it goes over what is there. Light, which is added to it, doesn't hide it. */
    private val EntranceThing.mixes get() = blend != null && blend[1] == ONE_MINUS_ALPHA && blend[0] != BOARD_COLOR

    /** Whether it can only make the board darker, if its color is black. */
    private val EntranceThing.isShadow get() = blend != null && blend[0] != ONE && blend[1] == ONE_MINUS_ALPHA

    private fun ParticleSystem.hasClouds(thing: EntranceThing): Boolean {
        val place = thing.place(entrance.lands.toDouble())
        val scale = if (onlyShapeScales) 1f else place.reach
        return hypot(place[3], place[11]) < CLOSE + (shape?.radius ?: 0f) && size.x.most * (grows?.x?.most ?: 1f) * scale > CLOUD
    }

    /** The most alpha that a shadow has, or 0 if it gives the board a color instead. */
    private fun darkest(thing: EntranceThing): Float {
        val colors = List((entrance.length * RATE).toInt() + 1) { thing.paint.color?.at(it / RATE) ?: return 0f }
        return if (colors.all { it.take(3).max() < BLACK }) colors.maxOf { it.last() } else 0f
    }

    /** Whether it lies on top of the minion and stays there. */
    private val EntranceThing.coversMinion: Boolean
        get() {
            val moment = entrance.lands + CLEARS_AFTER + CLEARS_FOR
            if (bones != null || !isThere(moment)) return false
            val place = place(moment)
            return abs(place[3]) < CLOSE && abs(place[11]) < CLOSE && place[7] > ABOVE && place.reach > CLOUD
        }

    private val FloatArray.reach get() = (0..2).maxOf { hypot(hypot(this[it], this[it + 4]), this[it + 8]) }

    companion object {
        /** Unity's numbers for how to mix colors. */
        private const val ONE = 1
        private const val BOARD_COLOR = 2
        private const val ONE_MINUS_ALPHA = 10

        /** How many seconds after the minion has landed it starts, how many it takes, and how much is left. */
        private const val CLEARS_AFTER = 0.15
        private const val CLEARS_FOR = 0.55
        private const val LEFT = 0.08f

        /** The tools look at a color so many times a second. */
        private const val RATE = 30.0

        /** From this size on, in the game's unit, something hides a good part of a minion. It has to be about as close as that. */
        private const val CLOUD = 1.2f
        private const val CLOSE = 0.6f

        /** How high something has to be so that it isn't just drawn around the minion. */
        private const val ABOVE = 0.2f

        /** A shadow never makes the board darker than this. */
        private const val DARKEST = 0.6f
        private const val BLACK = 0.05f
        private val WHITE = floatArrayOf(1f, 1f, 1f, 1f)
    }
}
