package io.github.ih8legal.hearthsounds.data

import android.content.Context
import android.net.ConnectivityManager
import io.github.ih8legal.hearthsounds.audio.SoundStore
import io.github.ih8legal.hearthsounds.entrances.Entrances
import io.github.ih8legal.hearthsounds.ui.opener
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient
import java.io.File

/**
 * Loads what the cards on the screen need to come into play, before anybody taps one of them. An entrance can take several
 * megabytes, so this only happens where the internet doesn't cost anything.
 */
class Ahead(
    private val context: Context,
    client: OkHttpClient,
    private val entrances: Entrances,
    private val sounds: SoundStore,
) {
    /** What somebody waits for comes first, so this only takes a few of the downloads. */
    private val servers = GameServers(client, most = 3)
    private val parts = PartStore(File(context.cacheDir, "textures"), servers)
    private val turn = Semaphore(1)

    /** Loads one card after the other. If something can't be loaded, there will be another try when it is needed. */
    suspend fun fetch(
        card: Card,
        index: CardIndex,
    ) {
        turn.withPermit {
            if (context.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered) return
            try {
                card.opener?.let { sounds.fetchAhead(it, index, servers) }
                card.scene?.let { entrances.fetchAhead(it, index, parts) }
            } catch (_: IOException) {
                // Then the card has to wait for it.
            }
        }
    }
}
