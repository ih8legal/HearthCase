package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import coil3.compose.AsyncImage
import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.cards.WholeCard
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex

/** What was on the board before. Nothing is there until it is painted. */
@Composable
internal fun OnBoard(
    card: Card,
    index: CardIndex,
    modifier: Modifier,
) {
    AsyncImage(WholeCard(card, index, large = true, onBoard = true), contentDescription = null, modifier, filterQuality = FilterQuality.Medium)
}

/** What a card looks like on the board. There is nothing to be seen before that is painted. */
@Composable
internal fun Token(
    arrival: Arrival,
    index: CardIndex,
    modifier: Modifier,
) {
    Box(modifier) {
        AsyncImage(
            model = WholeCard(arrival.card, index, large = true, onBoard = true),
            contentDescription = null, // The card says it all.
            modifier = Modifier.fillMaxSize().doors(arrival),
            onSuccess = { arrival.hasToken = true },
            filterQuality = FilterQuality.Medium,
        )
        if (arrival.hasDoors) {
            AsyncImage(
                model = WholeCard(arrival.card, index, large = true, onBoard = true, isHollow = true),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                onSuccess = { arrival.hasFrame = true },
                filterQuality = FilterQuality.Medium,
            )
        }
    }
}

/** Shows what has just landed on the board, until it has turned back into the card. It has to be in the same place. */
@Composable
internal fun TokenOnBoard(
    arrival: Arrival,
    index: CardIndex,
    modifier: Modifier,
) {
    val look = arrival.look
    if (arrival.landing == null || look == null || arrival.isOver) return
    // It is there from the start, so that it is painted in time.
    Box(modifier.testTag("token").graphicsLayer { alpha = if (arrival.hasLanded) 1f else 0f }.pointerInput(arrival) { detectTapGestures { arrival.skip() } }) {
        Image(
            look.shadow,
            contentDescription = null,
            Modifier.fillMaxSize().graphicsLayer {
                asToken(look, arrival.change)
                alpha *= SHADE
            },
            contentScale = ContentScale.FillBounds,
        )
        Token(arrival, index, Modifier.fillMaxSize().graphicsLayer { asToken(look, arrival.change) })
    }
}

internal val BoardLook.shadow get() = tokenShadow()
