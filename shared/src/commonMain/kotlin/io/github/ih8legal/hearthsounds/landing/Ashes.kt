package io.github.ih8legal.hearthsounds.landing

import kotlin.random.Random

/** Which parts of a card burn first when it burns away. */
object Ashes {
    const val WIDTH = 72
    const val HEIGHT = 100

    /** How sudden each place burns, and how wide the edge around that glows. More is narrower. */
    const val HARD = 9f
    const val SOFT = 4f

    /** How many places next to each other burn on their own, first the largest ones, and how much each kind counts. */
    private val KINDS = listOf(4 to 0.5f, 9 to 0.32f, 21 to 0.18f)

    /**
     * When each place burns, row by row: from almost 0 for the first ones to 1 for the last.
     *
     * @param chance the same one always makes the same
     */
    fun make(chance: Random = Random(5)): FloatArray {
        val out = FloatArray(WIDTH * HEIGHT)
        for ((across, counts) in KINDS) {
            val down = across * HEIGHT / WIDTH + 1
            val corners = FloatArray((across + 1) * (down + 1)) { chance.nextFloat() }
            for (y in 0 until HEIGHT) {
                for (x in 0 until WIDTH) {
                    val (right, low) = x * across / WIDTH.toFloat() to y * across / WIDTH.toFloat()
                    val (i, j) = right.toInt() to low.toInt()
                    val (a, b) = smooth(right - i) to smooth(low - j)

                    fun corner(
                        across1: Int,
                        down1: Int,
                    ) = corners[(j + down1) * (across + 1) + i + across1]
                    val above = corner(0, 0) * (1 - a) + corner(1, 0) * a
                    val below = corner(0, 1) * (1 - a) + corner(1, 1) * a
                    out[y * WIDTH + x] += (above * (1 - b) + below * b) * counts
                }
            }
        }
        // Most places would be somewhere in the middle. Like this, as much of it burns in each moment as in any other.
        val turns = FloatArray(out.size)
        out.indices.sortedBy(out::get).forEachIndexed { turn, place -> turns[place] = LEAST + (1 - LEAST) * turn / (out.size - 1) }
        return turns
    }

    /** An alpha times [HARD] and this is how much of a place is still there. All of it is before the fire, and nothing after it. */
    fun left(burnt: Float): Float = -HARD * gone(burnt)

    /** An alpha times minus [SOFT] and this is how much a place glows. */
    fun glows(burnt: Float): Float = 1 + SOFT * gone(burnt)

    /** The alpha of the places that are just gone. */
    private fun gone(burnt: Float) = LEAST - 1 / HARD + (1 - LEAST + 1 / HARD) * burnt

    private fun smooth(share: Float) = share * share * (3 - 2 * share)

    /** Pictures are less exact where there is hardly any alpha. */
    private const val LEAST = 0.1f
}
