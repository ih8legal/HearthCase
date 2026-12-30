package io.github.ih8legal.hearthsounds.ui

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Paint
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.cards.CardBox
import kotlin.math.roundToInt

private val cardShadowImage: ImageBitmap by lazy {
    val (width, height) = 200 to (200 / CardBox.RATIO).roundToInt()
    val edge = width * CARD_EDGE
    val picture = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val soft = Paint().apply { maskFilter = BlurMaskFilter(edge * 0.6f, BlurMaskFilter.Blur.NORMAL) }
    android.graphics.Canvas(picture).drawRoundRect(edge, edge * 2, width - edge, height - edge, edge, edge, soft)
    picture.asImageBitmap()
}

actual fun cardShadow(): ImageBitmap = cardShadowImage

private val tokenShadows = HashMap<BoardLook, ImageBitmap>()

actual fun BoardLook.tokenShadow(): ImageBitmap =
    tokenShadows.getOrPut(this) {
        val unit = 200 / box.width
        val picture = Bitmap.createBitmap(200, (box.height * unit).roundToInt(), Bitmap.Config.ARGB_8888)
        val soft = Paint().apply { maskFilter = BlurMaskFilter(0.08f * unit, BlurMaskFilter.Blur.NORMAL) }
        val (left, right) = (-wide - box.left) * unit to (wide - box.left) * unit
        val (top, bottom) = (box.bottom + box.height).let { (it - high) * unit to (it - low) * unit }
        val round = unit * 0.3f
        with(android.graphics.Canvas(picture)) {
            if (isRound) drawOval(left, top, right, bottom, soft) else drawRoundRect(left, top, right, bottom, round, round, soft)
        }
        picture.asImageBitmap()
    }
