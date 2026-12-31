@file:OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class, kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.ih8legal.hearthsounds.share

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import io.github.ih8legal.hearthsounds.art.ArtTrim
import io.github.ih8legal.hearthsounds.audio.Pcm
import io.github.ih8legal.hearthsounds.data.browserFetch
import kotlin.io.encoding.Base64
import kotlin.js.JsAny
import kotlin.js.JsNumber
import kotlin.js.Promise
import kotlin.math.max
import kotlinx.coroutines.await
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Color4f
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Gradient
import org.jetbrains.skia.IRect
import org.jetbrains.skia.Image
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Shader
import org.jetbrains.skia.Surface
import org.jetbrains.skia.Image as SkiaImage

// Webpack looks for everything that is imported in the page itself, and finds nothing there. So it has to leave these alone.
@JsFun("() => import(/* webpackIgnore: true */ new URL('clip-mux.js', document.baseURI).href).then((mod) => mod.clipStart())")
private external fun clipStart(): Promise<JsNumber>

@JsFun(
    """(clip, which, part) =>
        import(/* webpackIgnore: true */ new URL('clip-mux.js', document.baseURI).href)
            .then((mod) => mod.clipPush(clip, which, part))""",
)
private external fun clipPush(clip: JsNumber, which: String, part: String): Promise<JsAny>

@JsFun(
    """(rate, channels, duration) =>
        import(/* webpackIgnore: true */ new URL('clip-mux.js', document.baseURI).href)
            .then((mod) => mod.encodeClip(rate, channels, duration))""",
)
private external fun encodeClipJs(
    rate: Int,
    channels: Int,
    duration: Double,
): Promise<JsAny>

/** The square the phone draws, as raw pixels, the top row first. The browser writes the names on it, because Skia has no letters here. */
internal fun drawClipPicture(
    art: ImageBitmap?,
    peaks: FloatArray,
): ByteArray {
    val size = ClipPicture.SIZE
    val surface = Surface.makeRasterN32Premul(size, size)
    val canvas = surface.canvas
    val paint = Paint().also { it.isAntiAlias = true }
    canvas.clear(ClipPicture.NO_ART)
    val picture = art?.let { imageOf(it) }
    if (picture != null) {
        val scale = max(size.toFloat() / picture.width, size.toFloat() / picture.height)
        val wide = picture.width * scale
        val high = picture.height * scale
        canvas.drawImageRect(
            picture,
            Rect.makeWH(picture.width.toFloat(), picture.height.toFloat()),
            Rect.makeXYWH((size - wide) / 2, (size - high) / 2, wide, high),
            paint,
        )
    }
    paint.shader = Shader.makeLinearGradient(
        0f,
        ClipPicture.SHADE_TOP,
        0f,
        size.toFloat(),
        Gradient(
            Gradient.Colors(
                arrayOf(ClipPicture.SHADE and 0xFFFFFF, ClipPicture.SHADE).map { it.asColor() }.toTypedArray(),
                null,
                FilterTileMode.CLAMP,
            ),
        ),
    )
    canvas.drawRect(Rect.makeLTRB(0f, ClipPicture.SHADE_TOP, size.toFloat(), size.toFloat()), paint)
    paint.shader = null
    paint.color = ClipPicture.GOLD
    for (bar in ClipPicture.bars(peaks)) {
        canvas.drawRRect(RRect.makeLTRB(bar.left, bar.top, bar.right, bar.bottom, bar.radius), paint)
    }
    return straight(Bitmap.makeFromImage(surface.makeImageSnapshot()))
}

private fun Int.asColor(): Color4f {
    val red = (this shr 16 and 255) / 255f
    val green = (this shr 8 and 255) / 255f
    val blue = (this and 255) / 255f
    val alpha = (this ushr 24) / 255f
    return Color4f(red, green, blue, alpha)
}

/** The art with the flat bars cut off, the same cut the phone makes. Null when it can't be loaded. */
internal suspend fun clipArt(url: String): ImageBitmap? {
    if (url.isEmpty()) return null
    val response = runCatching { browserFetch(url) }.getOrNull() ?: return null
    if (response.status != 200 || response.bytes.isEmpty()) return null
    return runCatching {
        val whole = Bitmap.makeFromImage(SkiaImage.makeFromEncoded(response.bytes))
        val inside = ArtTrim.bounds(whole.width, whole.height, pixel = whole::getColor)
        val picture = Bitmap()
        val cut = whole.extractSubset(picture, IRect.makeLTRB(inside.left, inside.top, inside.right, inside.bottom))
        (if (cut) picture else whole).setImmutable().asComposeImageBitmap()
    }.getOrNull()
}

@JsFun(
    """(clip, text, size, weight, baseline, edge, color) =>
        import(/* webpackIgnore: true */ new URL('clip-mux.js', document.baseURI).href)
            .then((mod) => mod.clipWords(clip, text, size, weight, baseline, edge, color))""",
)
private external fun clipWords(
    clip: JsNumber,
    text: String,
    size: Float,
    weight: Int,
    baseline: Float,
    edge: Float,
    color: String,
): Promise<JsAny>

/** H.264 and AAC in an MP4. [durationMs] is the sound's own length. */
internal suspend fun encodeClip(
    rgba: ByteArray,
    cardName: String,
    soundName: String,
    pcm: Pcm,
    durationMs: Long,
): JsAny {
    val ink = "#" + (ClipPicture.INK and 0xFFFFFF).toString(16).padStart(6, '0')
    val clip = clipStart().await()
    clipWords(clip, cardName, ClipPicture.CARD_TEXT, 500, ClipPicture.CARD_BASELINE, ClipPicture.EDGE, ink).await()
    clipWords(clip, soundName, ClipPicture.SOUND_TEXT, 400, ClipPicture.SOUND_BASELINE, ClipPicture.EDGE, ink).await()
    // The page's one thread stalls on one enormous string. Hand the bytes over in pieces.
    push(clip, "rgba", Base64.encode(rgba))
    push(clip, "pcm", Base64.encode(pcm.littleEndian()))
    return encodeClipJs(pcm.sampleRate, pcm.channels, durationMs.toDouble()).await()
}

private suspend fun push(clip: JsNumber, which: String, encoded: String) {
    var at = 0
    while (at < encoded.length) {
        val end = minOf(at + 48_000, encoded.length)
        clipPush(clip, which, encoded.substring(at, end)).await()
        at = end
    }
}

private fun Pcm.littleEndian(): ByteArray {
    val out = ByteArray(samples.size * 2)
    for (i in samples.indices) {
        val value = samples[i].toInt()
        out[i * 2] = (value and 0xFF).toByte()
        out[i * 2 + 1] = ((value shr 8) and 0xFF).toByte()
    }
    return out
}

private fun imageOf(bitmap: ImageBitmap): Image {
    val width = bitmap.width
    val height = bitmap.height
    val argb = IntArray(width * height)
    bitmap.readPixels(argb)
    val bytes = ByteArray(argb.size * 4)
    for (i in argb.indices) {
        val pixel = argb[i]
        val at = i * 4
        bytes[at] = ((pixel ushr 16) and 255).toByte()
        bytes[at + 1] = ((pixel ushr 8) and 255).toByte()
        bytes[at + 2] = (pixel and 255).toByte()
        bytes[at + 3] = ((pixel ushr 24) and 255).toByte()
    }
    val info = org.jetbrains.skia.ImageInfo(width, height, org.jetbrains.skia.ColorType.RGBA_8888, org.jetbrains.skia.ColorAlphaType.UNPREMUL)
    return Image.makeRaster(info, bytes, width * 4)
}

/** Skia keeps the alpha in the color. The browser's canvas wants them apart. */
private fun straight(bitmap: Bitmap): ByteArray {
    val info = org.jetbrains.skia.ImageInfo(bitmap.width, bitmap.height, org.jetbrains.skia.ColorType.RGBA_8888, org.jetbrains.skia.ColorAlphaType.UNPREMUL)
    return checkNotNull(bitmap.readPixels(info, bitmap.width * 4)) { "The clip's picture can't be read" }
}
