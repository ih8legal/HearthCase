@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.ih8legal.hearthsounds.audio

import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.CardSound
import io.github.ih8legal.hearthsounds.landing.Landing
import kotlin.js.JsAny
import kotlin.random.Random

@JsFun(
    """(context, buffer, volume, rate) => {
        const source = context.createBufferSource();
        const gain = context.createGain();
        source.buffer = buffer;
        source.playbackRate.value = rate;
        gain.gain.value = volume;
        source.connect(gain);
        gain.connect(context.destination);
        source.start();
    }""",
)
private external fun playThud(context: JsAny, buffer: JsAny, volume: Double, rate: Double)

/** The website's thud. It uses the page's one audio context, with its own source, so it can be heard with the entrance. */
class BrowserThuds(
    private val sounds: SoundRepository,
) : LandingSounds {
    private val buffers = HashMap<String, JsAny>()

    override suspend fun prepare(
        landing: Landing,
        index: CardIndex,
    ) {
        val file = file(landing, index) ?: return
        if (file in buffers) return
        val loaded = sounds.load(CardSound(0, "", listOf(file)), index).getOrNull() as? BrowserLoadedSound ?: return
        buffers[file] = loaded.audioBuffer
    }

    override fun play(
        landing: Landing,
        index: CardIndex,
    ): Boolean {
        val buffer = buffers[file(landing, index)] ?: return false
        val volume = if (landing == Landing.LIGHT) 0.75 else 1.0
        val rate = (LOWEST + Random.nextFloat() * (HIGHEST - LOWEST)).toDouble()
        return try {
            playThud(WebAudio.get(), buffer, volume, rate)
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun file(
        landing: Landing,
        index: CardIndex,
    ): String? = index.landings.getOrNull(landing.ordinal)?.ifEmpty { null }

    private companion object {
        const val LOWEST = 0.9f
        const val HIGHEST = 1.1f
    }
}
