package io.github.ih8legal.hearthsounds.ui

import io.github.ih8legal.hearthsounds.data.Card

/**
 * A card's own way to come into play. The phone has one. The website lands like every other card until that is shared.
 */
interface OwnWay {
    var isReady: Boolean

    /** Whether everything for it is there, so that it will be ready in a moment. */
    val isLoaded: Boolean
    val change: Float

    /** So many seconds pass until the card is there again. */
    val changes: Float

    /** For how many seconds a card waits at most until this is loaded. */
    val patience: Float

    fun skip()
}

/** Makes that way for one card, or none. The phone sets this when it starts. The website leaves it empty until T21. */
fun interface OwnMaker {
    fun make(card: Card): OwnWay?
}

/**
 * The phone points this at its own entrances. A card with a scene then still burns away on the board.
 * The website keeps the empty one, so those cards land like every other minion until their entrances are shared.
 */
var makeOwnEntrance: OwnMaker = OwnMaker { null }
