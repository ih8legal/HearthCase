package io.github.ih8legal.hearthsounds.platform

import io.github.ih8legal.hearthsounds.audio.BrowserSoundPlayer
import io.github.ih8legal.hearthsounds.audio.BrowserSoundStore
import io.github.ih8legal.hearthsounds.data.BrowserCardRepository
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.Corrections
import io.github.ih8legal.hearthsounds.data.Favorites
import io.github.ih8legal.hearthsounds.data.GameServers
import io.github.ih8legal.hearthsounds.data.artRelayUrl
import io.github.ih8legal.hearthsounds.share.BrowserSharing
import io.github.ih8legal.hearthsounds.ui.BrowserLibrarySettings
import kotlinx.coroutines.CoroutineScope

class BrowserHearthsoundsPlatform(scope: CoroutineScope) : HearthsoundsPlatform {
    override val cardList: CardIndexRepository = BrowserCardRepository()

    /** What nobody can collect. */
    val npcList: CardIndexRepository = BrowserCardRepository("npcs")
    override val soundRepository = BrowserSoundStore(GameServers(), scope)
    override val soundPlayback = BrowserSoundPlayer(scope)
    override val shareService = BrowserSharing(scope)
    override val librarySettings = BrowserLibrarySettings()
    override val favorites = Favorites(librarySettings)
    override val corrections = Corrections(librarySettings)
    override fun artUrl(index: CardIndex, cardId: String): String = index.artRelayUrl(cardId)
}
