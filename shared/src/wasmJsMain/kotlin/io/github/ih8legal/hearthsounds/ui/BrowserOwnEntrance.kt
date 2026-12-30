package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.entrances.BrowserEntrances
import io.github.ih8legal.hearthsounds.entrances.WebEntranceScene
import io.github.ih8legal.hearthsounds.entrances.WebEntranceStage
import io.github.ih8legal.hearthsounds.entrances.markEntrance
import io.github.ih8legal.hearthsounds.entrances.markEntranceCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlin.math.min
import kotlin.math.roundToInt

/** As sharp as this is enough, in pixels. The phone uses 1080. Reading that back each picture is too much here. */
private const val WIDEST = 840

private const val SHAKES = 45f
private const val MOST_SHAKE = 14f

/**
 * Plays the entrance over the board. What isn't a part of it can be seen through.
 *
 * @param modifier has to make it as large as the board
 */
@Composable
fun BrowserEntranceOnBoard(
    arrival: Arrival,
    index: CardIndex,
    entrances: BrowserEntrances,
    modifier: Modifier,
) {
    val own = arrival.own as? OwnEntrance ?: return
    var place by remember(own) { mutableStateOf(Rect.Zero) }
    var image by remember(own) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(own) {
        val scene =
            try {
                entrances.load(arrival.card, index)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        if (scene == null || arrival.own !== own) {
            if (arrival.own === own) arrival.own = null
            return@LaunchedEffect
        }
        own.played = scene
        play(arrival, own, scene, { place }) { image = it }
    }
    Box(
        modifier
            .onGloballyPositioned { if (!arrival.hasLanded) place = it.place() ?: Rect.Zero }
            .pointerInput(own) { detectTapGestures { arrival.skip() } }
            .graphicsLayer { alpha = tokenShows(own.change) },
    ) {
        val shown = image
        if (shown != null) Image(shown, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
    }
}

private suspend fun play(
    arrival: Arrival,
    own: OwnEntrance,
    scene: WebEntranceScene,
    place: () -> Rect,
    show: (ImageBitmap?) -> Unit,
) {
    var stage: WebEntranceStage? = null
    try {
        markEntrance("loading")
        stage = openStage(scene)
        own.isReady = true
        snapshotFlow { arrival.hasLanded }.first { it }
        if (arrival.own !== own) return
        own.start(scene.entrance.isOver.toDouble())
        markEntrance("playing")
        var last = withFrameNanos { it }
        var stand: EntranceStand? = null
        while (own.change < 1) {
            val window = place()
            val card = arrival.to ?: window
            if (!window.isEmpty && !card.isEmpty) {
                if (stand?.isFor(window, card) != true) stand = EntranceStand(scene, window, card)
                val moment = own.moment
                val shot = checkNotNull(stand).at(moment, own.change)
                own.view = shot.view
                val size = window.sharpEnough()
                show(checkNotNull(stage).image(size.width, size.height, shot.middle, shot.wide, moment))
            }
            withFrameNanos {
                // Reading the picture back makes a frame longer than on the phone. The shared clock
                // only moves 0.1s per call, so a large page would play in slow motion and still be
                // going when the screenshot has waited long enough. Catch up to the time that passed.
                var left = (it - last) / 1e9
                last = it
                while (left > 0.0 && own.change < 1f) {
                    val step = min(left, OwnEntrance.LONGEST)
                    own.goOn(step)
                    left -= step
                }
            }
            arrival.pushAbout(min(own.quake * SHAKES, MOST_SHAKE))
        }
        markEntrance("done")
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        currentCoroutineContext().ensureActive()
    } finally {
        arrival.pushAbout(0f)
        stage?.close()
        show(null)
        if (arrival.own === own) arrival.own = null
        markEntrance("")
    }
}

/** The first picture can be asked before the page's context exists. Try again, the same as a diamond card. */
private suspend fun openStage(scene: WebEntranceScene): WebEntranceStage {
    var last: Exception? = null
    repeat(10) {
        try {
            return WebEntranceStage(scene)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            last = e
            if (e.message != "WebGL isn't ready") throw e
            withFrameNanos { }
        }
    }
    throw last ?: IllegalStateException("WebGL isn't ready")
}

private fun Rect.sharpEnough(): IntSize {
    val wide = width.roundToInt().coerceAtLeast(2)
    val high = height.roundToInt().coerceAtLeast(2)
    if (wide <= WIDEST) return IntSize(wide, high)
    return IntSize(WIDEST, (high.toFloat() * WIDEST / wide).roundToInt().coerceAtLeast(2))
}

/** Tries every entrance and says when that is over. The page has to stay open until then. */
@Composable
fun EntranceCheckScreen(
    index: CardIndex,
    entrances: BrowserEntrances,
) {
    LaunchedEffect(index) {
        try {
            entrances.checkAll(index)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            println("ENTRANCE-FAIL check: ${e.message}")
            markEntranceCheck("done")
        }
    }
    Box(Modifier.fillMaxSize())
}
