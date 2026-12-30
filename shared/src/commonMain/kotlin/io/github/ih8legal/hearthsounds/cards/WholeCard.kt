package io.github.ih8legal.hearthsounds.cards

import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex

/**
 * Asks Coil for the picture of a whole card.
 *
 * @param large if it should be good enough for the full screen. All the places that need such a one share it.
 * @param onBoard see [face]
 * @param isHollow if its art should be missing, so that something else can be seen there
 */
class WholeCard(
    val card: Card,
    val index: CardIndex,
    val large: Boolean = false,
    val onBoard: Boolean = false,
    val isHollow: Boolean = false,
) {
    /** Another picture has another key. */
    val key: String get() = "${if (onBoard) "board" else "card"}${if (isHollow) " frame" else ""} ${card.id} ${index.built}${if (large) " large" else ""}"

    override fun equals(other: Any?): Boolean = other is WholeCard && other.key == key

    override fun hashCode(): Int = key.hashCode()
}
