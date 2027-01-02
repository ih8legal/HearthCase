package io.github.ih8legal.hearthsounds.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What is playing or paused. [progress] runs from 0 to 1. */
data class Playback(
    val key: String,
    val progress: Float,
    val playing: Boolean,
)

/** Plays one sound at a time. Call it from the main thread. */
class SoundPlayer(
    context: Context,
    private val scope: CoroutineScope,
) {
    private val attributes =
        AudioAttributes
            .Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    private val audio = context.getSystemService(AudioManager::class.java)
    private val focus =
        AudioFocusRequest
            .Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { change ->
                if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) pause()
            }
            .build()

    private val state = MutableStateFlow<Playback?>(null)
    val playback: StateFlow<Playback?> = state.asStateFlow()

    private val waitingState = MutableStateFlow<String?>(null)

    /** The sound the person last asked for, if it is still loading. Asking for another one replaces it. */
    val waiting: StateFlow<String?> = waitingState.asStateFlow()

    private var player: MediaPlayer? = null
    private var ticker: Job? = null
    private var times = 1f

    /** A sound that can start at once, with its key. */
    private var ready: Pair<String, MediaPlayer>? = null

    /** Gets a sound ready, so that nobody has to wait when it starts. There is only one at a time. */
    suspend fun prepare(
        key: String,
        sound: LoadedSound,
    ) {
        var opened: MediaPlayer? = null
        try {
            withContext(NonCancellable + Dispatchers.IO) { opened = open(sound) }
            val player = opened ?: return
            letGo()
            ready = key to player
            opened = null
        } finally {
            // Whoever asked for it may be gone by now. Then nobody else has the player, and it has to be let go here.
            opened?.release()
        }
    }

    private fun letGo() {
        ready?.second?.release()
        ready = null
    }

    /** Remembers that this sound should play once it has loaded. */
    fun want(key: String) {
        waitingState.value = key
    }

    /** Drops the request for this sound, if it is the one being waited for. */
    fun forget(key: String) {
        waitingState.compareAndSet(key, null)
    }

    /**
     * Plays the sound, pauses it if it is playing, or carries on if it is paused.
     *
     * @param from how many seconds of it are left out if it only starts now
     * @return false if the sound can't be played. Mostly its file is gone, because Android or
     * [SoundStore] cleared it to free space, and loading the sound again makes a new one.
     */
    fun toggle(
        key: String,
        sound: LoadedSound,
        from: Double = 0.0,
    ): Boolean {
        waitingState.value = null
        val current = state.value
        when {
            current?.key != key -> return start(key, sound, from)
            current.playing -> pause()
            else -> resume()
        }
        return true
    }

    /** How fast the sound that is playing goes on, and what starts after it, until [stop]. */
    fun speed(times: Float) {
        this.times = times
        // Setting this would also start a sound that is paused.
        player?.takeIf { it.isPlaying }?.let(::setSpeed)
    }

    private fun setSpeed(player: MediaPlayer) {
        try {
            val now = player.playbackParams
            if (now.speed != times) player.playbackParams = now.setSpeed(times)
        } catch (_: Exception) {
            // It just plays as usual.
        }
    }

    /** Stops, and drops any request for a sound that is still loading. */
    fun stop() {
        waitingState.value = null
        times = 1f
        letGo()
        end()
    }

    private fun end() {
        ticker?.cancel()
        player?.release()
        player = null
        state.value = null
        audio.abandonAudioFocusRequest(focus)
    }

    private fun start(
        key: String,
        sound: LoadedSound,
        from: Double,
    ): Boolean {
        end()
        val prepared = ready?.takeIf { it.first == key }?.second
        if (prepared != null) ready = null
        val opened = prepared ?: open(sound) ?: return false
        player = opened
        if (from > AT_ONCE) opened.seekTo((from * 1000).toLong(), MediaPlayer.SEEK_CLOSEST)
        state.value = Playback(key, 0f, playing = false)
        resume()
        return true
    }

    /** @return null if the file is gone, or if Android's player is in trouble. It has many ways to say that. */
    private fun open(sound: LoadedSound): MediaPlayer? {
        val opened = MediaPlayer()
        try {
            opened.setAudioAttributes(attributes)
            opened.setDataSource(sound.wav.path)
            opened.setOnCompletionListener { end() }
            opened.setOnErrorListener { broken, _, _ ->
                if (broken === ready?.second) letGo() else end()
                true
            }
            opened.prepare()
        } catch (_: Exception) {
            opened.release()
            return null
        }
        return opened
    }

    /** Stays paused if Android says no, for example during a call. */
    private fun resume() {
        val player = player ?: return
        if (audio.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return
        player.start()
        setSpeed(player)
        state.value = state.value?.copy(playing = true)
        ticker?.cancel()
        ticker =
            scope.launch {
                while (isActive && player.isPlaying) {
                    val progress = player.currentPosition.toFloat() / player.duration.coerceAtLeast(1)
                    state.value = state.value?.copy(progress = progress.coerceIn(0f, 1f))
                    delay(TICK_MS)
                }
            }
    }

    private fun pause() {
        ticker?.cancel()
        player?.takeIf { it.isPlaying }?.pause()
        state.value = state.value?.copy(playing = false)
    }

    private companion object {
        const val TICK_MS = 33L

        /** Nobody hears that a sound is so many seconds late. */
        const val AT_ONCE = 0.05
    }
}
