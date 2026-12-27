@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.ih8legal.hearthsounds.data

import kotlinx.coroutines.CancellationException

private val gameCache = BrowserCache("hearthsounds-game")

actual suspend fun downloadRange(server: String, path: String, range: LongRange): ByteArray {
    val key = "$path/${range.first}-${range.last}"
    try {
        gameCache.get(key)?.let { return it }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
    }
    val response = browserFetch("/game/$path/${range.first}-${range.last}")
    if (response.status == 404) throw NotOnServer("The relay has no file at $path")
    // The range is a part of the address, so this isn't a part of an answer for the browser, but all of it.
    val size = range.last - range.first + 1
    if (response.status != 200 || response.bytes.size.toLong() != size) {
        throw IOException("The relay answered ${response.status} with ${response.bytes.size} of $size bytes of $path")
    }
    try {
        gameCache.put(key, response.bytes)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
    }
    return response.bytes
}

@JsFun("() => Math.floor(performance.now())")
private external fun browserMonotonicMillis(): Double

actual fun monotonicMillis(): Long = browserMonotonicMillis().toLong()
