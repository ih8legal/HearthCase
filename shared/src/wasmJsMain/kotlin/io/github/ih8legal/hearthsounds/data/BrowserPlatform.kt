@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.ih8legal.hearthsounds.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.await
import kotlin.js.JsAny
import kotlin.js.Promise

private external interface JsBytes : JsAny {
    val length: Int
    operator fun get(index: Int): Int
}

private external interface CacheRead : JsAny {
    val found: Boolean
    val bytes: JsBytes
}

private external interface CacheMutation : JsAny {
    val ok: Boolean
}

private external interface Sha1Read : JsAny {
    val hash: String
}

private external interface FetchRead : JsAny {
    val status: Int
    val bytes: JsBytes
}

private external interface FetchText : JsAny {
    val status: Int
    val text: String
}

private external interface CacheTextRead : JsAny {
    val found: Boolean
    val text: String
}

@JsFun("(size) => new Uint8Array(size)")
private external fun newUint8Array(size: Int): JsAny

@JsFun("(bytes, index, value) => { bytes[index] = value; }")
private external fun putUint8(bytes: JsAny, index: Int, value: Int)

@JsFun(
    """async (name, key) => {
        const cache = await caches.open(name);
        const url = new URL('/__hearthsounds_cache__/' + encodeURIComponent(key), location.origin);
        const response = await cache.match(url);
        return { found: !!response, bytes: new Uint8Array(response ? await response.arrayBuffer() : 0) };
    }"""
)
private external fun cacheRead(name: String, key: String): Promise<CacheRead>

@JsFun(
    """async (name, key, bytes) => {
        const cache = await caches.open(name);
        const url = new URL('/__hearthsounds_cache__/' + encodeURIComponent(key), location.origin);
        await cache.put(url, new Response(bytes, { headers: { 'Content-Type': 'application/octet-stream' } }));
        return { ok: true };
    }"""
)
private external fun cacheWrite(name: String, key: String, bytes: JsAny): Promise<CacheMutation>

@JsFun(
    """async (name, key) => {
        const cache = await caches.open(name);
        const url = new URL('/__hearthsounds_cache__/' + encodeURIComponent(key), location.origin);
        const response = await cache.match(url);
        return { found: !!response, text: response ? await response.text() : '' };
    }"""
)
private external fun cacheReadText(name: String, key: String): Promise<CacheTextRead>

@JsFun(
    """async (name, key, text) => {
        const cache = await caches.open(name);
        const url = new URL('/__hearthsounds_cache__/' + encodeURIComponent(key), location.origin);
        await cache.put(url, new Response(text, { headers: { 'Content-Type': 'application/json; charset=utf-8' } }));
        return { ok: true };
    }"""
)
private external fun cacheWriteText(name: String, key: String, text: String): Promise<CacheMutation>

@JsFun(
    """async (name, key) => {
        const cache = await caches.open(name);
        const url = new URL('/__hearthsounds_cache__/' + encodeURIComponent(key), location.origin);
        return { ok: await cache.delete(url) };
    }"""
)
private external fun cacheDelete(name: String, key: String): Promise<CacheMutation>

@JsFun(
    """async (url) => {
        const response = await fetch(url, { cache: 'no-cache' });
        return { status: response.status, bytes: new Uint8Array(response.ok ? await response.arrayBuffer() : 0) };
    }"""
)
private external fun fetchBytes(url: String): Promise<FetchRead>

@JsFun(
    """async (url) => {
        const response = await fetch(url, { cache: 'no-cache' });
        return { status: response.status, text: response.ok ? await response.text() : '' };
    }"""
)
private external fun fetchText(url: String): Promise<FetchText>

@JsFun(
    """async (url) => {
        const response = await fetch(url, { cache: 'no-cache' });
        if (!response.ok || !response.body) return { status: response.status, text: '' };
        try {
            const stream = response.body.pipeThrough(new DecompressionStream('gzip'));
            return { status: response.status, text: await new Response(stream).text() };
        } catch (_) {
            return { status: response.status, text: '' };
        }
    }"""
)
private external fun fetchGunzipText(url: String): Promise<FetchText>

@JsFun(
    """async (bytes) => {
        const stream = new Blob([bytes]).stream().pipeThrough(new DecompressionStream('gzip'));
        return new Uint8Array(await new Response(stream).arrayBuffer());
    }"""
)
private external fun unzipGzip(bytes: JsAny): Promise<JsBytes>

@JsFun(
    """async (bytes) => {
        const digest = await crypto.subtle.digest('SHA-1', bytes);
        return { hash: [...new Uint8Array(digest)].map(value => value.toString(16).padStart(2, '0')).join('') };
    }"""
)
private external fun digestSha1(bytes: JsAny): Promise<Sha1Read>

/** Persistent browser storage. Cache Storage survives reloads and is managed by the browser's storage quota. */
class BrowserCache(
    private val name: String = "hearthsounds-v1",
) {
    suspend fun get(key: String): ByteArray? {
        val result = cacheRead(name, key).await()
        if (!result.found) return null
        return ByteArray(result.bytes.length) { result.bytes[it].toByte() }
    }

    suspend fun put(
        key: String,
        value: ByteArray,
    ) {
        val bytes = newUint8Array(value.size)
        value.forEachIndexed { index, byte -> putUint8(bytes, index, byte.toInt() and 0xFF) }
        cacheWrite(name, key, bytes).await()
    }

    suspend fun delete(key: String) {
        cacheDelete(name, key).await()
    }

    /** The card list is text. Reading it this way avoids copying every byte across from JavaScript. */
    suspend fun getText(key: String): String? {
        val result = cacheReadText(name, key).await()
        if (!result.found || result.text.isEmpty()) return null
        return result.text
    }

    suspend fun putText(
        key: String,
        value: String,
    ) {
        cacheWriteText(name, key, value).await()
    }
}

data class BrowserFetchResult(
    val status: Int,
    val bytes: ByteArray,
)

data class BrowserTextResult(
    val status: Int,
    val text: String,
)

/** Fetches same-origin files and CORS-enabled public lists. */
suspend fun browserFetch(url: String): BrowserFetchResult {
    val response =
        try {
            fetchBytes(url).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            throw IOException("Couldn't fetch $url", e)
        }
    return BrowserFetchResult(response.status, ByteArray(response.bytes.length) { response.bytes[it].toByte() })
}

/** The card list, as one string. A byte-by-byte copy of it kept the page busy. */
suspend fun browserFetchText(url: String): BrowserTextResult = fetchTextResult(url, ::fetchText)

/** A published list is gzip. The browser unpacks it and hands back the text. */
suspend fun browserFetchGunzipText(url: String): BrowserTextResult = fetchTextResult(url, ::fetchGunzipText)

private suspend fun fetchTextResult(
    url: String,
    fetch: (String) -> Promise<FetchText>,
): BrowserTextResult {
    val response =
        try {
            fetch(url).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            throw IOException("Couldn't fetch $url", e)
        }
    return BrowserTextResult(response.status, response.text)
}

/** The published card and drawing lists are gzip files; browsers can unpack them with DecompressionStream. */
suspend fun browserGunzip(bytes: ByteArray): ByteArray {
    val input = newUint8Array(bytes.size)
    bytes.forEachIndexed { index, byte -> putUint8(input, index, byte.toInt() and 0xFF) }
    return try {
        val result = unzipGzip(input).await()
        ByteArray(result.length) { result[it].toByte() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        throw IOException("Couldn't unpack the published list", e)
    }
}

/** SHA-1 marks in the card index identify the matching drawing lists. */
suspend fun browserSha1(bytes: ByteArray): String {
    val input = newUint8Array(bytes.size)
    bytes.forEachIndexed { index, byte -> putUint8(input, index, byte.toInt() and 0xFF) }
    return try {
        digestSha1(input).await().hash
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        throw IOException("Couldn't check the drawing list", e)
    }
}
