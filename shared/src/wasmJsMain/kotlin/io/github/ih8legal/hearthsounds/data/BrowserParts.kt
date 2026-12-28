package io.github.ih8legal.hearthsounds.data

import kotlinx.coroutines.CancellationException

/**
 * The website's copy of the game's textures and meshes. The same cache the card frames use, so a diamond card
 * doesn't download a piece the frame already kept.
 */
class BrowserParts(
    private val servers: GameServers = GameServers(),
    private val cache: BrowserCache = BrowserCache("hearthsounds-parts"),
) : GameParts {
    override suspend fun <T> load(
        place: GamePlace,
        from: List<String>,
        read: (ByteArray) -> T,
    ): T = read(part(place, from))

    override fun makeRoom() = Unit

    private suspend fun part(
        place: GamePlace,
        from: List<String>,
    ): ByteArray {
        val key = "part-" + browserSha1(place.toString().encodeToByteArray())
        val saved =
            try {
                cache.get(key)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        if (saved != null) return saved
        val bytes = servers.fetch(from, place) { it }
        try {
            cache.put(key, bytes)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // The browser can refuse to keep it. The next card asks again.
        }
        return bytes
    }
}
