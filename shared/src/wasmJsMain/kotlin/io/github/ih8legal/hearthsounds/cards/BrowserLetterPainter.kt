package io.github.ih8legal.hearthsounds.cards

import kotlin.math.ceil
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Data
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontHinting
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.PaintStrokeJoin
import org.jetbrains.skia.Surface

/**
 * The website's copy of the phone's letter painter. It uses the same font bytes and the same line breaking.
 * Skia draws into a picture whose first row is the top, with the alpha already in the colors.
 */
class BrowserLetterPainter(
    font: GameFont,
    bytes: ByteArray,
) : Letters {
    private val typeface =
        FontMgr.default.makeFromData(Data.makeFromBytes(bytes.copyOfRange(font.start, font.start + font.size)))
            ?: error("The font could not be read")

    override val high = font.high
    private val up = font.up
    private val widths = HashMap<Char, Float>()

    /** The game rounds the width of every letter to a fortieth of its size. */
    override fun width(letter: Char): Float =
        widths.getOrPut(letter) {
            val shown = if (letter == FIXED_SPACE) " " else letter.toString()
            val font = Font(typeface, 1000f).also { it.hinting = FontHinting.NONE }
            (font.measureTextWidth(shown) / 1000 * STEPS + 0.5f).toInt() / STEPS
        }

    fun write(
        text: String,
        room: FrameText,
        density: Float,
        margin: Float,
    ): Painted {
        val laidOut = layOut(text, room)
        val width = (room.width + 2 * margin) * density
        val height = (room.height + 2 * margin) * density
        val wide = ceil(width).toInt().coerceAtLeast(1)
        val high = ceil(height).toInt().coerceAtLeast(1)
        val info = ImageInfo(wide, high, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
        val surface = Surface.makeRaster(info)
        val canvas = surface.canvas
        val size = laidOut.size * density
        val paint = Paint().also { it.isAntiAlias = true }
        val font = Font(typeface, size).also { it.hinting = FontHinting.NONE }
        val top = (height - height(laidOut.lines.size, room.lines) * size) / 2

        fun draw(isOutline: Boolean) =
            laidOut.lines.forEachIndexed { i, line ->
                val y = top + (up + i * room.lines * this.high) * size
                var x = (width - lineWidth(line) * size) / 2
                for (word in line) {
                    for (form in word) {
                        font.skewX = if (form.slanted) SLANT else 0f
                        for (letter in form.letters) {
                            if (letter != FIXED_SPACE) {
                                val shifts = if (form.bold && !isOutline) BOLD else REGULAR
                                for (shift in shifts) canvas.drawString(letter.toString(), x + shift * size, y, font, paint)
                            }
                            x += width(letter) * size
                        }
                    }
                    x += width(' ') * size
                }
            }

        val outlineColor = room.outlineColor
        if (room.outline > 0 && outlineColor != null) {
            paint.color = color(outlineColor)
            paint.mode = PaintMode.STROKE_AND_FILL
            paint.strokeJoin = PaintStrokeJoin.ROUND
            paint.strokeWidth = 2 * room.outline * size
            draw(isOutline = true)
        }
        paint.color = color(room.color)
        paint.mode = PaintMode.FILL
        draw(isOutline = false)
        val pixels = ByteArray(wide * high * 4)
        val bitmap = Bitmap()
        bitmap.allocPixels(info)
        surface.readPixels(bitmap, 0, 0)
        // Skia's byte reader is internal here. A letter is small, so one color at a time is enough.
        for (y in 0 until high) {
            for (x in 0 until wide) {
                val color = bitmap.getColor(x, y)
                val i = (y * wide + x) * 4
                pixels[i] = (color shr 16).toByte()
                pixels[i + 1] = (color shr 8).toByte()
                pixels[i + 2] = color.toByte()
                pixels[i + 3] = (color shr 24).toByte()
            }
        }
        bitmap.close()
        surface.close()
        return Painted(wide, high, pixels)
    }

    private fun color(numbers: List<Float>): Int {
        fun channel(index: Int) = (numbers[index] * 255f).toInt().coerceIn(0, 255)
        return (channel(3) shl 24) or (channel(0) shl 16) or (channel(1) shl 8) or channel(2)
    }

    private companion object {
        const val FIXED_SPACE = '\u00a0'
        const val STEPS = 40f
        const val SLANT = -0.2f
        val REGULAR = floatArrayOf(0f)

        /** The game has no bold letters. It makes the lines of the usual ones a bit wider, and so does this. */
        val BOLD = floatArrayOf(-0.03f, 0f, 0.03f)
    }
}
