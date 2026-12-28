package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.LocalActivity
import androidx.core.view.WindowCompat
import coil3.compose.AsyncImage
import io.github.ih8legal.hearthsounds.art.artRequest
import io.github.ih8legal.hearthsounds.cards.CardBox
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex

/** The card or its art on its own. Pinch or double-tap to zoom, drag to look around. */
@Composable
fun ArtScreen(
    index: CardIndex,
    card: Card,
    view: CardView,
    onBack: () -> Unit,
) {
    LightButtonsWhileShown()
    val moving = movingArt(card, view, index)
    FullScreenArt(
        onBack,
        overlay = {
            if (moving != null) MovingArtStatus(moving, Modifier.align(Alignment.Center))
        },
    ) { zoomable, reportSize ->
        val shown = moving?.shown
        if (shown != null) SideEffect { reportSize(shown.size) }
        if (shown is MovingPicture) {
            Image(shown.painter, card.name, zoomable, contentScale = ContentScale.Fit)
        } else if (view.isWhole) {
            // The normal version stays until the other one is there.
            if (shown == null) WholeCardImage(card, index, zoomable, large = true, onBoard = view == CardView.HERO, onSize = reportSize)
            moving?.scene?.let {
                // The gestures belong to the whole screen, and not only to the card.
                Box(zoomable, contentAlignment = Alignment.Center) { DiamondCard(it, card.name, Modifier.aspectRatio(CardBox.RATIO)) }
            }
        } else {
            AsyncImage(
                model = artRequest(LocalContext.current, index.artUrl(card.id)),
                contentDescription = card.name,
                modifier = zoomable,
                onSuccess = { reportSize(it.painter.intrinsicSize) },
                contentScale = ContentScale.Fit,
            )
        }
    }
}

/** The background is black here, so the phone's navigation buttons have to be light. */
@Composable
private fun LightButtonsWhileShown() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        val before = bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightNavigationBars = false
        onDispose { bars.isAppearanceLightNavigationBars = before }
    }
}
