package io.github.ih8legal.hearthsounds.ui

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toIntSize
import io.github.ih8legal.hearthsounds.cards.CardBox
import io.github.ih8legal.hearthsounds.landing.Ashes
import kotlin.math.roundToInt

/** What a card glows like while it is being played. */
private val GLOW = Color(0xFF6FC3FF)

/** How much of the card's width the glow around it reaches. */
private const val REACH = 0.16f

/** How much brighter the card itself gets when it glows. */
private const val SHINES = 0.35f

/**
 * Lets the card glow, and then burn away from many places at once, like in the game when it is played. What is still there
 * has a bright edge.
 */
fun Modifier.burning(arrival: Arrival): Modifier =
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

/** Hides what burns before that. A pixel's alpha says when that is. */
private fun whatIsLeft(burnt: Float) = alpha(Color.White, Ashes.HARD, Ashes.left(burnt))

/** Only shows what is about to burn. */
private fun embers(burnt: Float) = alpha(GLOW, -Ashes.SOFT, Ashes.glows(burnt))

/** A picture in one color. Its alpha is so many times as much, and then so much more. */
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

/** When each place of a card burns, as its alpha. */
private val ashes: ImageBitmap by lazy {
    val (width, height) = Ashes.WIDTH to Ashes.HEIGHT
    val pixels = Ashes.make().map { (it * 255).roundToInt() shl 24 or 0xFFFFFF }.toIntArray()
    Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** The light around any card. It is small, because it is blurred anyway. */
private val halo: ImageBitmap by lazy {
    val (width, height) = 200 to (200 / CardBox.RATIO).roundToInt()
    val around = (width * REACH).roundToInt()
    val edge = width * CARD_EDGE
    val picture = Bitmap.createBitmap(width + 2 * around, height + 2 * around, Bitmap.Config.ARGB_8888)
    val soft =
        Paint().apply {
            color = android.graphics.Color.rgb((GLOW.red * 255).toInt(), (GLOW.green * 255).toInt(), (GLOW.blue * 255).toInt())
            maskFilter = BlurMaskFilter(around * 0.7f, BlurMaskFilter.Blur.NORMAL)
        }
    val (left, top) = around + edge * 0.5f to around + edge * 1.5f
    Canvas(picture).drawRoundRect(left, top, around + width - edge * 0.5f, around + height - edge * 0.5f, edge, edge, soft)
    picture.asImageBitmap()
}
