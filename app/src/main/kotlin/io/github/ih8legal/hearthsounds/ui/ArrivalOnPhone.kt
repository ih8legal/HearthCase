package io.github.ih8legal.hearthsounds.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import io.github.ih8legal.hearthsounds.App
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.landing.Landing

/** The card and its token, as the phone paints them. */
@Composable
fun FlyingCard(
    arrival: Arrival,
    index: CardIndex,
) {
    FlyingCard(
        arrival,
        card = { modifier -> WholeCardImage(arrival.card, index, modifier, large = true) },
        token = { modifier -> Token(arrival, index, modifier) },
    )
}

/** Loads the dust and the cracks the way the phone keeps them, and then lands. */
suspend fun Arrival.land(
    app: App,
    index: CardIndex,
) = land(
    dust = { runCatching { app.landings.dust(index).asImageBitmap() }.getOrNull() },
    crackPicture = { runCatching { app.landings.cracks(index).asImageBitmap() }.getOrNull() },
    doorPicture = { runCatching { app.landings.doors(index).asImageBitmap() }.getOrNull() },
)

/** Loads what every landing needs, so that the first card doesn't have to do without. */
suspend fun App.prepareLandings(index: CardIndex) {
    runCatching { landings.dust(index) }
    runCatching { landings.cracks(index) }
    runCatching { landings.doors(index) }
    Landing.entries.forEach { thuds.prepare(it, index) }
}
