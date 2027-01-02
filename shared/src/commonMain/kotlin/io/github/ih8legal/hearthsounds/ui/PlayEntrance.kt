package io.github.ih8legal.hearthsounds.ui

import androidx.compose.runtime.snapshotFlow
import io.github.ih8legal.hearthsounds.audio.LandingSounds
import io.github.ih8legal.hearthsounds.audio.SoundPlayback
import io.github.ih8legal.hearthsounds.audio.SoundRepository
import io.github.ih8legal.hearthsounds.cards.isBoss
import io.github.ih8legal.hearthsounds.cards.isSkin
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.CardSound
import io.github.ih8legal.hearthsounds.landing.Landing
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** A sound that starts later than this after a landing seems to have nothing to do with it. */
private const val LATE_MS = 500L

/** An entrance of its own starts without its sound after so long. That joins in as soon as it is there. */
private const val OWN_MS = 700L

fun Card.keyOf(sound: CardSound) = "$id ${sound.group} ${sound.label} ${sound.files.joinToString()}"

/**
 * What is heard when someone opens its page: what it does when it is played, or how a hero without a card says hello. A few
 * bosses have music for that. All others say what they say when their fight starts.
 */
val Card.opener: CardSound?
    get() =
        when {
            isBoss -> entrance.takeIf { hasMusic } ?: sounds.find { it.label.startsWith("Start of the ") } ?: sounds.find { it.label == "Greetings" }
            isSkin -> sounds.find { it.label == "Greetings" }
            else -> entrance
        }

private val Card.hasMusic: Boolean get() = sounds.any { it.group == 0 && it.label.startsWith("Music") }

/** Whether there is anything to wait for before it can be put down. Every weapon makes a sound when it is taken out. */
val Card.hasOpener: Boolean get() = opener != null || type == "WEAPON"

/**
 * Plays what the game plays when a card comes into play, as soon as it does that. The card waits a bit for the sound. If it
 * comes into play in its own way, a sound that is too late goes on from where it would be by then. A hero without a card just
 * says hello. The thud goes with it, on its own.
 */
suspend fun playCardEntrance(
    arrival: Arrival,
    index: CardIndex,
    sounds: SoundRepository,
    player: SoundPlayback,
    thuds: LandingSounds,
) = coroutineScope {
    val sound = arrival.card.opener
    val key = sound?.let(arrival.card::keyOf)
    val thud = arrival.landing?.let { launch { thuds.prepare(it, index) } }
    val loading =
        async {
            if (sound == null || key == null) {
                null
            } else {
                sounds.load(sound, index).getOrNull()?.also { player.prepare(key, it) }
            }
        }
    launch {
        if (arrival.own == null) loading.join() else withTimeoutOrNull(OWN_MS) { loading.join() }
        // This is the only one that most weapons have. Without the thud, a landing would only be a bit too quiet.
        if (arrival.landing == Landing.SOFT) thud?.join()
        arrival.hasSound = true
    }
    snapshotFlow { arrival.hasLanded }.first { it }
    arrival.landing?.let { thuds.play(it, index) }
    if (key == null) return@coroutineScope
    val own = arrival.own as? OwnEntrance
    if (own != null) {
        // Its row must not start it, because only the entrance knows how much of it is over by then.
        val loaded = loading.await() ?: return@coroutineScope
        val isSilent = player.waiting.value == null && player.playback.value == null
        val isPlaying = arrival.own === own && own.change == 0f
        if (isSilent && isPlaying && own.moment * 1000 < loaded.durationMs) player.toggle(key, loaded, from = own.moment)
        return@coroutineScope
    }
    player.want(key)
    val loaded = if (arrival.needsSoundInTime) withTimeoutOrNull(LATE_MS) { loading.await() } else loading.await()
    when {
        player.waiting.value != key -> Unit // Its row was faster, or the person has picked another one.
        loaded == null -> player.forget(key)
        else -> player.toggle(key, loaded)
    }
}
