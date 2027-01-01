package io.github.ih8legal.hearthsounds.audio

import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.CardSound
import kotlinx.coroutines.flow.StateFlow

interface SoundClip {
    val peaks: FloatArray
    val durationMs: Long
}
data class PlaybackState(val key: String, val progress: Float, val playing: Boolean)
interface SoundRepository {
    suspend fun load(sound: CardSound, index: CardIndex): Result<SoundClip>
}
interface SoundPlayback {
    val playback: StateFlow<PlaybackState?>
    val waiting: StateFlow<String?>
    suspend fun prepare(key: String, sound: SoundClip)
    fun want(key: String)
    fun forget(key: String)

    /** @param from how many seconds of it are left out if it only starts now */
    fun toggle(key: String, sound: SoundClip, from: Double = 0.0): Boolean
    fun stop()

    /** How fast the sound that is playing goes on, and what starts after it. 1 is as it is. [stop] forgets this. */
    fun speed(times: Float)

    /** Browsers only play after a click. The website calls this from that click. The phone does nothing. */
    fun unlock() {}
}
