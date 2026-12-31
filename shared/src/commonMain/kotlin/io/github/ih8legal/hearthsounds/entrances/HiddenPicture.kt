package io.github.ih8legal.hearthsounds.entrances

import kotlinx.serialization.Serializable

/**
 * A picture of some of an entrance's things. Nobody sees these things themselves: something else shows the picture, such
 * as a square with a hole's shape. So it has to be taken again for each moment, before everything else is painted.
 */
@Serializable
class HiddenPicture(
    /** How many pixels wide and high it is in the game. */
    private val size: List<Int>,
    /** The middle of what it shows. */
    private val middle: List<Float>,
    /** How wide and high that is. Both are less than 0 if the picture is turned half around. */
    private val wide: List<Float>,
    /** The highest and the lowest place that can be seen on it. */
    private val heights: List<Float>,
    /** What is there before anything is painted: red, green, blue, and alpha. Without that, nothing can be seen through it. */
    val clear: List<Float>,
) {
    /** On a phone the game's own would look blurred, so there are more pixels here. */
    val pixels: Pair<Int, Int> get() = size[0] * SHARPER to size[1] * SHARPER

    /** Its camera is right above it, and what is closer to it isn't larger. */
    val lens: Lens
        get() {
            val (across, up) = 2 / wide[0] to 2 / wide[1]
            val (top, bottom) = heights
            return Lens(
                view = floatArrayOf(across, -middle[0] * across, up, -middle[2] * up),
                near = 0f,
                raised = -(top + bottom) / 2,
                deep = (top - bottom) / 2,
            )
        }
}

private const val SHARPER = 2

/** How a picture shows what is on the board, with the numbers for the program that paints it, see ModelProgram.VERTEX. */
class Lens(
    val view: FloatArray,
    near: Float,
    raised: Float,
    deep: Float,
    /** How far everything is moved to the right and up for each unit that it is above the board. */
    val lean: FloatArray = floatArrayOf(0f, 0f),
) {
    val near = floatArrayOf(near)
    val raised = floatArrayOf(raised)
    val deep = floatArrayOf(deep)
}
