package io.github.ih8legal.hearthsounds.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ih8legal.hearthsounds.audio.SoundClip
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.CardSound
import io.github.ih8legal.hearthsounds.platform.LocalHearthsounds
import io.github.ih8legal.hearthsounds.resources.Res
import io.github.ih8legal.hearthsounds.resources.pause_sound
import io.github.ih8legal.hearthsounds.resources.play_sound
import org.jetbrains.compose.resources.stringResource

/**
 * A sound that plays when it is tapped, on a card's page or on a board.
 *
 * @property clip the sound itself, once it is here
 * @property isAwaited if somebody tapped it before it was here, and hasn't picked another one since
 * @property progress how much has played, or null if this isn't the current sound
 * @property label what a tap does now
 */
internal class SoundTap(
    val clip: SoundClip?,
    val failed: Boolean,
    val isAwaited: Boolean,
    val playing: Boolean,
    val progress: Float?,
    val label: String,
    val press: () -> Unit,
)

private sealed interface TapState {
    data object Loading : TapState

    data object Failed : TapState

    class Ready(
        val sound: SoundClip,
    ) : TapState
}

/**
 * Loads the sound right away, so that a tap plays it at once. The waveform is drawn from the real audio, too.
 *
 * @param early if it should. Otherwise the sound waits for the first tap.
 */
@Composable
internal fun rememberSoundTap(
    key: String,
    sound: CardSound,
    index: CardIndex,
    early: Boolean = true,
): SoundTap {
    val platform = LocalHearthsounds.current
    val player = platform.soundPlayback
    var state by remember(key) { mutableStateOf<TapState>(TapState.Loading) }
    var attempt by remember(key) { mutableIntStateOf(0) }
    val waiting by player.waiting.collectAsStateWithLifecycle()
    DisposableEffect(key) { onDispose { player.forget(key) } }
    LaunchedEffect(key, attempt) {
        if (!early && attempt == 0) return@LaunchedEffect
        state = TapState.Loading
        platform.soundRepository.load(sound, index).fold(
            onSuccess = {
                val plays = player.waiting.value != key || player.toggle(key, it)
                state = if (plays) TapState.Ready(it) else TapState.Failed
            },
            onFailure = {
                state = TapState.Failed
                player.forget(key)
            },
        )
    }
    val playback by player.playback.collectAsStateWithLifecycle()
    val current = playback?.takeIf { it.key == key }
    val playing = current?.playing == true

    fun loadAndPlay() {
        player.want(key)
        attempt++
    }

    fun press() {
        player.unlock() // Browsers only allow it during the tap, and loading can take longer.
        when (val now = state) {
            is TapState.Ready -> if (!player.toggle(key, now.sound)) loadAndPlay()
            TapState.Loading -> if (early || attempt > 0) player.want(key) else loadAndPlay()
            TapState.Failed -> loadAndPlay()
        }
    }
    return SoundTap(
        clip = (state as? TapState.Ready)?.sound,
        failed = state is TapState.Failed,
        isAwaited = state is TapState.Loading && waiting == key,
        playing = playing,
        progress = current?.progress,
        label = stringResource(if (playing) Res.string.pause_sound else Res.string.play_sound, sound.label),
        press = ::press,
    )
}
