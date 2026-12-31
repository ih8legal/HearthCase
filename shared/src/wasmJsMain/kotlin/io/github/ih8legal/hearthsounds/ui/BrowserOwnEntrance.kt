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
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.webgl.WebGLRenderTarget
import androidx.compose.ui.platform.webgl.rememberWebGLRenderTarget
import androidx.compose.ui.unit.Density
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

/** As sharp as this is enough, in pixels, like on the phone. */
private const val WIDEST = 1080

private const val SHAKES = 45f
private const val MOST_SHAKE = 14f

/**
 * Plays the entrance over the board. What isn't a part of it can be seen through.
 *
 * @param modifier has to make it as large as the board
 * @param around what there is around the board
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun BrowserEntranceOnBoard(
    arrival: Arrival,
    index: CardIndex,
    entrances: BrowserEntrances,
    modifier: Modifier,
    around: AroundBoard,
) {
    val own = arrival.own as? OwnEntrance ?: return
    var place by remember(own) { mutableStateOf(Rect.Zero) }
    var isPlaying by remember(own) { mutableStateOf(false) }
    var isLarger by remember(own) { mutableStateOf(false) }
    var size by remember(own) { mutableStateOf(IntSize(2, 2)) }
    val canvas = rememberWebGLRenderTarget(size)
    val density = LocalDensity.current
    LaunchedEffect(own) {
        val scene =
            try {
                entrances.load(arrival.card, index)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        if (scene == null || canvas == null || arrival.own !== own) {
            if (arrival.own === own) arrival.own = null
            return@LaunchedEffect
        }
        isLarger = around.isNeededFor(scene)
        own.played = scene
        play(arrival, own, scene, canvas, around, isLarger, density, { place }, onSize = { size = it }) { isPlaying = it }
    }
    Box(
        (if (isLarger) Modifier.reachingAround(around) else if (around.isRound) modifier.clip(boardShape) else modifier)
            .onGloballyPositioned { if (!arrival.hasLanded) place = it.place() ?: Rect.Zero }
            .graphicsLayer { alpha = tokenShows(own.change) },
    ) {
        if (isPlaying && canvas != null) Image(canvas.painter, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
    }
    // What is below the board can still be used meanwhile.
    Box(modifier.pointerInput(own) { detectTapGestures { arrival.skip() } })
}

@OptIn(ExperimentalComposeUiApi::class)
private suspend fun play(
    arrival: Arrival,
    own: OwnEntrance,
    scene: WebEntranceScene,
    canvas: WebGLRenderTarget,
    around: AroundBoard,
    isLarger: Boolean,
    density: Density,
    place: () -> Rect,
    onSize: (IntSize) -> Unit,
    onPlaying: (Boolean) -> Unit,
) {
    var stage: WebEntranceStage? = null
    try {
        markEntrance("loading")
        stage = openStage(scene)
        // The canvas gets its size with the next pictures of the page. That shouldn't cost any of the entrance's.
        onSize(snapshotFlow(place).first { !it.isEmpty }.sharpEnough())
        repeat(2) { withFrameNanos {} }
        own.isReady = true
        snapshotFlow { arrival.hasLanded }.first { it }
        if (arrival.own !== own) return
        own.start(scene.entrance.isOver.toDouble())
        markEntrance("playing")
        var last = withFrameNanos { it }
        val start = last
        var pictures = 0
        var stand: EntranceStand? = null
        while (own.change < 1) {
            val window = place()
            val card = arrival.to ?: window
            if (!window.isEmpty && !card.isEmpty) {
                val board = density.boardIn(window, around.takeIf { isLarger })
                if (stand?.isFor(window, board, card) != true) stand = EntranceStand(scene, window, board, card, around, density)
                val moment = own.moment
                val shot = stand.at(moment, own.change)
                own.view = shot.view
                onSize(window.sharpEnough())
                stage.draw(canvas, shot.middle, shot.wide, moment, shot.near, stand.frame(canvas.size.width, with(density) { BOARD_ROUND.toPx() }), shot.pose)
                onPlaying(true)
                pictures++
            }
            withFrameNanos {
                // The shared clock only moves 0.1s per call, so a slow computer would play in slow motion.
                // Catch up to the time that passed.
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
        println("ENTRANCE-SPEED ${pictures * 1_000_000_000L / (last - start).coerceAtLeast(1)} pictures a second of ${canvas.size}")
        markEntrance("done")
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        currentCoroutineContext().ensureActive()
    } finally {
        arrival.pushAbout(0f)
        stage?.close()
        onPlaying(false)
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
