@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import io.github.ih8legal.hearthsounds.art.ArtVersion
import io.github.ih8legal.hearthsounds.art.BrowserArtStore
import io.github.ih8legal.hearthsounds.art.BrowserLookPainter
import io.github.ih8legal.hearthsounds.cards.ArtPlace
import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.cards.BrowserCards
import io.github.ih8legal.hearthsounds.cards.BrowserGoldenFrame
import io.github.ih8legal.hearthsounds.cards.CardBox
import io.github.ih8legal.hearthsounds.cards.isSkin
import io.github.ih8legal.hearthsounds.models.BrowserDiamonds
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.resources.Res
import io.github.ih8legal.hearthsounds.resources.view_card
import io.github.ih8legal.hearthsounds.resources.view_hero
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** A library tile is about this many pixels wide. A page and the full screen are larger, so the letters stay sharp. */
private const val TILE = 360
private const val PAGE = 720
private const val FULL = 960

@JsFun("() => window.matchMedia('(prefers-reduced-motion: reduce)').matches")
private external fun prefersReducedMotion(): Boolean

/** The browser asked for less motion, so a card should already be on its page. */
fun browserAsksForLessMotion(): Boolean = prefersReducedMotion()

/** A whole card in the library. It stands still, including when the card is golden in the game. */
@Composable
fun BrowserWholeTile(
    card: Card,
    index: CardIndex,
    cards: BrowserCards,
    onClick: (Rect?) -> Unit,
    enabled: Boolean = true,
    isGone: () -> Boolean = { false },
) {
    val place = remember { TileSpot() }
    val painted = rememberWhole(cards, card, index, TILE, onBoard = false, shown = true, pause = true)
    WholeBody(
        card,
        painted,
        Modifier
            .fillMaxWidth()
            .aspectRatio(CardBox.RATIO)
            .onGloballyPositioned { place.of = it }
            .graphicsLayer { alpha = if (isGone()) 0f else 1f }
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled, role = Role.Button) { onClick(place.of?.spot()) },
    )
}

/** The "Card", "Golden card" or "Hero" view. Golden art moves once the frame is painted. */
@Composable
fun BrowserWholePicture(
    card: Card,
    view: CardView,
    index: CardIndex,
    shown: Boolean,
    cards: BrowserCards,
    looks: BrowserArtStore,
    diamonds: BrowserDiamonds,
    onClick: () -> Unit,
    arrival: Arrival? = null,
) {
    if (view == CardView.DIAMOND_CARD) {
        BrowserDiamondPicture(card, index, shown, diamonds, onClick)
        return
    }
    val onBoard = view == CardView.HERO
    val painted = rememberWhole(cards, card, index, PAGE, onBoard, shown, pause = false)
    val golden = if (view == CardView.GOLDEN_CARD) rememberGolden(cards, looks, card, index, PAGE, shown) else null
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val place = Modifier.placeOfCard()
        WholeBody(
            card,
            painted,
            place
                .landingPlace(
                    arrival,
                    isPortrait = onBoard || card.isSkin,
                    whileBurning = if (arrival?.isBurning == true) Modifier.browserBurning(arrival) else Modifier,
                )
                // The hero itself is where it lies on the board.
                .then(if (onBoard) Modifier.graphicsLayer { lieOnBoard(BoardLook.HERO) } else Modifier)
                .clip(RoundedCornerShape(24.dp))
                .clickable(onClickLabel = stringResource(if (card.isSkin) Res.string.view_hero else Res.string.view_card)) {
                    if (arrival?.isOver == false) arrival.skip() else onClick()
                },
            golden = golden,
        )
        if (arrival != null) BrowserTokenOnBoard(arrival, index, cards, place)
    }
}

/** The same card on its own address. Golden art keeps moving. */
@Composable
fun BrowserWholeFull(
    card: Card,
    view: CardView,
    index: CardIndex,
    cards: BrowserCards,
    looks: BrowserArtStore,
    diamonds: BrowserDiamonds,
    onBack: () -> Unit,
) {
    if (view == CardView.DIAMOND_CARD) {
        BrowserDiamondFull(card, index, diamonds, onBack)
        return
    }
    val onBoard = view == CardView.HERO
    val painted = rememberWhole(cards, card, index, FULL, onBoard, shown = true, pause = false)
    val golden = if (view == CardView.GOLDEN_CARD) rememberGolden(cards, looks, card, index, FULL, shown = true) else null
    FullScreenArt(onBack) { zoomable, reportSize ->
        val shown = golden?.painter ?: painted.image?.let { StillCard(it) }
        if (shown != null) SideEffect { reportSize(shown.intrinsicSize) }
        if (shown != null) {
            val tag = if (golden?.painter != null) "moving art" else "whole card"
            Image(
                shown,
                card.name,
                zoomable.semantics(mergeDescendants = true) { testTag = tag },
                contentScale = ContentScale.Fit,
            )
        } else {
            Box(zoomable, contentAlignment = Alignment.Center) { LoadingOrName(card, painted.failed && golden?.failed != false) }
        }
    }
}

private class TileSpot {
    var of: LayoutCoordinates? = null
}

private fun LayoutCoordinates.spot(): Rect? = if (isAttached) Rect(positionInRoot(), size.toSize()) else null

/** Loads the dust and the cracks the way the website keeps them, and then lands. */
suspend fun Arrival.landOnPage(
    cards: BrowserCards,
    index: CardIndex,
) = land(
    dust = { runCatching { cards.dust(index) }.getOrNull() },
    crackPicture = { runCatching { cards.cracks(index) }.getOrNull() },
    doorPicture = { runCatching { cards.doors(index) }.getOrNull() },
)

/** The card, or what it is on the board, while it is in the air. */
@Composable
fun BrowserFlightCard(
    card: Card,
    index: CardIndex,
    cards: BrowserCards,
    onBoard: Boolean,
    modifier: Modifier,
    onReady: () -> Unit = {},
) {
    var image by remember(card.id, index.built, onBoard) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(card.id, index.built, onBoard) {
        val painted = runCatching { cards.card(card, index, PAGE, onBoard) }.getOrNull()
        image = painted
        if (painted != null) onReady()
    }
    val shown = image
    if (shown != null) {
        Image(shown, card.name, modifier, contentScale = ContentScale.FillBounds)
    }
}

/** What a card looks like on the board. A weapon is behind its doors at first, and its frame is in front of them. */
@Composable
fun BrowserToken(
    arrival: Arrival,
    index: CardIndex,
    cards: BrowserCards,
    modifier: Modifier,
) {
    Box(modifier) {
        BrowserFlightCard(arrival.card, index, cards, onBoard = true, Modifier.fillMaxSize().doors(arrival)) { arrival.hasToken = true }
        if (!arrival.hasDoors) return@Box
        var frame by remember(arrival) { mutableStateOf<ImageBitmap?>(null) }
        LaunchedEffect(arrival) {
            frame = runCatching { cards.card(arrival.card, index, PAGE, onBoard = true, isHollow = true) }.getOrNull()
            if (frame != null) arrival.hasFrame = true
        }
        frame?.let { Image(it, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
    }
}

/** What has just landed, until it has turned back into the card. It has to be in the same place. */
@Composable
private fun BrowserTokenOnBoard(
    arrival: Arrival,
    index: CardIndex,
    cards: BrowserCards,
    modifier: Modifier,
) {
    val look = arrival.look
    if (arrival.landing == null || look == null || arrival.isOver) return
    Box(
        modifier
            .testTag("token")
            .graphicsLayer { alpha = if (arrival.hasLanded) 1f else 0f }
            .pointerInput(arrival) { detectTapGestures { arrival.skip() } },
    ) {
        Image(
            look.tokenShadow(),
            contentDescription = null,
            Modifier.fillMaxSize().graphicsLayer {
                asToken(look, arrival.change)
                alpha *= SHADE
            },
            contentScale = ContentScale.FillBounds,
        )
        BrowserToken(arrival, index, cards, Modifier.fillMaxSize().graphicsLayer { asToken(look, arrival.change) })
    }
}

private class WholePicture(
    val image: ImageBitmap?,
    val failed: Boolean,
)

@Composable
private fun rememberWhole(
    cards: BrowserCards,
    card: Card,
    index: CardIndex,
    width: Int,
    onBoard: Boolean,
    shown: Boolean,
    pause: Boolean,
): WholePicture {
    var image by remember(card.id, index.built, width, onBoard) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(card.id, index.built, width, onBoard) { mutableStateOf(false) }
    var tries by remember(card.id, index.built, width, onBoard) { mutableIntStateOf(0) }
    LaunchedEffect(card.id, index.built, width, onBoard, shown, tries) {
        if (!shown || image != null) return@LaunchedEffect
        if (pause) delay(200)
        failed = false
        try {
            image = cards.card(card, index, width, onBoard)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            println("Whole card ${card.id}: ${e.message}")
            if (tries < 4 && e.message == "WebGL isn't ready") {
                delay(300)
                tries++
            } else {
                failed = true
            }
        }
    }
    return WholePicture(image, failed)
}

private class GoldenPicture(
    val painter: Painter?,
    val failed: Boolean,
)

@Composable
private fun rememberGolden(
    cards: BrowserCards,
    looks: BrowserArtStore,
    card: Card,
    index: CardIndex,
    width: Int,
    shown: Boolean,
): GoldenPicture {
    var frame by remember(card.id, index.built, width) { mutableStateOf<BrowserGoldenFrame?>(null) }
    var look by remember(card.id, index.built) { mutableStateOf<BrowserLookPainter?>(null) }
    var failed by remember(card.id, index.built, width) { mutableStateOf(false) }
    LaunchedEffect(card.id, index.built, width, shown) {
        if (!shown || frame != null) return@LaunchedEffect
        try {
            frame = cards.goldenFrame(card, index, width)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            println("Golden frame ${card.id}: ${e.message}")
            failed = true
        }
    }
    LaunchedEffect(card.id, index.built, shown) {
        if (!shown || look != null) return@LaunchedEffect
        val loaded = looks.load(card, ArtVersion.GOLDEN, index)
        look = loaded.getOrNull()?.let { BrowserLookPainter(it, withBars = true) }
        if (look == null) failed = true
    }
    LaunchedEffect(look, shown) {
        val picture = look ?: return@LaunchedEffect
        val clock = currentCoroutineContext()[MotionDurationScale]
        while (isActive && shown) {
            val still = clock?.scaleFactor == 0f || prefersReducedMotion()
            if (still) delay(200) else withFrameNanos(picture::goToSeconds)
        }
    }
    val framePicture = frame
    val art = look
    val painter = if (framePicture != null && art != null) BrowserGoldenPainter(art, framePicture) else null
    return GoldenPicture(painter, failed && painter == null)
}

private fun BrowserLookPainter.goToSeconds(nanos: Long) {
    seconds = art.seconds(nanos)
}

@Composable
private fun WholeBody(
    card: Card,
    painted: WholePicture,
    modifier: Modifier,
    golden: GoldenPicture? = null,
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        val moving = golden?.painter
        val still = painted.image
        when {
            moving != null ->
                Image(
                    moving,
                    card.name,
                    Modifier.semantics(mergeDescendants = true) { testTag = "moving art" }.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            still != null ->
                Image(
                    still,
                    card.name,
                    Modifier.semantics(mergeDescendants = true) { testTag = "whole card" }.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            else -> LoadingOrName(card, painted.failed && golden?.failed != false)
        }
    }
}

@Composable
private fun LoadingOrName(
    card: Card,
    failed: Boolean,
) {
    if (!failed) {
        Box(
            Modifier.testTag("loading art").size(56.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(Modifier.size(32.dp), color = Color.White)
        }
    } else {
        Text(
            card.name,
            Modifier.padding(horizontal = 16.dp).clearAndSetSemantics {},
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private class StillCard(
    private val image: ImageBitmap,
) : Painter() {
    override val intrinsicSize = Size(image.width.toFloat(), image.height.toFloat())

    override fun DrawScope.onDraw() {
        drawImage(image, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()))
    }
}

/** The frame over the moving art, with the hole letting that art through. The same drawing as the phone. */
private class BrowserGoldenPainter(
    private val art: BrowserLookPainter,
    private val frame: BrowserGoldenFrame,
) : Painter() {
    override val intrinsicSize = Size(frame.frame.width.toFloat(), frame.frame.height.toFloat())

    override fun DrawScope.onDraw() {
        val place = frame.art
        val corner = Offset(place.left * size.width, place.top * size.height)
        drawIntoCanvas { it.saveLayer(size.toRect(), Paint()) }
        translate(corner.x, corner.y) {
            with(art) { draw(Size(place.width * size.width, place.height * size.height)) }
        }
        fill(frame.opening, BlendMode.DstIn)
        drawIntoCanvas { it.restore() }
        fill(frame.frame, BlendMode.SrcOver)
    }

    private fun DrawScope.fill(
        image: ImageBitmap,
        mode: BlendMode,
    ) = drawImage(
        image,
        srcOffset = IntOffset.Zero,
        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        blendMode = mode,
        filterQuality = FilterQuality.Medium,
    )
}
