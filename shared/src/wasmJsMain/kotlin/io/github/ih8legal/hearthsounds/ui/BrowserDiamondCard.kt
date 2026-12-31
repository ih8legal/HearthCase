@file:OptIn(ExperimentalComposeUiApi::class, kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.webgl.WebGLRenderTarget
import androidx.compose.ui.platform.webgl.rememberWebGLRenderTarget
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.ih8legal.hearthsounds.cards.CardBox
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.models.BrowserDiamondScene
import io.github.ih8legal.hearthsounds.models.BrowserDiamonds
import io.github.ih8legal.hearthsounds.models.WebDiamondStage
import io.github.ih8legal.hearthsounds.resources.Res
import io.github.ih8legal.hearthsounds.resources.couldnt_load
import io.github.ih8legal.hearthsounds.resources.ic_retry
import io.github.ih8legal.hearthsounds.resources.view_card
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.min
import kotlin.math.roundToInt

private const val MOST_STARTS = 3

@JsFun("() => window.matchMedia('(prefers-reduced-motion: reduce)').matches")
private external fun prefersReducedMotion(): Boolean

@JsFun("() => document.hidden")
private external fun pageHidden(): Boolean

@JsFun("() => document.documentElement.dataset.glLost === '1'")
private external fun contextWasLost(): Boolean

@JsFun("() => { document.documentElement.dataset.glLost = '0' }")
private external fun clearContextLost()

@JsFun(
    """() => {
  if (globalThis.__hearthGlWatch) return;
  globalThis.__hearthGlWatch = 1;
  const watch = () => {
    document.querySelectorAll('canvas').forEach((canvas) => {
      if (canvas.dataset.glWatch) return;
      canvas.dataset.glWatch = '1';
      canvas.addEventListener('webglcontextlost', (event) => {
        event.preventDefault();
        document.documentElement.dataset.glLost = '1';
      });
      canvas.addEventListener('webglcontextrestored', () => {
        document.documentElement.dataset.glLost = '0';
      });
    });
  };
  watch();
  new MutationObserver(watch).observe(document.documentElement, { childList: true, subtree: true });
}""",
)
private external fun watchContextLoss()

@JsFun("(value) => { document.documentElement.dataset.diamondCheck = value }")
private external fun markDiamondCheck(value: String)

/** The diamond card on its page. It stands still while it is off the screen or the browser asks for less motion. */
@Composable
fun BrowserDiamondPicture(
    card: Card,
    index: CardIndex,
    shown: Boolean,
    diamonds: BrowserDiamonds,
    onClick: () -> Unit,
) {
    val window = LocalWindowInfo.current.containerSize
    var onScreen by remember { mutableStateOf(true) }
    val show = rememberDiamond(card, index, diamonds) { shown && onScreen }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 8.dp, bottom = 6.dp)
                .fillMaxHeight()
                .aspectRatio(CardBox.RATIO, matchHeightConstraintsFirst = true)
                .onGloballyPositioned { place ->
                    onScreen = place.boundsInWindow().overlaps(Rect(0f, 0f, window.width.toFloat(), window.height.toFloat()))
                    show.size(place.size)
                }
                .clip(RoundedCornerShape(24.dp))
                .clickable(onClickLabel = stringResource(Res.string.view_card), onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            DiamondBody(card, show)
        }
    }
}

/** The same card on its own, still at the moment the page had reached. */
@Composable
fun BrowserDiamondFull(
    card: Card,
    index: CardIndex,
    diamonds: BrowserDiamonds,
    onBack: () -> Unit,
) {
    val show = rememberDiamond(card, index, diamonds) { true }
    val window = LocalWindowInfo.current.containerSize
    SideEffect {
        // As large as the window lets it be, but always in the shape of a card.
        val high = min(window.height.toFloat(), window.width / CardBox.RATIO).coerceIn(2f, 1400f)
        show.size(IntSize((high * CardBox.RATIO).roundToInt(), high.roundToInt()))
    }
    FullScreenArt(
        onBack,
        overlay = {
            if (show.picture == null) DiamondStatus(show.failed, show.retry)
        },
    ) { zoomable, reportSize ->
        val picture = show.picture
        if (picture != null) {
            SideEffect {
                reportSize(picture.intrinsicSize)
            }
            Image(
                picture,
                card.name,
                zoomable.semantics(mergeDescendants = true) { testTag = "moving art" },
                contentScale = ContentScale.Fit,
            )
        }
    }
}

/** Walks every diamond card and prints which ones failed. The screenshot job opens this on its own. */
@Composable
fun DiamondCheckScreen(
    index: CardIndex,
    diamonds: BrowserDiamonds,
) {
    var text by remember { mutableStateOf("Checking every diamond card") }
    LaunchedEffect(index.built) {
        markDiamondCheck("running")
        var starts = 0
        while (starts < 10) {
            try {
                diamonds.checkAll(index)
                break
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                starts++
                if (starts >= 10 || e.message?.contains("WebGL isn't ready") != true) {
                    println("DIAMOND-FAIL check: ${e.message}")
                    break
                }
                delay(300)
            }
        }
        text = "Diamond cards checked"
        markDiamondCheck("done")
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
        Text(text, Modifier.testTag("diamond check"))
    }
}

private class DiamondShow(
    /** Null as long as there is nothing to see. */
    val picture: Painter?,
    val failed: Boolean,
    val retry: () -> Unit,
    val size: (IntSize) -> Unit,
)

@Composable
private fun rememberDiamond(
    card: Card,
    index: CardIndex,
    diamonds: BrowserDiamonds,
    visible: () -> Boolean,
): DiamondShow {
    var isThere by remember(card.id) { mutableStateOf(false) }
    var failed by remember(card.id) { mutableStateOf(false) }
    var tries by remember(card.id) { mutableIntStateOf(0) }
    val size = remember(card.id) { mutableStateOf(IntSize(720, 1008)) }
    val canvas = rememberWebGLRenderTarget(size.value)
    val allow = remember(card.id) { mutableStateOf(true) }
    SideEffect {
        watchContextLoss()
        allow.value = visible()
    }
    LaunchedEffect(card.id, index.built, tries) {
        failed = false
        isThere = false
        val scene =
            try {
                diamonds.load(card, index)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                println("Diamond ${card.id}: ${e.message}")
                failed = true
                return@LaunchedEffect
            }
        if (canvas != null) play(scene, canvas, allow) { isThere = true }
        if (isActive) {
            isThere = false
            failed = true
        }
    }
    return DiamondShow(canvas?.painter?.takeIf { isThere }, failed, { tries++ }) { if (it.width > 1 && it.height > 1) size.value = it }
}

private suspend fun play(
    scene: BrowserDiamondScene,
    canvas: WebGLRenderTarget,
    allow: MutableState<Boolean>,
    onPicture: () -> Unit,
) {
    val stage = WebDiamondStage(scene)
    try {
        var starts = 0
        while (currentCoroutineContext()[Job]?.isActive != false && starts < MOST_STARTS) {
            try {
                while (currentCoroutineContext()[Job]?.isActive != false) {
                    if (contextWasLost()) {
                        stage.drop()
                        delay(300)
                        error("The graphics context was lost")
                    }
                    val see = allow.value && !pageHidden()
                    if (!see) {
                        delay(200)
                        continue
                    }
                    val clock = currentCoroutineContext()[MotionDurationScale]
                    val still = clock?.scaleFactor == 0f || prefersReducedMotion()
                    if (!still) withFrameNanos(scene.clock::goTo)
                    stage.draw(canvas, scene.clock.moment, scene.clock.seconds)
                    onPicture()
                    clearContextLost()
                    if (still) delay(200)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                starts++
                stage.drop()
                println("Diamond stopped: ${e.message}")
            }
        }
    } finally {
        stage.close()
    }
}

@Composable
private fun DiamondBody(
    card: Card,
    show: DiamondShow,
) {
    val picture = show.picture
    if (picture != null) {
        Image(
            picture,
            card.name,
            Modifier.semantics(mergeDescendants = true) { testTag = "moving art" }.fillMaxSize(),
            contentScale = ContentScale.Fit,
        )
    } else {
        DiamondStatus(show.failed, show.retry)
    }
}

@Composable
private fun DiamondStatus(
    failed: Boolean,
    retry: () -> Unit,
) {
    if (!failed) {
        Box(
            Modifier.testTag("loading art").size(56.dp).background(Color.Black.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(Modifier.size(32.dp), color = Color.White)
        }
    } else {
        Surface(retry, shape = CircleShape, color = extraColors.card) {
            Row(
                Modifier.heightIn(min = 48.dp).padding(start = 16.dp, end = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(Res.drawable.ic_retry), null)
                Text(stringResource(Res.string.couldnt_load))
            }
        }
    }
}
