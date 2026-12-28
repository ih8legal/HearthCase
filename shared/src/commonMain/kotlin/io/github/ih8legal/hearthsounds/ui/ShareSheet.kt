package io.github.ih8legal.hearthsounds.ui

import io.github.ih8legal.hearthsounds.resources.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.ih8legal.hearthsounds.share.ShareRequest
import io.github.ih8legal.hearthsounds.share.ShareResult
import io.github.ih8legal.hearthsounds.platform.LocalHearthsounds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class Way { CLIP, SOUND, SAVE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareSheet(
    request: ShareRequest,
    onDismiss: () -> Unit,
) {
    val sharing = LocalHearthsounds.current.shareService
    // Closing the sheet cancels a file that is still being made.
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf<Way?>(null) }
    var failed by remember { mutableStateOf(false) }
    var clipReady by remember { mutableStateOf(false) }

    fun go(way: Way) {
        if (busy != null) return
        busy = way
        failed = false
        scope.launch {
            try {
                val result = when (way) {
                    Way.CLIP -> sharing.shareClip(request)
                    Way.SOUND -> sharing.shareSound(request)
                    Way.SAVE -> sharing.saveSound(request)
                }
                if (result == ShareResult.READY) clipReady = true
                else if (result != ShareResult.CANCELLED) onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            } finally {
                busy = null
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true)) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(Modifier.padding(horizontal = 4.dp)) {
                Text(
                    stringResource(Res.string.share_card, request.cardName),
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    stringResource(Res.string.share_info, request.soundName, seconds(request.sound.durationMs)),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (sharing.supportsClip) WayCard(
                    if (clipReady) Res.string.share_the_clip else Res.string.clip_with_art,
                    Res.string.clip_help,
                    busy == Way.CLIP,
                    { go(Way.CLIP) },
                    Modifier.weight(1f),
                ) {
                    Art(request.artUrl, Modifier.fillMaxSize())
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(74.dp)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f)))),
                    )
                    Icon(painterResource(Res.drawable.ic_play), null, Modifier.align(Alignment.Center).size(52.dp), Color.White)
                }
                WayCard(Res.string.sound_file, Res.string.sound_help, busy == Way.SOUND, { go(Way.SOUND) }, Modifier.weight(1f)) {
                    Box(Modifier.fillMaxSize().background(extraColors.gold))
                    Icon(
                        painterResource(Res.drawable.ic_wave),
                        null,
                        Modifier.align(Alignment.Center).size(88.dp),
                        extraColors.onGold,
                    )
                }
            }
            Surface(onClick = { go(Way.SAVE) }, shape = RoundedCornerShape(16.dp), color = extraColors.card) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (busy == Way.SAVE) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    } else {
                        Icon(painterResource(Res.drawable.ic_save), null)
                    }
                    Text(
                        stringResource(
                            when {
                                busy == Way.SAVE -> Res.string.making_file
                                sharing.savesToPhone -> Res.string.save_to_phone
                                else -> Res.string.save_to_device
                            },
                        ),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            if (failed) {
                Text(
                    stringResource(Res.string.share_failed),
                    Modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun WayCard(
    title: StringResource,
    help: StringResource,
    busy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    picture: @Composable BoxScope.() -> Unit,
) {
    Surface(onClick, modifier.fillMaxHeight(), shape = RoundedCornerShape(20.dp), color = extraColors.card) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                picture()
                if (busy) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)), Alignment.Center) {
                        CircularProgressIndicator(color = Color.White)
                    }
                }
            }
            Caption(stringResource(title), stringResource(if (busy) Res.string.making_file else help))
        }
    }
}

@Composable
private fun Caption(
    title: String,
    help: String,
) {
    Column(
        Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(help, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
