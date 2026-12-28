package io.github.ih8legal.hearthsounds.share

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import kotlin.math.max

/** The phone's picture. The places come from [ClipPicture], so the website can draw the same ones. */
fun ClipPicture.draw(
    art: Bitmap?,
    cardName: String,
    soundName: String,
    peaks: FloatArray,
): Bitmap {
    val picture = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(picture)
    val size = SIZE.toFloat()
    canvas.drawColor(NO_ART)
    if (art != null) {
        val scale = max(size / art.width, size / art.height)
        val matrix = Matrix()
        matrix.setScale(scale, scale)
        matrix.postTranslate((size - art.width * scale) / 2, (size - art.height * scale) / 2)
        canvas.drawBitmap(art, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
    }
    val shade = Paint()
    shade.shader = LinearGradient(0f, SHADE_TOP, 0f, size, SHADE and 0xFFFFFF, SHADE, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, SHADE_TOP, size, size, shade)
    text(canvas, cardName, CARD_TEXT, Typeface.create("sans-serif-medium", Typeface.NORMAL), CARD_BASELINE)
    text(canvas, soundName, SOUND_TEXT, Typeface.create("sans-serif", Typeface.NORMAL), SOUND_BASELINE)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = GOLD
    for (bar in bars(peaks)) {
        canvas.drawRoundRect(RectF(bar.left, bar.top, bar.right, bar.bottom), bar.radius, bar.radius, paint)
    }
    return picture
}

private fun text(
    canvas: Canvas,
    text: String,
    size: Float,
    face: Typeface,
    baseline: Float,
) {
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    paint.color = ClipPicture.INK
    paint.textSize = size
    paint.typeface = face
    val fitted = TextUtils.ellipsize(text, paint, ClipPicture.SIZE - 2 * ClipPicture.EDGE, TextUtils.TruncateAt.END)
    canvas.drawText(fitted, 0, fitted.length, ClipPicture.EDGE, baseline, paint)
}
