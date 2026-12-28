package io.github.ih8legal.hearthsounds.ui

import io.github.ih8legal.hearthsounds.resources.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import coil3.compose.AsyncImage
import io.github.ih8legal.hearthsounds.App
import io.github.ih8legal.hearthsounds.art.ArtVersion
import io.github.ih8legal.hearthsounds.art.artRequest
import io.github.ih8legal.hearthsounds.cards.CardBox
import io.github.ih8legal.hearthsounds.cards.isSkin
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.CardSound
import io.github.ih8legal.hearthsounds.share.ShareRequest
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.ceil
import kotlin.math.roundToInt

/** Cards with more sounds than this, mostly heroes, get smaller rows. */
private const val FEW_SOUNDS = 6
private val widest = 640.dp

/** The art is cropped to a little wider than it is high. Signature art is a tall picture, so it gets more height. */
private const val WIDE = 1.08f
private const val TALL = 0.8f

/** A whole card doesn't use the full width, so that the page still starts on the screen. */
private const val WHOLE = 0.87f

/** A sound that starts later than this after a landing seems to have nothing to do with it. */
private const val LATE_MS = 500L

private val pictureShape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)

/** Faces are mostly in the upper half of the art. */
private val upperHalf = BiasAlignment(0f, -0.4f)

/**
 * Everything about a card.
 *
 * @param arrival if the card was just picked in the library
 * @param hasEntrance if its entrance can be heard then
 */
@Composable
fun CardScreen(
    index: CardIndex,
    card: Card,
    details: Boolean,
    arrival: Arrival?,
    hasEntrance: Boolean,
    onPicture: (CardView) -> Unit,
    onBack: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as App
    val views = card.views(details)
    var ground by remember(card.set, index) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(card.set, index) { runCatching { app.landings.board(card.set, index) }.onSuccess { ground = it.asImageBitmap() } }
    if (arrival != null) {
        LaunchedEffect(arrival) { arrival.land(app, index) }
        LaunchedEffect(arrival) { app.prepareEntrance(arrival, index) }
        if (hasEntrance) LaunchedEffect(arrival) { app.playEntrance(arrival, index) }
    }
    CardPage(
        index,
        card,
        details,
        onBack,
        onPicture,
        views = views,
        pagingEnabled = arrival?.isOver != false,
        nudge = arrival?.shake ?: Offset.Zero,
        quake = arrival?.quake ?: 0f,
        backdrop =
            if (views.any(CardView::isWhole)) {
                { Board(ground, Modifier.asHighAsForACard().shadedBy(arrival)) }
            } else {
                null
            },
        overlay = if (arrival != null) { { EntranceOnBoard(arrival, Modifier.asHighAsForACard()) } } else null,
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

/** With the files' names, because a newer list can put another sound in the same row. */
private fun Card.keyOf(sound: CardSound) = "$id ${sound.group} ${sound.label} ${sound.files.joinToString()}"

/** What a hero says when someone starts to play against it. */
private val Card.greeting: CardSound? get() = sounds.find { it.label == "Greetings" }

/**
 * Plays what the game plays when a card comes into play, as soon as it does that. The card waits a bit for the sound. A hero
 * without a card just says hello.
 */
private suspend fun App.playEntrance(
    arrival: Arrival,
    index: CardIndex,
) = coroutineScope {
    val sound = with(arrival.card) { if (isSkin) greeting else entrance }
    val key = sound?.let(arrival.card::keyOf)
    arrival.landing?.let { launch { thuds.prepare(it, index) } }
    val loading = async { if (sound == null || key == null) null else sounds.load(sound, index).getOrNull()?.also { player.prepare(key, it) } }
    launch {
        loading.join()
        arrival.hasSound = true
    }
    snapshotFlow { arrival.hasLanded }.first { it }
    arrival.landing?.let { thuds.play(it, index) }
    if (key == null) return@coroutineScope
    player.want(key)
    val loaded = if (arrival.needsSoundInTime) withTimeoutOrNull(LATE_MS) { loading.await() } else loading.await()
    when {
        player.waiting.value != key -> Unit // Its row was faster, or the person has picked another one.
        loaded == null -> player.forget(key)
        else -> player.toggle(key, loaded)
    }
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
        val place =
            Modifier
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 8.dp, bottom = 6.dp)
                .fillMaxHeight()
                .aspectRatio(CardBox.RATIO, matchHeightConstraintsFirst = true)
        Box(
            place
                .landingPlace(
                    arrival,
                    isPortrait = onBoard || card.isSkin,
                    whileBurning = if (arrival?.isBurning == true) Modifier.burning(arrival) else Modifier,
                )
                .clip(RoundedCornerShape(24.dp))
                .clickable(onClickLabel = stringResource(Res.string.view_card), onClick = onClick),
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
