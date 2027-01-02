package io.github.ih8legal.hearthsounds.ui

import io.github.ih8legal.hearthsounds.resources.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ih8legal.hearthsounds.audio.SoundClip
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.CardSound

/**
 * One sound of a card.
 *
 * @param words what is said in it, if that is known
 * @param onHold what comes up when somebody holds it, or null if there is nothing to check
 */
@Composable
fun SoundRow(
    key: String,
    sound: CardSound,
    index: CardIndex,
    words: String?,
    small: Boolean,
    shape: Shape,
    loved: Boolean,
    onLove: () -> Unit,
    onShare: (SoundClip) -> Unit,
    onHold: (() -> Unit)?,
) {
    val tap = rememberSoundTap(key, sound, index)
    val quote = words?.let { stringResource(Res.string.quoted, it) }

    Surface(
        Modifier.padding(horizontal = 16.dp, vertical = 1.5.dp),
        shape = shape,
        color = extraColors.card,
    ) {
        Row(
            Modifier
                .holdable(tap, onHold)
                .testTag("sound-row")
                .fillMaxWidth()
                .heightIn(min = if (small) 60.dp else 90.dp)
                .padding(start = if (small) 8.dp else 12.dp, end = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayMark(tap, small)
            val wave: @Composable (Modifier) -> Unit = { Wave(tap.clip?.peaks, tap.progress, it) }
            when {
                tap.failed ->
                    Column(Modifier.weight(1f)) {
                        SoundName(sound.label, null, Modifier)
                        Text(
                            stringResource(Res.string.couldnt_load),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                small -> {
                    SoundName(sound.label, quote, Modifier.weight(1f).padding(vertical = 8.dp))
                    wave(Modifier.width(64.dp).height(26.dp))
                }
                else ->
                    Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SoundName(sound.label, quote, Modifier.weight(1f))
                            Text(
                                tap.clip?.let { stringResource(Res.string.seconds, seconds(it.durationMs)) }.orEmpty(),
                                Modifier.padding(start = 12.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        wave(Modifier.fillMaxWidth().height(28.dp))
                    }
            }
            Row {
                // Narrow rows would leave no room for the name.
                val button = if (small) Modifier.width(40.dp) else Modifier
                IconButton(onClick = onLove, button) {
                    Icon(
                        painterResource(if (loved) Res.drawable.ic_heart_filled else Res.drawable.ic_heart),
                        stringResource(if (loved) Res.string.remove_favorite else Res.string.add_favorite, sound.label),
                        tint = if (loved) extraColors.heading else LocalContentColor.current,
                    )
                }
                IconButton(onClick = { tap.clip?.let(onShare) }, button, enabled = tap.clip != null) {
                    Icon(painterResource(Res.drawable.ic_share), stringResource(Res.string.share_sound, sound.label))
                }
            }
        }
    }
}

/** A tap plays it, and holding it checks its words. */
@Composable
internal fun Modifier.holdable(
    tap: SoundTap,
    onHold: (() -> Unit)?,
): Modifier =
    combinedClickable(
        onClickLabel = tap.label,
        role = Role.Button,
        onLongClickLabel = onHold?.let { stringResource(Res.string.check_words) },
        onLongClick = onHold,
        onClick = tap.press,
    )

/** @param quote what is said in it, if anybody has written that down */
@Composable
private fun SoundName(
    name: String,
    quote: String?,
    modifier: Modifier,
) {
    Column(modifier) {
        Text(name, fontSize = 17.sp, fontWeight = FontWeight.Medium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        if (quote != null) {
            Text(
                quote,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The gold play mark. The whole row is the button, so this is only a picture. */
@Composable
internal fun PlayMark(
    tap: SoundTap,
    small: Boolean,
) {
    val size = if (small) 44.dp else 52.dp
    val corner by animateDpAsState(if (tap.progress != null) 14.dp else size / 2, label = "corner")
    Surface(
        Modifier.size(size),
        shape = RoundedCornerShape(corner),
        color = extraColors.gold,
        contentColor = extraColors.onGold,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (tap.isAwaited) {
                CircularProgressIndicator(Modifier.size(24.dp), color = extraColors.onGold, strokeWidth = 3.dp)
            } else {
                val icon =
                    when {
                        tap.failed -> Res.drawable.ic_retry
                        tap.playing -> Res.drawable.ic_pause
                        else -> Res.drawable.ic_play
                    }
                Icon(painterResource(icon), null)
            }
        }
    }
}

/** @param progress how much has played, or null if this isn't the current sound */
@Composable
internal fun Wave(
    peaks: FloatArray?,
    progress: Float?,
    modifier: Modifier,
) {
    val played = extraColors.wavePlayed
    val rest = if (progress == null && peaks != null) extraColors.waveIdle else extraColors.waveTrack
    Canvas(modifier) {
        val bar = 4.dp.toPx()
        val step = 6.dp.toPx()
        val count = ((size.width + step - bar) / step).toInt()
        val radius = CornerRadius(bar / 2)
        for (i in 0 until count) {
            val peak = peaks?.let { it[i * it.size / count] } ?: 0f
            val height = (peak * size.height).coerceAtLeast(bar)
            val color = if (progress != null && i < progress * count) played else rest
            drawRoundRect(color, Offset(i * step, (size.height - height) / 2), Size(bar, height), radius)
        }
    }
}

@Composable
fun RoundButton(
    icon: DrawableResource,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
) {
    Surface(onClick, modifier.size(48.dp), shape = CircleShape, color = extraColors.card) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), description, tint = if (tint == Color.Unspecified) LocalContentColor.current else tint)
        }
    }
}
