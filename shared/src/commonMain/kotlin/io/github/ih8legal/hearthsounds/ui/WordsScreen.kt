package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.Correction
import io.github.ih8legal.hearthsounds.data.HeardName
import io.github.ih8legal.hearthsounds.data.Voice
import io.github.ih8legal.hearthsounds.platform.LocalHearthsounds
import io.github.ih8legal.hearthsounds.resources.Res
import io.github.ih8legal.hearthsounds.resources.all_lines
import io.github.ih8legal.hearthsounds.resources.back
import io.github.ih8legal.hearthsounds.resources.fantasy_names
import io.github.ih8legal.hearthsounds.resources.help_words
import io.github.ih8legal.hearthsounds.resources.help_words_help
import io.github.ih8legal.hearthsounds.resources.ic_back
import io.github.ih8legal.hearthsounds.resources.least_certain
import io.github.ih8legal.hearthsounds.resources.my_cards
import io.github.ih8legal.hearthsounds.resources.no_lines_left
import io.github.ih8legal.hearthsounds.resources.no_lines_left_help
import io.github.ih8legal.hearthsounds.resources.no_my_lines_help
import io.github.ih8legal.hearthsounds.resources.no_words_yet
import io.github.ih8legal.hearthsounds.resources.quoted
import io.github.ih8legal.hearthsounds.resources.said_by
import io.github.ih8legal.hearthsounds.resources.skip
import io.github.ih8legal.hearthsounds.resources.up_next
import io.github.ih8legal.hearthsounds.resources.words_checked
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** Which lines somebody wants to help with. */
private enum class Pick(
    val title: StringResource,
) {
    NAMES(Res.string.fantasy_names),
    UNSURE(Res.string.least_certain),
    MINE(Res.string.my_cards),
    ALL(Res.string.all_lines),
}

/** What the page needs of the list. Going through all sounds takes a moment. */
private class ToCheck(
    val all: List<Voice>,
    val checked: Int,
    val picks: Map<Pick, List<Voice>>,
)

private const val NEXT = 4

/** One line after the other to listen to, and to say whether its words are right. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordsScreen(
    index: CardIndex?,
    onBack: () -> Unit,
) {
    val platform = LocalHearthsounds.current
    val mine by platform.corrections.mine.collectAsStateWithLifecycle()
    val marked by platform.favorites.marked.collectAsStateWithLifecycle()
    val favorites = remember(marked) { marked.cards.toSet() + marked.sounds.map { it.card } }
    val lines by produceState<ToCheck?>(null, index, favorites) {
        value = index?.let { withContext(Dispatchers.Default) { it.toHelpWith(favorites) } }
    }
    DisposableEffect(Unit) { onDispose { platform.soundPlayback.stop() } }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.help_words), Modifier.semantics { heading() }) },
                navigationIcon = { IconButton(onBack) { Icon(painterResource(Res.drawable.ic_back), stringResource(Res.string.back)) } },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = extraColors.bar,
                        titleContentColor = extraColors.onBar,
                        navigationIconContentColor = extraColors.onBar,
                    ),
            )
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.TopCenter) {
            val found = lines
            if (index == null || found == null) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            } else {
                Help(index, found, mine)
            }
        }
    }
}

private fun CardIndex.toHelpWith(favorites: Set<String>): ToCheck {
    val open = voices.filter { heard(it.file)?.isChecked != true }
    fun Voice.unknown() = heard(file)?.names.orEmpty().filter { !it.isKnown }

    fun Voice.hasWords() = heard(file)?.words.orEmpty().isNotEmpty()
    return ToCheck(
        voices.filter { heard(it.file) != null },
        voices.count { heard(it.file)?.isChecked == true },
        mapOf(
            // The ones with a good suggestion are done the fastest.
            Pick.NAMES to open.filter { it.unknown().isNotEmpty() }.sortedByDescending { voice -> voice.unknown().any { it.alike.isNotEmpty() } },
            // With only one guess it is mostly a growl.
            Pick.UNSURE to
                open
                    .filter { heard(it.file)?.guesses?.isNotEmpty() == true }
                    .sortedByDescending { heard(it.file)?.guesses?.size ?: 0 },
            Pick.MINE to open.filter { it.card.id in favorites }.sortedByDescending { it.hasWords() },
            // Somebody who only says the name of a card isn't interesting, and growls are even less.
            Pick.ALL to
                open
                    .filter { heard(it.file) != null }
                    .sortedWith(compareBy({ !it.hasWords() }, { it.sound.label.startsWith("Announcer") })),
        ),
    )
}

@Composable
private fun Help(
    index: CardIndex,
    lines: ToCheck,
    mine: Map<String, Correction>,
) {
    val corrections = LocalHearthsounds.current.corrections
    var pick by rememberSaveable { mutableStateOf(Pick.entries.firstOrNull { lines.picks.getValue(it).isNotEmpty() } ?: Pick.ALL) }
    var skipped by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var wanted by rememberSaveable { mutableStateOf<String?>(null) }
    val open = lines.picks.getValue(pick).filter { it.file !in mine }
    val (again, now) = open.partition { it.file in skipped }
    val later = again.sortedBy { skipped.indexOf(it.file) }
    val one = open.find { it.file == wanted } ?: now.firstOrNull() ?: later.firstOrNull()
    val done = lines.checked + mine.keys.count { index.heard(it)?.isChecked == false }
    Column(
        Modifier
            .widthIn(max = 640.dp)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(stringResource(Res.string.help_words_help), style = MaterialTheme.typography.bodyLarge)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(Res.string.words_checked, formatNumber(done), formatNumber(lines.all.size)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LinearProgressIndicator(
                { done.toFloat() / lines.all.size.coerceAtLeast(1) },
                Modifier.fillMaxWidth(),
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                drawStopIndicator = {},
            )
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (one in Pick.entries) {
                FilterChip(
                    one == pick,
                    {
                        pick = one
                        wanted = null
                    },
                    { Text(stringResource(one.title)) },
                )
            }
        }
        if (one == null) {
            val help = if (pick == Pick.MINE && lines.picks.getValue(pick).isEmpty()) Res.string.no_my_lines_help else Res.string.no_lines_left_help
            Message(stringResource(Res.string.no_lines_left), stringResource(help))
            return@Column
        }
        key(one.file) {
            OneLine(
                index,
                one,
                onSay = { corrections.say(one.file, it) },
                onSkip = {
                    skipped = skipped - one.file + one.file
                    wanted = null
                },
            )
        }
        val next = (now + later).filter { it !== one }.take(NEXT)
        if (next.isNotEmpty()) {
            SheetHeading(stringResource(Res.string.up_next))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                for (voice in next) NextLine(index, voice) { wanted = voice.file }
            }
        }
    }
}

@Composable
private fun OneLine(
    index: CardIndex,
    voice: Voice,
    onSay: (String) -> Unit,
    onSkip: () -> Unit,
) {
    val playback = LocalHearthsounds.current.soundPlayback
    DisposableEffect(Unit) { onDispose { playback.stop() } }
    var fixing by rememberSaveable { mutableStateOf(false) }
    Surface(Modifier.testTag("line-to-check"), shape = RoundedCornerShape(24.dp), color = extraColors.card) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                stringResource(Res.string.said_by, voice.card.name, voice.sound.label),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!fixing) Quote(index, voice, null)
            Listen(index, voice)
            if (fixing) {
                FixWords(index, voice, null) { fixing = false }
            } else {
                index.heard(voice.file)?.names.orEmpty().filter { !it.isKnown }.forEach { name: HeardName -> NameFact(name) }
                index.heard(voice.file)?.takeIf { it.words.isEmpty() && it.guesses.isNotEmpty() }?.let { GuessFact(it) }
                WordButtons(index, voice, onFix = { fixing = true }, onSay)
                TextButton(onSkip, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(stringResource(Res.string.skip)) }
            }
        }
    }
}

@Composable
private fun NextLine(
    index: CardIndex,
    voice: Voice,
    onClick: () -> Unit,
) {
    val heard = index.heard(voice.file)
    val words = heard?.words.orEmpty()
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = extraColors.card) {
        Column(Modifier.clickable(role = Role.Button, onClick = onClick).heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp)) {
            if (words.isEmpty()) {
                val guess = heard?.guesses.orEmpty().isNotEmpty()
                Text(if (guess) computersHelp(heard) else stringResource(Res.string.no_words_yet), style = MaterialTheme.typography.bodyLarge)
            } else {
                Text(stringResource(Res.string.quoted, words), style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic)
            }
            Text(
                stringResource(Res.string.said_by, voice.card.name, voice.sound.label),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
