package io.github.ih8legal.hearthsounds.data

import io.github.ih8legal.hearthsounds.platform.CardIndexRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json

internal const val PUBLISHED_LISTS = "https://raw.githubusercontent.com/ih8legal/HearthCase/card-list"
private val browserJson = Json { ignoreUnknownKeys = true }

/** The card list bundled beside the web page, with a newer published version checked on every visit. */
class BrowserCardRepository(
    /** Which of the published lists it is. */
    private val name: String = "index",
    private val cache: BrowserCache = BrowserCache("hearthsounds-data"),
) : CardIndexRepository {
    override suspend fun load(): Result<CardIndex> =
        try {
            val saved = runCatching { cache.getText("$name.json") }.getOrNull()?.let { runCatching { read(it) }.getOrNull() }
            val bundledResponse = runCatching { browserFetchText("/lists/$name.json") }.getOrNull()
            val bundled =
                bundledResponse?.text?.takeIf { bundledResponse.status == 200 && it.isNotEmpty() }?.let { text ->
                    runCatching { read(text) }.getOrNull()
                }
            val index =
                when {
                    saved == null && bundled == null -> throw IOException("The card list isn't available")
                    saved != null && bundled != null && saved.schema == bundled.schema && saved.built > bundled.built -> saved
                    else -> bundled ?: checkNotNull(saved)
                }
            if (bundled != null && index === bundled) runCatching { cache.putText("$name.json", checkNotNull(bundledResponse).text) }
            Result.success(index)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    /** A newer published list, if the owner has updated the game since this page was built. */
    override suspend fun refresh(current: CardIndex): CardIndex? {
        return try {
            val response = browserFetchGunzipText("$PUBLISHED_LISTS/$name-${current.schema}.json.gz")
            if (response.status != 200 || response.text.isEmpty()) null else {
                val index = read(response.text)
                val better = index.schema == current.schema && index.built > current.built && index.cards.isNotEmpty()
                if (better) runCatching { cache.putText("$name.json", response.text) }
                index.takeIf { better }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun read(text: String): CardIndex =
        try {
            browserJson.decodeFromString<CardIndex>(text)
        } catch (e: Exception) {
            throw IOException("The card list can't be read", e)
        }
}

/** A browser version of the app's drawing-list fallback and published-list lookup. */
data class BrowserDrawingList<T>(
    val content: T,
    val isRight: Boolean,
)

class BrowserDrawingLists<T>(
    private val make: (String) -> T,
    private val cache: BrowserCache = BrowserCache("hearthsounds-art"),
) {
    private val lock = Mutex()
    private var last: Pair<String, BrowserDrawingList<T>>? = null

    suspend fun get(
        name: String,
        mark: String,
        schema: Int,
    ): BrowserDrawingList<T> =
        lock.withLock {
            last?.takeIf { it.first == mark }?.second ?: find(name, mark, schema)
        }

    private suspend fun find(
        name: String,
        mark: String,
        schema: Int,
    ): BrowserDrawingList<T> {
        val saved = runCatching { cache.get("$name.json") }.getOrNull()
        val bundledResponse = runCatching { browserFetch("/lists/art/$name.json") }.getOrNull()
        val bundled = bundledResponse?.bytes?.takeIf { bundledResponse.status == 200 }
        val found = listOfNotNull(saved, bundled)
        val right = found.firstOrNull { mark.isNotEmpty() && browserSha1(it).startsWith(mark) }
        if (right != null) {
            val list = BrowserDrawingList(read(right), isRight = true)
            last = mark to list
            if (right === bundled) runCatching { cache.put("$name.json", right) }
            return list
        }
        return try {
            val response = browserFetch("$PUBLISHED_LISTS/art-$schema/$name.json.gz")
            if (response.status != 200) throw IOException("The published drawing list answered ${response.status}")
            val bytes = browserGunzip(response.bytes)
            if (mark.isNotEmpty() && !browserSha1(bytes).startsWith(mark)) throw IOException("The drawing list has the wrong mark")
            BrowserDrawingList(read(bytes), isRight = true).also {
                last = mark to it
                runCatching { cache.put("$name.json", bytes) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val old = found.firstOrNull() ?: throw IOException("The drawing list isn't available", e)
            BrowserDrawingList(read(old), isRight = false).also { last = mark to it }
        }
    }

    private fun read(bytes: ByteArray): T =
        try {
            make(bytes.decodeToString())
        } catch (e: Exception) {
            throw IOException("The drawing list can't be read", e)
        }
}

/** Art URLs in the index point to HearthstoneJSON; the browser must use the same-origin relay. */
fun CardIndex.artRelayUrl(cardId: String): String =
    artUrl(cardId).substringAfter("/v1/").let { "/art/$it" }

/** Downloads and caches card art through the relay. */
suspend fun browserArtBytes(
    cardId: String,
    index: CardIndex,
    cache: BrowserCache = BrowserCache("hearthsounds-art"),
): ByteArray {
    val url = index.artRelayUrl(cardId)
    val key = "pictures/$cardId"
    runCatching { cache.get(key) }.getOrNull()?.let { return it }
    val response = browserFetch(url)
    if (response.status != 200) throw IOException("The art relay answered ${response.status}")
    runCatching { cache.put(key, response.bytes) }
    return response.bytes
}
