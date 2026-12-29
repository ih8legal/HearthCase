package io.github.ih8legal.hearthsounds.audio

import android.media.AudioAttributes
import android.media.SoundPool
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.CardSound
import io.github.ih8legal.hearthsounds.landing.Landing
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random

/** Plays what the game plays when a minion lands. This can go together with anything that [SoundPlayer] plays. */
class Thuds(
    private val sounds: SoundStore,
) : LandingSounds {
    private val pool =
        SoundPool
            .Builder()
            .setMaxStreams(2)
            .setAudioAttributes(
                AudioAttributes
                    .Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            ).build()

    /** The pool's number for each file. */
    private val numbers = HashMap<String, Int>()

    /** Those that it is still reading. */
    private val reading = HashMap<Int, CompletableDeferred<Unit>>()

    init {
        // It only says later whether it could read a file. If it couldn't, the next time may be better.
        pool.setOnLoadCompleteListener { pool, number, status ->
            if (status != 0 && numbers.values.remove(number)) pool.unload(number)
            reading.remove(number)?.complete(Unit)
        }
    }

    /** Loads a thud, so that it can be there right in time. */
    override suspend fun prepare(
        landing: Landing,
        index: CardIndex,
    ) {
        val file = file(landing, index) ?: return
        if (file in numbers) return waitFor(file)
        val sound = sounds.load(CardSound(0, "", listOf(file)), index).getOrNull() ?: return
        if (file in numbers) return waitFor(file) // Someone else was faster.
        val number = pool.load(sound.wav.path, 1)
        if (number == 0) return
        numbers[file] = number
        reading[number] = CompletableDeferred()
        waitFor(file)
    }

    /** Until the pool can play a file. That takes a few milliseconds, so if it takes longer, something went wrong. */
    private suspend fun waitFor(file: String) {
        withTimeoutOrNull(READING_MS) { numbers[file]?.let(reading::get)?.await() }
    }

    /** @return false if the thud isn't there yet. Then nothing can be heard. */
    override fun play(
        landing: Landing,
        index: CardIndex,
    ): Boolean {
        val number = numbers[file(landing, index)] ?: return false
        val volume = if (landing == Landing.LIGHT) 0.75f else 1f
        return pool.play(number, volume, volume, 1, 0, LOWEST + Random.nextFloat() * (HIGHEST - LOWEST)) != 0
    }

    private fun file(
        landing: Landing,
        index: CardIndex,
    ): String? = index.landings.getOrNull(landing.ordinal)?.ifEmpty { null }

    private companion object {
        // The game changes the pitch a little each time.
        const val LOWEST = 0.9f
        const val HIGHEST = 1.1f
        const val READING_MS = 500L
    }
}
