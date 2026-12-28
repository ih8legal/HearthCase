package io.github.ih8legal.hearthsounds.audio

import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.landing.Landing

/** The thud a card makes when it lands. It plays together with the entrance, not instead of it. */
interface LandingSounds {
    suspend fun prepare(landing: Landing, index: CardIndex)

    /** @return false if the thud isn't there yet. Then nothing can be heard. */
    fun play(landing: Landing, index: CardIndex): Boolean
}
