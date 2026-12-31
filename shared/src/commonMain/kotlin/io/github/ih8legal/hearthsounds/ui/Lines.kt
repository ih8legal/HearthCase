package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.Line
import io.github.ih8legal.hearthsounds.data.searchKey
import io.github.ih8legal.hearthsounds.platform.LocalHearthsounds
import io.github.ih8legal.hearthsounds.resources.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Whether to show the cards that have the words of the search in their name, or what cards say with these words in it.
 *
 * @param lines how many of those there are, or null while that isn't known yet
 */
@Composable
internal fun Found(
    cards: Int,
    lines: Int?,
    asLines: Boolean,
    onLines: (Boolean) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(!asLines, { onLines(false) }, { Text(pluralStringResource(Res.plurals.found_cards, cards, formatNumber(cards))) }, enabled = cards > 0)
        if (lines != null) {
            FilterChip(asLines, { onLines(true) }, { Text(pluralStringResource(Res.plurals.found_lines, lines, formatNumber(lines))) })
        }
    }
}

/** What cards say that has the words of the search in it. A tap plays it, and one on the picture opens the card. */
@Composable
internal fun Lines(
    index: CardIndex,
    lines: List<Line>,
    choice: Choice,
    cards: Int,
    room: Room,
    webNotice: Boolean,
    below: Dp,
    onCards: () -> Unit,
    onCard: (Card) -> Unit,
) {
    val scroll = key(choice.toString()) { rememberLazyGridState() }
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyVerticalGrid(
        columns = if (room == Room.PHONE) GridCells.Fixed(1) else GridCells.Adaptive(360.dp),
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        state = scroll,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottom + below + 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }, contentType = "found") { Found(cards, lines.size, asLines = true) { if (!it) onCards() } }
        items(lines, key = { it.card.keyOf(it.sound) }, contentType = { "line" }) { LineRow(it, index, choice.query) { onCard(it.card) } }
        if (lines.any(Line::isHeard)) {
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "heard") { HeardNote(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) }
        }
        item(span = { GridItemSpan(maxLineSpan) }, contentType = "notice") { Notice(Modifier.padding(top = 24.dp), web = webNotice) }
    }
}

@Composable
private fun LineRow(
    line: Line,
    index: CardIndex,
    query: String,
    onCard: () -> Unit,
) {
    val tap = rememberSoundTap(line.card.keyOf(line.sound), line.sound, index, early = false)
    val quote = stringResource(if (line.isHeard) Res.string.quoted_heard else Res.string.quoted, line.words)
    val opens = stringResource(Res.string.open_named, line.card.name)
    Surface(shape = RoundedCornerShape(12.dp), color = extraColors.card) {
        Row(
            Modifier
                .clickable(onClickLabel = tap.label, role = Role.Button, onClick = tap.press)
                .testTag("line-row")
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayMark(tap, small = true)
            Column(Modifier.weight(1f)) {
                Text(remember(quote, query) { marked(quote, query) }, fontSize = 16.sp, lineHeight = 21.sp)
                Text(
                    if (tap.failed) stringResource(Res.string.couldnt_load) else stringResource(Res.string.said_by, line.card.name, line.sound.label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Art(
                LocalHearthsounds.current.artUrl(index, line.card.id),
                Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button, onClick = onCard)
                    .semantics { contentDescription = opens },
                thumbnail = true,
            )
        }
    }
}

/** The words of a line that somebody has looked for are bold. */
internal fun marked(
    text: String,
    query: String,
): AnnotatedString =
    buildAnnotatedString {
        append(text)
        for (word in searchKey(query.replace('-', ' ')).split(' ').filter(String::isNotEmpty)) {
            // The search doesn't care about apostrophes, so "guldan" is in "Gul'dan".
            val letters = word.toList().joinToString("['’]?") { Regex.escape(it.toString()) }
            for (found in Regex("(?<![\\p{L}\\d])$letters", RegexOption.IGNORE_CASE).findAll(text)) {
                addStyle(SpanStyle(fontWeight = FontWeight.Bold), found.range.first, found.range.last + 1)
            }
        }
    }
