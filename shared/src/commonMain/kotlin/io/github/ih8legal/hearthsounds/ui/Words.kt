package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ih8legal.hearthsounds.audio.SoundClip
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.Correction
import io.github.ih8legal.hearthsounds.data.Corrections
import io.github.ih8legal.hearthsounds.data.Heard
import io.github.ih8legal.hearthsounds.data.HeardName
import io.github.ih8legal.hearthsounds.data.Voice
import io.github.ih8legal.hearthsounds.data.saved
import io.github.ih8legal.hearthsounds.platform.LocalHearthsounds
import io.github.ih8legal.hearthsounds.resources.Res
import io.github.ih8legal.hearthsounds.resources.add_to_favorites
import io.github.ih8legal.hearthsounds.resources.cancel
import io.github.ih8legal.hearthsounds.resources.checked_by_hand
import io.github.ih8legal.hearthsounds.resources.checked_by_you
import io.github.ih8legal.hearthsounds.resources.checked_by_you_help
import io.github.ih8legal.hearthsounds.resources.checked_nobody
import io.github.ih8legal.hearthsounds.resources.checked_nobody_help
import io.github.ih8legal.hearthsounds.resources.checked_people
import io.github.ih8legal.hearthsounds.resources.computers_agree
import io.github.ih8legal.hearthsounds.resources.computers_agree_help
import io.github.ih8legal.hearthsounds.resources.computers_differ
import io.github.ih8legal.hearthsounds.resources.computers_guess
import io.github.ih8legal.hearthsounds.resources.computers_guesses
import io.github.ih8legal.hearthsounds.resources.computers_nothing
import io.github.ih8legal.hearthsounds.resources.computers_nothing_help
import io.github.ih8legal.hearthsounds.resources.computers_one
import io.github.ih8legal.hearthsounds.resources.couldnt_load
import io.github.ih8legal.hearthsounds.resources.fix_note
import io.github.ih8legal.hearthsounds.resources.fix_words
import io.github.ih8legal.hearthsounds.resources.ic_check
import io.github.ih8legal.hearthsounds.resources.ic_heart
import io.github.ih8legal.hearthsounds.resources.ic_heart_filled
import io.github.ih8legal.hearthsounds.resources.ic_search
import io.github.ih8legal.hearthsounds.resources.ic_share
import io.github.ih8legal.hearthsounds.resources.ic_wave
import io.github.ih8legal.hearthsounds.resources.name_known
import io.github.ih8legal.hearthsounds.resources.name_known_help
import io.github.ih8legal.hearthsounds.resources.name_maybe
import io.github.ih8legal.hearthsounds.resources.name_unknown
import io.github.ih8legal.hearthsounds.resources.name_unknown_help
import io.github.ih8legal.hearthsounds.resources.names_alike
import io.github.ih8legal.hearthsounds.resources.no_words
import io.github.ih8legal.hearthsounds.resources.no_words_yet
import io.github.ih8legal.hearthsounds.resources.quoted
import io.github.ih8legal.hearthsounds.resources.remove_from_favorites
import io.github.ih8legal.hearthsounds.resources.save
import io.github.ih8legal.hearthsounds.resources.share
import io.github.ih8legal.hearthsounds.resources.slower
import io.github.ih8legal.hearthsounds.resources.take_back
import io.github.ih8legal.hearthsounds.resources.thats_right
import io.github.ih8legal.hearthsounds.resources.what_they_heard
import io.github.ih8legal.hearthsounds.resources.what_you_hear
import io.github.ih8legal.hearthsounds.resources.without_words
import io.github.ih8legal.hearthsounds.resources.write_words
import io.github.ih8legal.hearthsounds.share.ShareRequest
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** How fast somebody hears a line who wants it slower. */
private const val SLOW = 0.6f

/** What comes up when somebody holds a voice: how sure its words are, and how to fix them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WordsSheet(
    index: CardIndex,
    voice: Voice,
    onShare: (ShareRequest) -> Unit,
    onDismiss: () -> Unit,
) {
    val platform = LocalHearthsounds.current
    val marked by platform.favorites.marked.collectAsStateWithLifecycle()
    val saved = marked.saved(voice.card, voice.sound)
    val mine by platform.corrections.mine.collectAsStateWithLifecycle()
    var fixing by rememberSaveable(voice.file) { mutableStateOf(false) }
    val whole = rememberSoundTap("share ${voice.card.keyOf(voice.sound)}", voice.sound, index)
    DisposableEffect(Unit) { onDispose { platform.soundPlayback.stop() } }

    /** Shares the whole sound, which can have music in it. */
    fun share(clip: SoundClip) {
        onDismiss()
        onShare(
            ShareRequest(voice.card.name, voice.sound.label, platform.artUrl(index, voice.card.id), clip) {
                platform.soundRepository.load(voice.sound, index).getOrThrow()
            },
        )
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(true)) {
        Column(
            Modifier.testTag("words-sheet").verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column {
                Text(
                    if (fixing) stringResource(Res.string.fix_words) else voice.sound.label,
                    Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    if (fixing) "${voice.card.name}, ${voice.sound.label}" else voice.card.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (fixing) {
                Listen(index, voice)
                FixWords(index, voice, mine[voice.file], onDone = { fixing = false })
            } else {
                Quote(index, voice, mine[voice.file])
                Listen(index, voice)
                WordFacts(index, voice, mine[voice.file])
                if (mine[voice.file] != null) {
                    OutlinedButton({ platform.corrections.takeBack(voice.file) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(stringResource(Res.string.take_back))
                    }
                } else {
                    WordButtons(index, voice, onFix = { fixing = true }, onSay = { platform.corrections.say(voice.file, it) })
                }
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton({ whole.clip?.let(::share) }, Modifier.weight(1f).heightIn(min = 48.dp), enabled = whole.clip != null) {
                        Icon(painterResource(Res.drawable.ic_share), null, Modifier.padding(end = 8.dp))
                        Text(stringResource(Res.string.share))
                    }
                    TextButton({ platform.favorites.toggle(saved ?: voice.card.saved(voice.sound)) }, Modifier.weight(1f).heightIn(min = 48.dp)) {
                        Icon(painterResource(if (saved != null) Res.drawable.ic_heart_filled else Res.drawable.ic_heart), null, Modifier.padding(end = 8.dp))
                        Text(stringResource(if (saved != null) Res.string.remove_from_favorites else Res.string.add_to_favorites), maxLines = 2)
                    }
                }
            }
        }
    }
}

/** What is said in a voice by now, in large letters. Names that nobody knows stand out. */
@Composable
internal fun Quote(
    index: CardIndex,
    voice: Voice,
    mine: Correction?,
) {
    val heard = index.heard(voice.file)
    val words = (mine?.takeIf { heard?.isChecked != true }?.words ?: heard?.words).orEmpty()
    if (words.isEmpty()) {
        Text(
            stringResource(if (mine != null || heard?.isChecked == true) Res.string.no_words else Res.string.no_words_yet),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val unknown = heard?.names.orEmpty().filter { !it.isKnown }.map(HeardName::name)
    val quote = stringResource(Res.string.quoted, words)
    val behind = MaterialTheme.colorScheme.secondaryContainer
    val before = MaterialTheme.colorScheme.onSecondaryContainer
    Text(
        remember(quote, unknown, behind) { withNames(quote, unknown, SpanStyle(color = before, background = behind)) },
        style = MaterialTheme.typography.headlineSmall,
        fontStyle = FontStyle.Italic,
    )
}

private fun withNames(
    text: String,
    names: List<String>,
    style: SpanStyle,
): AnnotatedString =
    buildAnnotatedString {
        append(text)
        for (name in names) {
            val at = text.indexOf(name)
            if (at >= 0) addStyle(style, at, at + name.length)
        }
    }

/** Plays only the voice, also slower. */
@Composable
internal fun Listen(
    index: CardIndex,
    voice: Voice,
) {
    val playback = LocalHearthsounds.current.soundPlayback
    val tap = rememberSoundTap("words ${voice.file}", voice.alone, index)
    var slow by remember(voice.file) { mutableStateOf(false) }
    LaunchedEffect(slow) { playback.speed(if (slow) SLOW else 1f) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(tap.press, Modifier.semantics { contentDescription = tap.label }, shape = CircleShape, color = Color.Transparent) {
                PlayMark(tap, small = false)
            }
            Wave(tap.clip?.peaks, tap.progress, Modifier.weight(1f).height(36.dp))
            FilterChip(slow, { slow = !slow }, { Text(stringResource(Res.string.slower)) })
        }
        if (tap.failed) {
            Text(stringResource(Res.string.couldnt_load), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** How sure the words are: what the computers heard, whether the names are known, and who has checked it. */
@Composable
private fun WordFacts(
    index: CardIndex,
    voice: Voice,
    mine: Correction?,
) {
    val heard = index.heard(voice.file)
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            if (heard?.isChecked != true) {
                Fact(Res.drawable.ic_wave, computers(heard), computersHelp(heard))
                heard?.names?.take(MOST_NAMES)?.forEach { NameFact(it) }
            }
            when {
                heard?.isByHand == true -> Fact(Res.drawable.ic_check, stringResource(Res.string.checked_by_hand), null)
                heard?.isChecked == true -> Fact(Res.drawable.ic_check, pluralStringResource(Res.plurals.checked_people, heard.people, heard.people), null)
                mine != null -> Fact(Res.drawable.ic_check, stringResource(Res.string.checked_by_you), stringResource(Res.string.checked_by_you_help))
                else -> Fact(Res.drawable.ic_check, stringResource(Res.string.checked_nobody), stringResource(Res.string.checked_nobody_help))
            }
        }
    }
}

private const val MOST_NAMES = 3

@Composable
private fun computers(heard: Heard?): String =
    stringResource(
        when {
            heard == null -> Res.string.computers_nothing
            heard.words.isNotEmpty() -> Res.string.computers_agree
            heard.guesses.size == 1 -> Res.string.computers_one
            else -> Res.string.computers_differ
        },
    )

@Composable
internal fun computersHelp(heard: Heard?): String {
    val guesses = heard?.guesses.orEmpty()
    return when {
        heard == null -> stringResource(Res.string.computers_nothing_help)
        heard.words.isNotEmpty() -> stringResource(Res.string.computers_agree_help)
        guesses.size < 2 -> stringResource(Res.string.computers_guess, guesses.firstOrNull().orEmpty())
        else -> stringResource(Res.string.computers_guesses, guesses[0], guesses[1])
    }
}

/** What the computers heard when they didn't agree. */
@Composable
internal fun GuessFact(heard: Heard) = Fact(Res.drawable.ic_wave, computers(heard), computersHelp(heard))

@Composable
internal fun NameFact(name: HeardName) {
    if (name.isKnown) {
        Fact(Res.drawable.ic_search, stringResource(Res.string.name_known, name.name), stringResource(Res.string.name_known_help))
    } else {
        val help =
            if (name.alike.isEmpty()) {
                stringResource(Res.string.name_unknown_help)
            } else {
                stringResource(Res.string.name_maybe, name.alike.joinToString(" / "))
            }
        Fact(Res.drawable.ic_search, stringResource(Res.string.name_unknown, name.name), help)
    }
}

@Composable
private fun Fact(
    icon: DrawableResource,
    title: String,
    help: String?,
) {
    Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), null, tint = extraColors.heading)
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (help != null) Text(help, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** @param onSay gets what is said, which is nothing if nobody speaks */
@Composable
internal fun WordButtons(
    index: CardIndex,
    voice: Voice,
    onFix: () -> Unit,
    onSay: (String) -> Unit,
) {
    val words = index.heard(voice.file)?.words.orEmpty()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (words.isEmpty()) {
                Button(onFix, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(stringResource(Res.string.write_words)) }
            } else {
                Button({ onSay(words) }, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(stringResource(Res.string.thats_right)) }
                OutlinedButton(onFix, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(stringResource(Res.string.fix_words)) }
            }
        }
        TextButton({ onSay("") }, Modifier.heightIn(min = 48.dp)) { Text(stringResource(Res.string.without_words)) }
    }
}

/** Where somebody writes down what they hear. Names that sound like one of the words only have to be tapped. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FixWords(
    index: CardIndex,
    voice: Voice,
    mine: Correction?,
    onDone: () -> Unit,
) {
    val corrections = LocalHearthsounds.current.corrections
    val heard = index.heard(voice.file)
    val start = mine?.words ?: heard?.words?.ifEmpty { null } ?: heard?.guesses?.firstOrNull().orEmpty()
    var text by rememberSaveable(voice.file) { mutableStateOf(start) }
    val unknown = heard?.names.orEmpty().filter { !it.isKnown && it.alike.isNotEmpty() }
    val guesses = heard?.guesses.orEmpty().takeIf { it.size > 1 }.orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            text,
            { if (it.length <= Corrections.LONGEST) text = it },
            Modifier.fillMaxWidth().testTag("words-field"),
            label = { Text(stringResource(Res.string.what_you_hear)) },
            textStyle = MaterialTheme.typography.titleLarge,
            minLines = 2,
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences),
        )
        if (guesses.isNotEmpty()) {
            SheetHeading(stringResource(Res.string.what_they_heard))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (guess in guesses) SuggestionChip({ text = guess }, { Text(guess) })
            }
        }
        if (unknown.isNotEmpty()) {
            SheetHeading(stringResource(Res.string.names_alike))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (name in unknown) for (other in name.alike) FilterChip(other in text, { text.with(name, other).let { if (it.length <= Corrections.LONGEST) text = it } }, { Text(other) })
            }
        }
        Text(stringResource(Res.string.fix_note), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onDone, Modifier.weight(1f).heightIn(min = 52.dp)) { Text(stringResource(Res.string.cancel)) }
            Button(
                {
                    corrections.say(voice.file, text)
                    onDone()
                },
                Modifier.weight(1f).heightIn(min = 52.dp),
                enabled = text.isNotBlank(),
            ) { Text(stringResource(Res.string.save)) }
        }
    }
}

/** Puts another name in the place of one, or of what was put there before. */
private fun String.with(
    name: HeardName,
    other: String,
): String {
    val there = (name.alike + name.name).sortedByDescending(String::length).firstOrNull { it in this }
    return if (there == null) "$this $other".trim() else replaceFirst(there, other)
}
