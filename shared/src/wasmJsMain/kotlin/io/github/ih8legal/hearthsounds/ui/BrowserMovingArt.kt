@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.dp
import io.github.ih8legal.hearthsounds.art.ArtVersion
import io.github.ih8legal.hearthsounds.art.BrowserArtStore
import io.github.ih8legal.hearthsounds.art.BrowserLookPainter
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.platform.BrowserFittedArt
import io.github.ih8legal.hearthsounds.platform.CardArtImage
import io.github.ih8legal.hearthsounds.resources.Res
import io.github.ih8legal.hearthsounds.resources.couldnt_load
import io.github.ih8legal.hearthsounds.resources.ic_retry
import io.github.ih8legal.hearthsounds.resources.view_art
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Faces are mostly in the upper half of the art, as on the card's page in the app. */
private val upperHalf = BiasAlignment(0f, -0.4f)

@JsFun("() => window.matchMedia('(prefers-reduced-motion: reduce)').matches")
private external fun prefersReducedMotion(): Boolean

/**
 * One view of a card. Normal art is the still picture. Golden and signature art move, and stand still when they can't
 * be seen or when the browser asks for less motion.
 */
@Composable
fun BrowserCardPicture(
    card: Card,
    view: CardView,
    index: CardIndex,
    shown: Boolean,
    artUrl: String,
    looks: BrowserArtStore,
    onClick: () -> Unit,
) {
    val window = LocalWindowInfo.current.containerSize
    var onScreen by remember { mutableStateOf(true) }
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .onGloballyPositioned { place ->
                onScreen = place.boundsInWindow().overlaps(Rect(0f, 0f, window.width.toFloat(), window.height.toFloat()))
            }
            .clickable(onClickLabel = stringResource(Res.string.view_art), onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        CardArtImage(artUrl, Modifier.fillMaxSize(), ContentScale.Crop, thumbnail = false)
        val moving = if (shown && view.version != ArtVersion.NORMAL) movingLook(looks, card, view, index, onScreen) else null
        if (moving?.painter != null) {
            Image(
                moving.painter,
                contentDescription = null,
                // The clickable parent merges this picture away, so the website never gives it an id. A merge of its
                // own keeps the tag, which is how the screenshots know the art is moving.
                modifier = Modifier.semantics(mergeDescendants = true) { testTag = "moving art" }.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alignment = upperHalf,
            )
        }
        if (moving != null && moving.painter == null) {
            if (moving.failed) {
                Surface({ moving.retry() }, shape = CircleShape, color = extraColors.card) {
                    Row(
                        Modifier.heightIn(min = 48.dp).padding(start = 16.dp, end = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(painterResource(Res.drawable.ic_retry), null)
                        Text(stringResource(Res.string.couldnt_load))
                    }
                }
            } else {
                Box(
                    Modifier.testTag("loading art").size(56.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(Modifier.size(32.dp), color = Color.White)
                }
            }
        }
    }
}

private class MovingLook(
    val painter: BrowserLookPainter?,
    val failed: Boolean,
    val retry: () -> Unit,
)

@Composable
private fun movingLook(
    looks: BrowserArtStore,
    card: Card,
    view: CardView,
    index: CardIndex,
    onScreen: Boolean,
): MovingLook {
    var painter by remember(card.id, view) { mutableStateOf<BrowserLookPainter?>(null) }
    var failed by remember(card.id, view) { mutableStateOf(false) }
    var tries by remember(card.id, view) { mutableIntStateOf(0) }
    LaunchedEffect(card.id, view, index, tries) {
        failed = false
        val loaded = looks.load(card, view.version, index)
        painter = loaded.getOrNull()?.let { BrowserLookPainter(it) }
        failed = painter == null
    }
    LaunchedEffect(painter, onScreen) {
        val picture = painter ?: return@LaunchedEffect
        val clock = currentCoroutineContext()[MotionDurationScale]
        while (isActive && onScreen) {
            val still = clock?.scaleFactor == 0f || prefersReducedMotion()
            if (still) delay(200) else withFrameNanos(picture::goToSeconds)
        }
    }
    return MovingLook(painter, failed) { tries++ }
}

private fun BrowserLookPainter.goToSeconds(nanos: Long) {
    seconds = art.seconds(nanos)
}

/** The picture on its own. The address is the caller's. Back closes it. */
@Composable
fun BrowserFullArt(
    card: Card,
    view: CardView,
    index: CardIndex,
    artUrl: String,
    looks: BrowserArtStore,
    onBack: () -> Unit,
) {
    val moving = if (view.version == ArtVersion.NORMAL) null else movingLook(looks, card, view, index, onScreen = true)
    FullScreenArt(
        onBack,
        overlay = {
            if (moving != null && moving.painter == null) {
                if (moving.failed) {
                    Surface({ moving.retry() }, shape = CircleShape, color = extraColors.card) {
                        Row(
                            Modifier.heightIn(min = 48.dp).padding(start = 16.dp, end = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(painterResource(Res.drawable.ic_retry), null)
                            Text(stringResource(Res.string.couldnt_load))
                        }
                    }
                } else {
                    Box(
                        Modifier.testTag("loading art").size(56.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(Modifier.size(32.dp), color = Color.White)
                    }
                }
            }
        },
    ) { zoomable, reportSize ->
        val painter = moving?.painter
        if (painter != null) {
            SideEffect { reportSize(painter.intrinsicSize) }
            Image(
                painter,
                card.name,
                zoomable.semantics(mergeDescendants = true) { testTag = "moving art" },
                contentScale = ContentScale.Fit,
            )
        } else {
            BrowserFittedArt(artUrl, zoomable, reportSize)
        }
    }
}
