package io.github.ih8legal.hearthsounds.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.cards.CardBox
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.MaskFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Rect
import kotlin.math.roundToInt

/**
 * The same blur the phone gets from [android.graphics.BlurMaskFilter], as far as Skia allows.
 * The radius is passed through as the sigma. A shadow is small either way.
 */
private fun softPicture(
    width: Int,
    height: Int,
    blur: Float,
    draw: Canvas.(Paint) -> Unit,
): ImageBitmap {
    val bitmap = Bitmap()
    bitmap.allocN32Pixels(width, height, false)
    val canvas = Canvas(bitmap)
    val paint =
        Paint().apply {
            color = Color.BLACK
            maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, blur)
        }
    canvas.draw(paint)
    return bitmap.setImmutable().asComposeImageBitmap()
}

private val cardShadowImage: ImageBitmap by lazy {
    val width = 200
    val height = (200 / CardBox.RATIO).roundToInt()
    val edge = width * CARD_EDGE
    softPicture(width, height, edge * 0.6f) { paint ->
        drawRRect(RRect.makeLTRB(edge, edge * 2, width - edge, height - edge, edge), paint)
    }
}

actual fun cardShadow(): ImageBitmap = cardShadowImage

private val tokenShadows = HashMap<BoardLook, ImageBitmap>()

actual fun BoardLook.tokenShadow(): ImageBitmap =
    tokenShadows.getOrPut(this) {
        val unit = 200 / box.width
        val height = (box.height * unit).roundToInt()
        val (left, right) = (-wide - box.left) * unit to (wide - box.left) * unit
        val (top, bottom) = (box.bottom + box.height).let { (it - high) * unit to (it - low) * unit }
        val round = unit * 0.3f
        softPicture(200, height, 0.08f * unit) { paint ->
            if (isRound) {
                drawOval(Rect.makeLTRB(left, top, right, bottom), paint)
            } else {
                drawRRect(RRect.makeLTRB(left, top, right, bottom, round), paint)
            }
        }
    }
