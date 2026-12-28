package io.github.ih8legal.hearthsounds.landing

/** A rectangle of a texture. The highest row is 0, as in the picture that is drawn. */
class LandingPart(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    fun width(): Int = right - left

    fun height(): Int = bottom - top
}

/** What becomes of a texture's red, green and blue: how much of them is left, and how much comes on top. */
class LandingLight(
    val left: List<Float>,
    val added: List<Int> = listOf(0, 0, 0),
)

/**
 * The colors of the pictures around a landing. The same numbers as the phone used to work out with Android bitmaps.
 * The highest row comes first, and each color is alpha, red, green, blue.
 */
object LandingPixels {
    val WHITE = LandingLight(listOf(1f, 1f, 1f))

    /** Dust has almost the color of most boards, so it is made paler to be seen on them. */
    val DUST = LandingLight(listOf(0.75f, 0.735f, 0.705f), added = listOf(63, 61, 57))

    /** This is close to how bright the cracks are right after a landing. */
    val GLOW = LandingLight(listOf(0.59f, 0.75f, 1f))

    /** All boards are 1024 pixels wide and 512 high. In this part of them there is nothing but the ground. */
    val BOARD = LandingPart(130, 57, 470, 443)

    /** The colors of a part of a texture, the highest row first. The texture's lowest row comes first. */
    fun colors(
        width: Int,
        height: Int,
        rgba: ByteArray,
        light: LandingLight,
        part: LandingPart,
    ): IntArray =
        IntArray(part.width() * part.height()) { i ->
            val row = height - 1 - part.top - i / part.width()
            val at = (row * width + part.left + i % part.width()) * 4

            fun color(k: Int) = ((rgba[at + k].toInt() and 0xff) * light.left[k] + light.added[k]).toInt()
            argb(rgba[at + 3].toInt() and 0xff, color(0), color(1), color(2))
        }

    private fun argb(
        alpha: Int,
        red: Int,
        green: Int,
        blue: Int,
    ): Int = (alpha shl 24) or (red shl 16) or (green shl 8) or blue
}
