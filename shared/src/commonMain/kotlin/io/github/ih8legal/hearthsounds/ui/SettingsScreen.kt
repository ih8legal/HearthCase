package io.github.ih8legal.hearthsounds.ui

import io.github.ih8legal.hearthsounds.resources.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    version: String,
    cardsFrom: String?,
    details: Boolean,
    onDetails: (Boolean) -> Unit,
    opening: Opening,
    onOpening: (Opening) -> Unit,
    onBack: () -> Unit,
    showOpening: Boolean = true,
    web: Boolean = false,
    keepsNothing: Boolean = false,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.settings), Modifier.semantics { heading() }) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(Res.drawable.ic_back), stringResource(Res.string.back)) }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = extraColors.bar,
                        titleContentColor = extraColors.onBar,
                        navigationIconContentColor = extraColors.onBar,
                    ),
            )
        },
    ) { inner ->
        val room = roomOfWindow()
        Box(Modifier.fillMaxSize()) {
        Column(
            if (room == Room.PHONE) {
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(inner)
                    .padding(20.dp)
                    .widthIn(max = 640.dp)
            } else {
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxHeight()
                    .widthIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(inner)
                    .padding(20.dp)
            },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetHeading(stringResource(Res.string.what_to_show))
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Column(Modifier.selectableGroup().padding(8.dp)) {
                    DetailsChoice(false, chosen = !details, onDetails)
                    DetailsChoice(true, chosen = details, onDetails)
                }
            }
            if (showOpening) {
                Spacer(Modifier.height(4.dp))
                SheetHeading(stringResource(Res.string.opening_a_card))
                Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Column(Modifier.padding(8.dp)) {
                        if (!details) {
                            Text(
                                stringResource(Res.string.only_whole_cards),
                                Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                        SwitchRow(Res.string.slam_cards, Res.string.slam_cards_help, opening.slams, enabled = details) {
                            onOpening(opening.copy(slams = it))
                        }
                        SwitchRow(Res.string.play_entrance, Res.string.play_entrance_help, opening.sounds, enabled = details) {
                            onOpening(opening.copy(sounds = it))
                        }
                    }
                }
            }
            if (showOpening && details) TryingOut(opening, onOpening)
            Spacer(Modifier.height(4.dp))
            SheetHeading(stringResource(Res.string.about))
            Text(stringResource(Res.string.about_unofficial), style = MaterialTheme.typography.bodyLarge)
            if (keepsNothing) {
                Text(stringResource(Res.string.storage_for_this_visit), style = MaterialTheme.typography.bodyLarge)
            }
            Text(stringResource(Res.string.about_content), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(Res.string.about_trademarks), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(if (web) Res.string.about_sources_web else Res.string.about_sources),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                stringResource(Res.string.about_version, version, cardsFrom.orEmpty()),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        }
    }
}

/** What isn't decided yet. The owner wants to compare it on a phone. */
@Composable
private fun TryingOut(
    opening: Opening,
    onOpening: (Opening) -> Unit,
) {
    Spacer(Modifier.height(4.dp))
    SheetHeading(stringResource(Res.string.trying_out))
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(8.dp)) {
            // A window on a computer has no clock.
            if (WindowInsets.statusBars.asPaddingValues().calculateTopPadding() > 0.dp) {
                Text(stringResource(Res.string.behind_the_clock), Modifier.padding(horizontal = 8.dp, vertical = 12.dp), style = MaterialTheme.typography.titleLarge)
                Column(Modifier.selectableGroup()) {
                    for (bar in TopBar.entries) BarChoice(bar, chosen = bar == opening.bar) { onOpening(opening.copy(bar = bar)) }
                }
            }
            SwitchRow(Res.string.jump_down, Res.string.jump_down_help, opening.dives, enabled = opening.slams) { onOpening(opening.copy(dives = it)) }
        }
    }
}

@Composable
private fun BarChoice(
    bar: TopBar,
    chosen: Boolean,
    onChoose: () -> Unit,
) {
    val (title, help) =
        when (bar) {
            TopBar.BOARD -> Res.string.clock_on_board to Res.string.clock_on_board_help
            TopBar.DIMMED -> Res.string.clock_dimmed to Res.string.clock_dimmed_help
            TopBar.SOLID -> Res.string.clock_solid to Res.string.clock_solid_help
        }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .selectable(chosen, role = Role.RadioButton, onClick = onChoose)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RadioButton(chosen, onClick = null)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(help), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The choice from the first start, for those who changed their mind. */
@Composable
private fun DetailsChoice(
    details: Boolean,
    chosen: Boolean,
    onChoose: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .selectable(chosen, role = Role.RadioButton) { onChoose(details) }
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RadioButton(chosen, onClick = null)
        DetailsWords(details)
    }
}

@Composable
private fun SwitchRow(
    title: StringResource,
    help: StringResource,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .toggleable(checked, enabled, Role.Switch, onValueChange = onChange)
            .alpha(if (enabled) 1f else 0.5f)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(help),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked, onCheckedChange = null, enabled = enabled)
    }
}

