package io.github.ih8legal.hearthsounds.platform

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import io.github.ih8legal.hearthsounds.data.BrowserCache
import io.github.ih8legal.hearthsounds.data.browserFetch
import kotlinx.coroutines.CancellationException
import org.jetbrains.skia.Image as SkiaImage

private val artCache = BrowserCache("hearthsounds-art")

@Composable
actual fun CardArtImage(url: String, modifier: Modifier, contentScale: ContentScale, thumbnail: Boolean) {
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
    val bitmap: ImageBitmap? = remember(bytesState.value) {
        bytesState.value?.let { bytes -> runCatching { SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull() }
    }
    if (bitmap == null) Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant))
    else Image(bitmap, contentDescription = null, modifier = modifier, contentScale = contentScale)
}
