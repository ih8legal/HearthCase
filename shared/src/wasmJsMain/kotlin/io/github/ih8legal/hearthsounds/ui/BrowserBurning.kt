package io.github.ih8legal.hearthsounds.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toIntSize
import io.github.ih8legal.hearthsounds.cards.CardBox
import io.github.ih8legal.hearthsounds.landing.Ashes
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Surface
import kotlin.math.roundToInt

/** What a card glows like while it is being played. The same blue as on the phone. */
private val GLOW = Color(0xFF6FC3FF)

private const val REACH = 0.16f
private const val SHINES = 0.35f

/** Lets the card glow, and then burn away, the same way the phone does. */
fun Modifier.browserBurning(arrival: Arrival): Modifier =
    this
        .drawBehind {
            if (arrival.heat == 0f) return@drawBehind
            val around = (size.width * REACH).roundToInt()
            val whole = size.toIntSize()
            drawImage(
                halo,
                dstOffset = IntOffset(-around, -around),
                dstSize = IntSize(whole.width + 2 * around, whole.height + 2 * around),
                alpha = arrival.heat,
            )
        }.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            if (arrival.heat > 0) drawRect(GLOW, alpha = arrival.heat * SHINES, blendMode = BlendMode.SrcAtop)
            if (arrival.burnt > 0) {
                val whole = size.toIntSize()
                drawImage(ashes, dstSize = whole, colorFilter = embers(arrival.burnt), blendMode = BlendMode.SrcAtop)
                drawImage(ashes, dstSize = whole, colorFilter = whatIsLeft(arrival.burnt), blendMode = BlendMode.DstIn)
            }
        }

private fun whatIsLeft(burnt: Float) = alpha(Color.White, Ashes.HARD, Ashes.left(burnt))

private fun embers(burnt: Float) = alpha(GLOW, -Ashes.SOFT, Ashes.glows(burnt))

private fun alpha(
    color: Color,
    times: Float,
    more: Float,
) = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0f, 0f, 0f, 0f, color.red * 255,
            0f, 0f, 0f, 0f, color.green * 255,
            0f, 0f, 0f, 0f, color.blue * 255,
            0f, 0f, 0f, times, more * 255,
        ),
    ),
)

private val ashes: ImageBitmap by lazy {
    val pixels = Ashes.make()
    val bytes = ByteArray(Ashes.WIDTH * Ashes.HEIGHT * 4)
    pixels.forEachIndexed { i, share ->
        val at = i * 4
        bytes[at] = -1
        bytes[at + 1] = -1
        bytes[at + 2] = -1
        bytes[at + 3] = (share * 255).roundToInt().coerceIn(0, 255).toByte()
    }
    raster(bytes, Ashes.WIDTH, Ashes.HEIGHT)
}

private val halo: ImageBitmap by lazy {
    val width = 200
    val height = (200 / CardBox.RATIO).roundToInt()
    val around = (width * REACH).roundToInt()
    val edge = width * CARD_EDGE
    val picture = Surface.makeRasterN32Premul(width + 2 * around, height + 2 * around)
    val paint =
        Paint().apply {
            color = 0xFF6FC3FF.toInt()
            maskFilter = org.jetbrains.skia.MaskFilter.makeBlur(org.jetbrains.skia.FilterBlurMode.NORMAL, around * 0.35f)
        }
    val left = around + edge * 0.5f
    val top = around + edge * 1.5f
    picture.canvas.drawRRect(
        RRect.makeLTRB(left, top, around + width - edge * 0.5f, around + height - edge * 0.5f, edge),
        paint,
    )
    picture.makeImageSnapshot().asComposeImage()
}

private fun raster(
    bytes: ByteArray,
    width: Int,
    height: Int,
): ImageBitmap {
    val info = ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
    return Bitmap.makeFromImage(Image.makeRaster(info, bytes, width * 4)).setImmutable().asComposeImageBitmap()
}

private fun org.jetbrains.skia.Image.asComposeImage(): ImageBitmap = Bitmap.makeFromImage(this).setImmutable().asComposeImageBitmap()
