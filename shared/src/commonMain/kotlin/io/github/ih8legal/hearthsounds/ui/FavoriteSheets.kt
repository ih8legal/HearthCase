package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.FavoriteSound
import io.github.ih8legal.hearthsounds.data.Favorites
import io.github.ih8legal.hearthsounds.data.SoundBoard
import io.github.ih8legal.hearthsounds.platform.LocalHearthsounds
import io.github.ih8legal.hearthsounds.resources.Res
import io.github.ih8legal.hearthsounds.resources.board_name
import io.github.ih8legal.hearthsounds.resources.cancel
import io.github.ih8legal.hearthsounds.resources.delete_board
import io.github.ih8legal.hearthsounds.resources.delete_board_help
import io.github.ih8legal.hearthsounds.resources.delete_this_board
import io.github.ih8legal.hearthsounds.resources.edit_board
import io.github.ih8legal.hearthsounds.resources.ic_add
import io.github.ih8legal.hearthsounds.resources.ic_cards
import io.github.ih8legal.hearthsounds.resources.ic_earlier
import io.github.ih8legal.hearthsounds.resources.ic_heart_filled
import io.github.ih8legal.hearthsounds.resources.ic_later
import io.github.ih8legal.hearthsounds.resources.ic_share
import io.github.ih8legal.hearthsounds.resources.move
import io.github.ih8legal.hearthsounds.resources.move_earlier
import io.github.ih8legal.hearthsounds.resources.move_later
import io.github.ih8legal.hearthsounds.resources.new_board
import io.github.ih8legal.hearthsounds.resources.on_boards
import io.github.ih8legal.hearthsounds.resources.open_card
import io.github.ih8legal.hearthsounds.resources.remove_from_favorites
import io.github.ih8legal.hearthsounds.resources.save
import io.github.ih8legal.hearthsounds.resources.share
import io.github.ih8legal.hearthsounds.resources.share_failed
import io.github.ih8legal.hearthsounds.share.ShareRequest
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * What can be done with a favorite sound.
 *
 * @param place where it is among the [count] sounds that can be seen
 * @param onMove changes places with the one before (-1) or after it (1). The sheet stays open for more steps.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SoundSheet(
    index: CardIndex,
    one: FavoriteSound,
    boards: List<SoundBoard>,
    place: Int,
    count: Int,
    onMove: (Int) -> Unit,
    onBoard: (Int) -> Unit,
    onNewBoard: () -> Unit,
    onOpen: () -> Unit,
    onShare: (ShareRequest) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val platform = LocalHearthsounds.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }

    fun share() {
        if (busy) return
        busy = true
        failed = false
        scope.launch {
            platform.soundRepository.load(one.sound, index).fold(
                onSuccess = {
                    onShare(
                        ShareRequest(one.card.name, one.sound.label, platform.artUrl(index, one.card.id), it) {
                            platform.soundRepository.load(one.sound, index).getOrThrow()
                        },
                    )
                },
                onFailure = { failed = true },
            )
            busy = false
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp)) {
                Text(
                    one.sound.label,
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Medium,
                )
                Text(one.card.name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Line(Res.drawable.ic_share, stringResource(Res.string.share), ::share, busy)
            if (failed) {
                Text(
                    stringResource(Res.string.share_failed),
                    Modifier.padding(horizontal = 24.dp, vertical = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Line(Res.drawable.ic_cards, stringResource(Res.string.open_card), onOpen)
            if (count > 1) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 64.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(Res.string.move), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    IconButton(onClick = { onMove(-1) }, enabled = place > 0) {
                        Icon(painterResource(Res.drawable.ic_earlier), stringResource(Res.string.move_earlier))
                    }
                    IconButton(onClick = { onMove(1) }, enabled = place in 0..<count - 1) {
                        Icon(painterResource(Res.drawable.ic_later), stringResource(Res.string.move_later))
                    }
                }
            }
            if (boards.isNotEmpty()) {
                Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 4.dp)) { SheetHeading(stringResource(Res.string.on_boards)) }
                for (board in boards) {
                    val isOn = one.saved in board.sounds
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .toggleable(isOn, role = Role.Checkbox) { onBoard(board.id) }
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(isOn, onCheckedChange = null)
                        Text(board.name, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            Line(Res.drawable.ic_add, stringResource(Res.string.new_board), onNewBoard)
            Line(Res.drawable.ic_heart_filled, stringResource(Res.string.remove_from_favorites), onRemove)
        }
    }
}

@Composable
private fun Line(
    icon: DrawableResource,
    text: String,
    onClick: () -> Unit,
    busy: Boolean = false,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp) else Icon(painterResource(icon), null)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Names a new board, or renames or deletes [board]. */
@Composable
internal fun BoardDialog(
    board: SoundBoard?,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onDelete: () -> Unit,
) {
    var deleting by remember { mutableStateOf(false) }
    if (board != null && deleting) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(Res.string.delete_this_board, board.name)) },
            text = { Text(stringResource(Res.string.delete_board_help)) },
            confirmButton = { DeleteButton(onDelete) },
            dismissButton = { TextButton(onDismiss) { Text(stringResource(Res.string.cancel)) } },
        )
        return
    }
    val old = board?.name.orEmpty()
    var name by remember { mutableStateOf(TextFieldValue(old, TextRange(old.length))) }
    val focus = remember { FocusRequester() }
    val canSave = name.text.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (board == null) Res.string.new_board else Res.string.edit_board)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    name,
                    onValueChange = { if (it.text.length <= Favorites.LONGEST_NAME) name = it },
                    Modifier.fillMaxWidth().focusRequester(focus),
                    label = { Text(stringResource(Res.string.board_name)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (canSave) onSave(name.text) }),
                )
                if (board != null) DeleteButton { deleting = true }
            }
            LaunchedEffect(Unit) { focus.requestFocus() }
        },
        confirmButton = { TextButton({ onSave(name.text) }, enabled = canSave) { Text(stringResource(Res.string.save)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(Res.string.cancel)) } },
    )
}

@Composable
private fun DeleteButton(onClick: () -> Unit) {
    TextButton(onClick, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
        Text(stringResource(Res.string.delete_board))
    }
}
