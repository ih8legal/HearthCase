package io.github.ih8legal.hearthsounds.data

import android.content.Context
import android.net.ConnectivityManager
import io.github.ih8legal.hearthsounds.audio.SoundStore
import io.github.ih8legal.hearthsounds.cards.CardPictures
import io.github.ih8legal.hearthsounds.cards.boardLook
import io.github.ih8legal.hearthsounds.cards.isSkin
import io.github.ih8legal.hearthsounds.cards.seat
import io.github.ih8legal.hearthsounds.entrances.Entrances
import io.github.ih8legal.hearthsounds.landing.LandingPictures
import io.github.ih8legal.hearthsounds.ui.opener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File

/**
 * Loads what the cards on the screen need to come into play, before anybody taps one of them. An entrance can take several
 * megabytes, so this only happens where the internet doesn't cost anything.
 */
class Ahead(
    context: Context,
    client: OkHttpClient,
    private val entrances: Entrances,
    private val sounds: SoundStore,
    private val cards: CardPictures,
    private val landings: LandingPictures,
) {
    private val network = context.getSystemService(ConnectivityManager::class.java)

    /** The phone can leave the Wi-Fi in the middle of a card, so every single request asks. */
    private val onlyIfFree =
        client
            .newBuilder()
            .addInterceptor {
                if (network.isActiveNetworkMetered) throw IOException("This can wait until the internet doesn't cost anything")
                it.proceed(it.request())
            }.build()

    /** What somebody waits for comes first, so this only takes a few of the downloads. */
    private val servers = GameServers(onlyIfFree, most = 3)
    private val parts = PartStore(File(context.cacheDir, "textures"), servers)
    private val turn = Semaphore(1)

    /** Loads one card after the other. If something can't be loaded, there will be another try when it is needed. */
    suspend fun fetch(
        card: Card,
        index: CardIndex,
    ) {
        turn.withPermit {
            // Unpacking and saving what arrives would get in the way of somebody who is scrolling.
            withContext(Dispatchers.IO) {
                if (network.isActiveNetworkMetered) return@withContext
                try {
                    fetchBoard(card, index)
                } catch (_: IOException) {
                    // The rest can still be there in time.
                }
                try {
                    card.opener?.let { sounds.fetchAhead(it, index, servers) }
                    card.scene?.let { entrances.fetchAhead(it, index, parts, onlyIfFree::unpacked) }
                } catch (_: IOException) {
                    // Then the card has to wait for it.
                }
            }
        }
    }

    /** All cards of a set share theirs, so mostly it is there already. */
    private suspend fun fetchBoard(
        card: Card,
        index: CardIndex,
    ) {
        if (card.boardLook == null && !card.isSkin) return
        val seat = card.seat
        if (seat == null) {
            landings.fetchBoardAhead(card.set, index, parts, onlyIfFree::unpacked)
        } else {
            cards.fetchSeatAhead(card.set, seat, index, parts, onlyIfFree::unpacked)
        }
    }
}
