package io.github.ih8legal.hearthsounds.ui

import androidx.compose.ui.graphics.ImageBitmap
import io.github.ih8legal.hearthsounds.cards.Seat
import io.github.ih8legal.hearthsounds.resources.*
import org.jetbrains.compose.resources.stringResource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.ih8legal.hearthsounds.App
import io.github.ih8legal.hearthsounds.art.artRequest
import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.cards.boardLook
import io.github.ih8legal.hearthsounds.cards.seat
import io.github.ih8legal.hearthsounds.cards.standing
import io.github.ih8legal.hearthsounds.cards.isSkin
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import kotlinx.coroutines.flow.first

/** Cards with more sounds than this, mostly heroes, get smaller rows. */
private const val FEW_SOUNDS = 6
private val widest = 640.dp

/** The art is cropped to a little wider than it is high. Signature art is a tall picture, so it gets more height. */
private const val WIDE = 1.08f
private const val TALL = 0.8f

/** A whole card doesn't use the full width, so that the page still starts on the screen. */
private const val WHOLE = 0.87f

private val pictureShape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)

/**
 * Everything about a card.
 *
 * @param arrival if the card was just picked in the library
 * @param hasEntrance if its entrance can be heard then
 * @param bar and [dives] see [CardPage]
 */
@Composable
fun CardScreen(
    index: CardIndex,
    card: Card,
    details: Boolean,
    arrival: Arrival?,
    hasEntrance: Boolean,
    bar: TopBar,
    dives: Boolean,
    onPicture: (CardView) -> Unit,
    onBack: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as App
    val views = card.views(details)
    var board by remember(card, index) { mutableStateOf<BoardPicture?>(null) }
    LaunchedEffect(card, index) {
        val seat = card.seat
        val around = seat?.let { runCatching { app.cards.seat(card.set, it, index) }.getOrNull() }
        val ground = around ?: runCatching { app.landings.board(card.set, index) }.getOrNull()
        if (ground != null) board = BoardPicture(ground.asImageBitmap(), seat.takeIf { around != null })
        arrival?.hasGround = true
    }
    val standing = remember(card, index) { index.standing(card) }
    val isFar = arrival?.own != null && card.seat == Seat.HERO
    var far by remember(card, index) { mutableStateOf<ImageBitmap?>(null) }
    if (isFar) LaunchedEffect(card, index) { far = runCatching { app.cards.wholeBoard(card.set, index) }.getOrNull()?.asImageBitmap() }
    if (arrival != null) {
        LaunchedEffect(arrival) { arrival.land(app, index) }
        LaunchedEffect(arrival) { app.prepareEntrance(arrival, index) }
        if (hasEntrance) LaunchedEffect(arrival) { playCardEntrance(arrival, index, app.soundRepository, app.soundPlayback, app.thuds) }
    }
    CardPage(
        index,
        card,
        details,
        onBack,
        onPicture,
        views = views,
        bar = bar,
        dives = dives,
        pagingEnabled = arrival?.isOver != false,
        nudge = arrival?.shake ?: Offset.Zero,
        quake = arrival?.quake ?: 0f,
        backdrop =
            if (views.any(CardView::isWhole)) {
                {
                    Board(board, card.seat != null, card.boardLook, arrival, Modifier.asHighAsForACard().shadedBy(arrival), standing, far) { one, place ->
                        OnBoard(one, index, place)
                    }
                }
            } else {
                null
            },
        overlay = if (arrival != null) { { around -> EntranceOnBoard(arrival, Modifier.asHighAsForACard(), around) } } else null,
        picture = { view, shown ->
            val moving = if (shown) movingArt(card, view, index) else null
            if (view.isWhole) {
                CardItself(index, card, moving, onBoard = view == CardView.HERO, arrival.takeIf { view == views.first() }) {
                    if (arrival?.isOver == false) arrival.skip() else onPicture(view)
                }
            } else {
                CardArt(index, card, moving) { onPicture(view) }
            }
        },
    )
}

@Composable
private fun CardItself(
    index: CardIndex,
    card: Card,
    moving: MovingArt?,
    onBoard: Boolean,
    arrival: Arrival?,
    onClick: () -> Unit,
) {
    Box(Modifier.asHighAsForACard(), contentAlignment = Alignment.Center) {
        val place = Modifier.placeOfCard()
        Box(
            place
                .landingPlace(
                    arrival,
                    isPortrait = onBoard || card.isSkin,
                    whileBurning = if (arrival?.isBurning == true) Modifier.burning(arrival) else Modifier,
                )
                // The hero itself is where it lies on the board.
                .then(if (onBoard) Modifier.graphicsLayer { lieOnBoard(BoardLook.HERO) } else Modifier)
                .clip(RoundedCornerShape(24.dp))
                .clickable(onClickLabel = stringResource(if (card.isSkin) Res.string.view_hero else Res.string.view_card), onClick = onClick),
        ) {
            // The normal card stays until the other one is there.
            Crossfade(moving?.shown) { shown ->
                when (shown) {
                    null -> WholeCardImage(card, index, Modifier.fillMaxSize(), large = true, onBoard = onBoard)
                    is MovingPicture -> Image(shown.painter, card.name, Modifier.testTag("moving art").fillMaxSize())
                    is MovingScene -> Unit
                }
            }
            // It comes by itself when it is ready.
            AnimatedContent(moving?.scene, Modifier.fillMaxSize(), { EnterTransition.None togetherWith fadeOut() }) { scene ->
                if (scene != null) DiamondCard(scene, card.name, Modifier.fillMaxSize())
            }
            if (moving != null) MovingArtStatus(moving, Modifier.align(Alignment.Center))
        }
        if (arrival != null) TokenOnBoard(arrival, index, place)
    }
}

@Composable
private fun CardArt(
    index: CardIndex,
    card: Card,
    moving: MovingArt?,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClickLabel = stringResource(Res.string.view_art), onClick = onClick),
    ) {
        // The normal art stays until the other version is there.
        AsyncImage(
            model = artRequest(LocalContext.current, index.artUrl(card.id)),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            alignment = upperHalf,
        )
        Crossfade(moving?.shown as? MovingPicture) { shown ->
            if (shown != null) {
                Image(
                    shown.painter,
                    contentDescription = null,
                    modifier = Modifier.testTag("moving art").fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    alignment = upperHalf,
                )
            }
        }
        if (moving != null) MovingArtStatus(moving, Modifier.align(Alignment.Center))
    }
}
