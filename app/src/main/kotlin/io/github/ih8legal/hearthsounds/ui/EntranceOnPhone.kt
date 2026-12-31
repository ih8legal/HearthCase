package io.github.ih8legal.hearthsounds.ui

// This file is not named OwnEntrance.kt. Shared already has that name, and the phone would then keep only one of the two.

import android.view.Surface
import androidx.compose.foundation.AndroidEmbeddedExternalSurface
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import io.github.ih8legal.hearthsounds.App
import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.entrances.EntranceScene
import io.github.ih8legal.hearthsounds.entrances.EntranceStage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executors
import kotlin.math.min

/** Loads what the entrance needs. Without that, the card just stays on its page. */
suspend fun App.prepareEntrance(
    arrival: Arrival,
    index: CardIndex,
) {
    val own = arrival.own as? OwnEntrance ?: return
    val scene =
        coroutineScope {
            // For a new hero, the board is mostly seen from further away.
            val board = if (arrival.look == BoardLook.HERO) launch { runCatching { cards.wholeBoard(arrival.card.set, index) } } else null
            try {
                entrances.load(arrival.card, index).also { withTimeoutOrNull(BOARD_MS) { board?.join() } }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            } finally {
                board?.cancel()
            }
        }
    if (scene != null) own.played = scene else arrival.own = null
}

/** It waits so much longer for that at most. */
private const val BOARD_MS = 1_500L

/** As sharp as this is enough, in pixels. Everything in there moves. */
private const val WIDEST = 1080

/** How far the page moves for each of the game's units, and at most, in dp. */
private const val SHAKES = 45f
private const val MOST_SHAKE = 14f

/**
 * Plays the entrance over the board. What isn't a part of it can be seen through.
 *
 * @param modifier has to make it as large as the board
 * @param around what there is around the board
 */
@Composable
fun EntranceOnBoard(
    arrival: Arrival,
    modifier: Modifier,
    around: AroundBoard,
) {
    val own = arrival.own as? OwnEntrance ?: return
    val scene = own.played as? EntranceScene ?: return
    val isLarger = remember(scene, around) { around.isNeededFor(scene) }
    var place by remember { mutableStateOf(Rect.Zero) }
    val density = LocalDensity.current
    AndroidEmbeddedExternalSurface(
        (if (isLarger) Modifier.reachingAround(around) else if (around.isRound) modifier.clip(boardShape) else modifier)
            .letsTouchesThrough()
            .onGloballyPositioned { if (!arrival.hasLanded) place = it.place() ?: Rect.Zero }
            .graphicsLayer { alpha = tokenShows(own.change) }
            // Otherwise whoever listens to the screen can't find what is behind it, even where it is empty.
            .clearAndSetSemantics { hideFromAccessibility() },
        isOpaque = false,
        surfaceSize = place.sharpEnough(),
    ) {
        onSurface { surface, width, height ->
            var size by mutableStateOf(IntSize(width, height))
            surface.onChanged { nowWide, nowHigh -> size = IntSize(nowWide, nowHigh) }
            try {
                play(arrival, own, scene, surface, around, isLarger, density, { size }) { place to (arrival.to ?: place) }
            } catch (_: IllegalStateException) {
                currentCoroutineContext().ensureActive() // Without its part of the screen it is no wonder.
            } finally {
                // Whatever happened, the card has to be there in the end.
                if (arrival.own === own) arrival.own = null
            }
        }
    }
    // What is below the picture can still be touched meanwhile. That is higher up when the next view is smaller.
    Box(Modifier.fillMaxSize().pointerInput(own) { detectTapGestures { arrival.skip() } })
}

private fun Rect.sharpEnough(): IntSize {
    if (isEmpty || width <= WIDEST) return IntSize.Zero // as large as it is
    return IntSize(WIDEST, (height * WIDEST / width).toInt())
}

/**
 * Gets everything ready, waits until the card has burnt away, and then plays its entrance.
 *
 * @param around what there is around the board
 * @param isLarger if the surface also covers some of that
 * @param size how many pixels it has now
 * @param places which part of the screen that is, and where the card is
 */
private suspend fun play(
    arrival: Arrival,
    own: OwnEntrance,
    scene: EntranceScene,
    surface: Surface,
    around: AroundBoard,
    isLarger: Boolean,
    density: Density,
    size: () -> IntSize,
    places: () -> Pair<Rect, Rect>,
) {
    // The card can burn while the rest is made ready. Everything that has to do with OpenGL happens on a thread of its own.
    own.isLoaded = true
    Executors.newSingleThreadExecutor { Thread(it, "entrance") }.asCoroutineDispatcher().use { thread ->
        var stage: EntranceStage? = null
        try {
            withContext(thread) { stage = EntranceStage(surface, scene) }
            own.isReady = true
            snapshotFlow { arrival.hasLanded }.first { it }
            if (arrival.own !== own) return@use // It took too long, so the card has just stayed.
            own.start(scene.entrance.isOver.toDouble())
            var last = withFrameNanos { it }
            var stand: EntranceStand? = null
            while (own.change < 1) {
                val (window, card) = places()
                val board = density.boardIn(window, around.takeIf { isLarger })
                if (stand?.isFor(window, board, card) != true) stand = EntranceStand(scene, window, board, card, around, density)
                val moment = own.moment
                val shot = stand.at(moment, own.change)
                own.view = shot.view
                val (width, height) = size()
                val frame = stand.frame(width, with(density) { BOARD_ROUND.toPx() })
                withContext(thread) { checkNotNull(stage).draw(width, height, shot.middle, shot.wide, moment, shot.near, frame, shot.pose) }
                withFrameNanos {
                    own.goOn((it - last) / 1e9)
                    last = it
                }
                arrival.pushAbout(min(own.quake * SHAKES, MOST_SHAKE))
            }
        } finally {
            arrival.pushAbout(0f)
            withContext(NonCancellable + thread) { stage?.close() }
        }
    }
}
