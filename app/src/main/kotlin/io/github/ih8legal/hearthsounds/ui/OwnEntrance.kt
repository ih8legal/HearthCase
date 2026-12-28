package io.github.ih8legal.hearthsounds.ui

import android.view.Surface
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.AndroidEmbeddedExternalSurface
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize
import io.github.ih8legal.hearthsounds.App
import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.cards.CardBox
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.entrances.Camera
import io.github.ih8legal.hearthsounds.entrances.EntranceScene
import io.github.ih8legal.hearthsounds.entrances.EntranceStage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import kotlin.math.min

/**
 * How one of the best minions comes into play, or a hero that replaces another one. Its page opens for this: first it looks
 * like on the game's board, and then the card takes the minion's place.
 */
@Stable
class OwnEntrance : OwnWay {
    /** What it takes to play it, once that is loaded. */
    var scene by mutableStateOf<EntranceScene?>(null)

    /** Whether it can start right away. */
    override var isReady by mutableStateOf(false)

    /** How many seconds of it are over. */
    var moment by mutableDoubleStateOf(0.0)
        private set

    /** When the card starts to take the minion's place. */
    private var ends by mutableDoubleStateOf(Double.MAX_VALUE)

    /** How far that is, from 0 to 1. */
    override val change: Float get() = ((moment - ends) / CHANGES).coerceIn(0.0, 1.0).toFloat()

    /** @param isOver after how many seconds the card takes the minion's place, if nobody has seen enough before that */
    fun start(isOver: Double) {
        moment = 0.0
        ends = min(ends, isOver)
    }

    /** Goes on after some seconds. When the phone was busy for a while, it comes a bit later, but nothing is left out. */
    fun goOn(seconds: Double) {
        moment += min(seconds, LONGEST)
    }

    /** Somebody has seen enough of it, maybe even before it has started. */
    override fun skip() {
        if (moment < ends) ends = moment
    }

    override val changes: Float get() = CHANGES.toFloat()

    override val patience: Float get() = Companion.patience

    /** What the board around it is multiplied with. */
    val shade: Color
        get() {
            val (red, green, blue) = scene?.entrance?.shade?.at(moment) ?: return Color.White
            fun Float.share() = coerceIn(0f, 1f)
            return lerp(Color(red.share(), green.share(), blue.share()), Color.White, change)
        }

    /** How far everything is pushed about at most, in the game's unit. */
    val quake: Float get() = (scene?.entrance?.shake?.at(moment)?.first() ?: 0f) * (1 - change)

    companion object {
        /** For how many seconds a card waits at most until this is loaded. An emulator needs much longer than a phone. */
        @VisibleForTesting
        var patience = 8f

        /** So many seconds pass until the card is there. */
        const val CHANGES = 0.6

        /** For how many seconds one picture counts at most. */
        const val LONGEST = 0.1
    }
}

/** Loads what the entrance needs. Without that, the card just stays on its page. */
suspend fun App.prepareEntrance(
    arrival: Arrival,
    index: CardIndex,
) {
    val own = arrival.own as? OwnEntrance ?: return
    val scene =
        try {
            entrances.load(arrival.card, index)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    if (scene != null) own.scene = scene else arrival.own = null
}

/** As sharp as this is enough, in pixels. Everything in there moves. */
private const val WIDEST = 1080

/** How far the page moves for each of the game's units, and at most, in dp. */
private const val SHAKES = 45f
private const val MOST_SHAKE = 14f

/**
 * Plays the entrance over the board. What isn't a part of it can be seen through.
 *
 * @param modifier has to make it as large as the board
 */
@Composable
fun EntranceOnBoard(
    arrival: Arrival,
    modifier: Modifier,
) {
    val own = arrival.own as? OwnEntrance ?: return
    val scene = own.scene ?: return
    var place by remember { mutableStateOf(Rect.Zero) }
    AndroidEmbeddedExternalSurface(
        modifier
            .onGloballyPositioned { if (!arrival.hasLanded) place = it.place() ?: Rect.Zero }
            .pointerInput(own) { detectTapGestures { arrival.skip() } }
            .graphicsLayer { alpha = tokenShows(own.change) },
        isOpaque = false,
        surfaceSize = place.sharpEnough(),
    ) {
        onSurface { surface, width, height ->
            var size by mutableStateOf(IntSize(width, height))
            surface.onChanged { nowWide, nowHigh -> size = IntSize(nowWide, nowHigh) }
            try {
                play(arrival, own, scene, surface, { size }) { place to (arrival.to ?: place) }
            } catch (_: IllegalStateException) {
                currentCoroutineContext().ensureActive() // Without its part of the screen it is no wonder.
            } finally {
                // Whatever happened, the card has to be there in the end.
                if (arrival.own === own) arrival.own = null
            }
        }
    }
}

private fun Rect.sharpEnough(): IntSize {
    if (isEmpty || width <= WIDEST) return IntSize.Zero // as large as it is
    return IntSize(WIDEST, (height * WIDEST / width).toInt())
}

/**
 * Where to paint an entrance, so that what lands there is as large as the card.
 *
 * @param window the part of the screen that shows it
 * @param card where the card is on the screen
 */
private class Stand(
    private val scene: EntranceScene,
    private val window: Rect,
    card: Rect,
) {
    private val unit = card.width / CardBox.CARD.width

    /** The middle of the card, from the lower left corner of the window. */
    private val middle = (card.topLeft + middleOfCard(card.size)).let { Offset(it.x - window.left, window.bottom - it.y) }

    private val size = scene.look.at(0f).size
    private val camera: Camera

    init {
        val up = middle.y + BoardLook.MIDDLE * unit
        val rest = window.width / unit * scene.look.inScenes / size
        camera = Camera(scene.entrance, scene.look, rest, tall = 2 * min(up, window.height - up) / window.width)
    }

    fun isFor(
        window: Rect,
        card: Rect,
    ) = window == this.window && card.width / CardBox.CARD.width == unit

    /** Gives where it lands, both from 0 to 1, and how many units fit next to each other. */
    fun at(
        moment: Double,
        change: Float,
    ): Pair<Pair<Float, Float>, Float> {
        val sight = camera.at(moment)
        // While it turns into the card, both have to be in the same place.
        val spot = scene.look.at(moves(change))
        val wide = sight.wide * size / spot.size
        val right = (middle.x + spot.right * unit) / window.width - sight.right / wide
        val up = (middle.y + spot.up * unit - sight.up / wide * window.width) / window.height
        return (right to up) to wide
    }
}

/**
 * Gets everything ready, waits until the card has burnt away, and then plays its entrance.
 *
 * @param size how many pixels it has now
 * @param places which part of the screen that is, and where the card is
 */
private suspend fun play(
    arrival: Arrival,
    own: OwnEntrance,
    scene: EntranceScene,
    surface: Surface,
    size: () -> IntSize,
    places: () -> Pair<Rect, Rect>,
) {
    // Everything that has to do with OpenGL happens on a thread of its own.
    Executors.newSingleThreadExecutor { Thread(it, "entrance") }.asCoroutineDispatcher().use { thread ->
        var stage: EntranceStage? = null
        try {
            withContext(thread) { stage = EntranceStage(surface, scene) }
            own.isReady = true
            snapshotFlow { arrival.hasLanded }.first { it }
            if (arrival.own !== own) return@use // It took too long, so the card has just stayed.
            own.start(scene.entrance.isOver.toDouble())
            var last = withFrameNanos { it }
            var stand: Stand? = null
            while (own.change < 1) {
                val (window, card) = places()
                if (stand?.isFor(window, card) != true) stand = Stand(scene, window, card)
                val moment = own.moment
                val (middle, wide) = stand.at(moment, own.change)
                val (width, height) = size()
                withContext(thread) { checkNotNull(stage).draw(width, height, middle, wide, moment) }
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

/** The game makes its board darker for some entrances, or gives it another color. */
fun Modifier.shadedBy(arrival: Arrival?): Modifier =
    if (arrival?.own == null) {
        this
    } else {
        drawWithContent {
            drawContent()
            val shade = (arrival.own as? OwnEntrance)?.takeIf { arrival.hasLanded }?.shade ?: Color.White
            if (shade != Color.White) drawRect(shade, blendMode = BlendMode.Modulate)
        }
    }
