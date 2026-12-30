package io.github.ih8legal.hearthsounds.platform

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import io.github.ih8legal.hearthsounds.art.ArtTrim
import io.github.ih8legal.hearthsounds.data.BrowserCache
import io.github.ih8legal.hearthsounds.data.browserFetch
import kotlinx.coroutines.CancellationException
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.IRect
import org.jetbrains.skia.Image as SkiaImage

private val artCache = BrowserCache("hearthsounds-art")

/** Many pictures come with empty bars around them. The app cuts those off too. */
private fun withoutBars(bytes: ByteArray): ImageBitmap {
    val whole = Bitmap.makeFromImage(SkiaImage.makeFromEncoded(bytes))
    val inside = ArtTrim.bounds(whole.width, whole.height, pixel = whole::getColor)
    val picture = Bitmap()
    val isCut = whole.extractSubset(picture, IRect.makeLTRB(inside.left, inside.top, inside.right, inside.bottom))
    // Compose copies a picture each time it draws it, unless nothing can change it.
    return (if (isCut) picture else whole).setImmutable().asComposeImageBitmap()
}

@Composable
actual fun CardArtImage(url: String, modifier: Modifier, contentScale: ContentScale, thumbnail: Boolean, alignment: Alignment) {
    val bitmap = rememberArt(url)
    if (bitmap == null) Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
    else Image(bitmap, contentDescription = null, modifier = modifier, contentScale = contentScale, alignment = alignment)
}

/** The same picture, fitted, and its size so the full screen can zoom around it. */
@Composable
fun BrowserFittedArt(
    url: String,
    modifier: Modifier,
    onSize: (Size) -> Unit,
) {
    val bitmap = rememberArt(url)
    if (bitmap == null) {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
    } else {
        SideEffect { onSize(Size(bitmap.width.toFloat(), bitmap.height.toFloat())) }
        Image(bitmap, contentDescription = null, modifier = modifier, contentScale = ContentScale.Fit)
    }
}

@Composable
private fun rememberArt(url: String): ImageBitmap? {
    val bytesState = produceState<ByteArray?>(null, url) {
        val key = "pictures/" + url.substringAfter("/art/")
        value = try {
            val cached = runCatching { artCache.get(key) }.getOrNull()
            cached ?: browserFetch(url).let { response ->
                if (response.status != 200) throw IllegalStateException("The art relay answered ${response.status}")
                response.bytes.also { bytes -> runCatching { artCache.put(key, bytes) } }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
    }
    return remember(bytesState.value) {
        bytesState.value?.let { bytes -> runCatching { withoutBars(bytes) }.getOrNull() }
    }
}
