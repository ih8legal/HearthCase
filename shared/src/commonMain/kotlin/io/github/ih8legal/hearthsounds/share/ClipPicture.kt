package io.github.ih8legal.hearthsounds.share

import kotlin.math.max

/**
 * The square a clip shows: the art, the card's name, the sound's name and its waveform.
 * The phone draws this with its own canvas. The website draws the same places.
 */
object ClipPicture {
    const val SIZE = 720
    const val EDGE = 40f
    const val SHADE_TOP = 380f
    const val WAVE_MIDDLE = 652f
    const val WAVE_HEIGHT = 64f
    const val CARD_TEXT = 48f
    const val SOUND_TEXT = 30f
    const val CARD_BASELINE = 560f
    const val SOUND_BASELINE = 602f
    const val NO_ART = 0xFF571415.toInt()
    const val SHADE = 0xE6170C06.toInt()
    const val INK = 0xFFFFF8F1.toInt()
    const val GOLD = 0xFFFBC953.toInt()

    /** A clip is at least this long, even when the sound is shorter. The same as the phone. */
    const val SHORTEST_MS = 500L

    /** Pictures per second. The phone's clip uses the same. */
    const val FRAME_RATE = 30

    class Bar(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val radius: Float,
    )

    fun bars(peaks: FloatArray): List<Bar> {
        if (peaks.isEmpty()) return emptyList()
        val step = (SIZE - 2 * EDGE) / peaks.size
        val wide = step * 0.6f
        return List(peaks.size) { i ->
            val half = max(wide, peaks[i] * WAVE_HEIGHT) / 2
            val left = EDGE + i * step
            Bar(left, WAVE_MIDDLE - half, left + wide, WAVE_MIDDLE + half, wide / 2)
        }
    }

    /** Cuts [text] so [widthOf] says it fits, and puts an ellipsis on the end. */
    fun ellipsize(
        text: String,
        maxWidth: Float,
        widthOf: (String) -> Float,
    ): String {
        if (text.isEmpty() || widthOf(text) <= maxWidth) return text
        val mark = "…"
        var end = text.length
        while (end > 0 && widthOf(text.take(end) + mark) > maxWidth) end--
        return text.take(end) + mark
    }
}
