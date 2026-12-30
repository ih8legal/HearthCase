package io.github.ih8legal.hearthsounds.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import io.github.ih8legal.hearthsounds.entrances.PlayedEntrance
import kotlin.math.min

/**
 * How one of the best minions comes into play, or a hero that replaces another one. Its page opens for this: first it looks
 * like on the game's board, and then the card takes the minion's place. The phone and the website both use this. Only the
 * drawing is different.
 */
@Stable
class OwnEntrance : OwnWay {
    /** What was loaded for it. The pictures in there belong to one side. */
    var played by mutableStateOf<PlayedEntrance?>(null)

    /** Whether it can start right away. */
    override var isReady by mutableStateOf(false)

    override var isLoaded by mutableStateOf(false)

    /** How many seconds of it are over. */
    var moment by mutableDoubleStateOf(0.0)
        private set

    /** How the board is seen now. */
    var view by mutableStateOf(BoardView.REST)

    /** When the card starts to take the minion's place. */
    private var ends by mutableDoubleStateOf(Double.MAX_VALUE)

    /** How far that is, from 0 to 1. */
    override val change: Float get() = ((moment - ends) / CHANGES).coerceIn(0.0, 1.0).toFloat()

    /** @param isOver after how many seconds the card takes the minion's place, if nobody has seen enough before that */
    fun start(isOver: Double) {
        moment = 0.0
        ends = min(ends, isOver)
    }

    /** Goes on after some seconds. When the machine was busy for a while, it comes a bit later, but nothing is left out. */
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
            val (red, green, blue) = played?.entrance?.shade?.at(moment) ?: return Color.White
            fun Float.share() = coerceIn(0f, 1f)
            return lerp(Color(red.share(), green.share(), blue.share()), Color.White, change)
        }

    /** How far everything is pushed about at most, in the game's unit. */
    val quake: Float get() = (played?.entrance?.shake?.at(moment)?.first() ?: 0f) * (1 - change)

    companion object {
        /** For how many seconds a card waits at most until this is loaded. An emulator needs much longer than a phone. */
        var patience = 8f

        /** So many seconds pass until the card is there. */
        const val CHANGES = 0.9

        /** For how many seconds one picture counts at most. */
        const val LONGEST = 0.1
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
