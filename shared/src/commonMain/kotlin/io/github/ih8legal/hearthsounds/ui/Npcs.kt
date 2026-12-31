package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.Place
import io.github.ih8legal.hearthsounds.platform.LocalHearthsounds
import io.github.ih8legal.hearthsounds.resources.*
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

private val kindNames: Map<String, StringResource> =
    mapOf(
        "HERO" to Res.string.bosses,
        "MINION" to Res.string.minions,
        "WEAPON" to Res.string.weapons,
        "SPELL" to Res.string.spells,
        "LOCATION" to Res.string.locations,
    )

/** The order of what nobody can collect, and which kinds of it to show. */
@Composable
internal fun NpcChips(
    index: CardIndex,
    results: Results,
    model: LibraryModel,
    onSort: () -> Unit,
) {
    val (_, _, filters, sort) = results.choice
    val kinds = remember(index) { index.cards.mapTo(mutableSetOf()) { it.type } }
    val scroll = rememberScrollState()
    Row(
        Modifier
            .wheelScrolls(scroll)
            .horizontalScroll(scroll)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AssistChip(
            onClick = onSort,
            label = { Text(stringResource(sort.label), maxLines = 1) },
            leadingIcon = { Icon(painterResource(Res.drawable.ic_sort), stringResource(Res.string.sort), Modifier.size(18.dp)) },
        )
        VerticalDivider(Modifier.height(24.dp))
        for ((kind, name) in kindNames) {
            if (kind !in kinds) continue
            FilterChip(
                selected = kind in filters.types,
                onClick = { model.filter(filters.copy(types = if (kind in filters.types) filters.types - kind else filters.types + kind)) },
                label = { Text(stringResource(name), maxLines = 1) },
            )
        }
    }
}

/** Where players have met them. */
@Composable
internal fun Places(
    index: CardIndex,
    room: Room,
    webNotice: Boolean,
    below: Dp,
    onChoose: (Place) -> Unit,
) {
    val counts = remember(index) { index.cards.groupingBy { it.place to it.type }.eachCount() }
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    LazyVerticalGrid(
        columns = if (room == Room.PHONE) GridCells.Fixed(1) else GridCells.Adaptive(340.dp),
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)).testTag("places"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottom + below + 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(index.places, key = Place::id) { place -> PlaceTile(place, index, counts) { onChoose(place) } }
        item(span = { GridItemSpan(maxLineSpan) }) { Notice(Modifier.padding(top = 24.dp), web = webNotice) }
    }
}

@Composable
private fun PlaceTile(
    place: Place,
    index: CardIndex,
    counts: Map<Pair<String?, String>, Int>,
    onClick: () -> Unit,
) {
    val color = extraColors.bar
    Surface(onClick, Modifier.fillMaxWidth().height(116.dp), shape = RoundedCornerShape(16.dp), color = color, contentColor = extraColors.onBar) {
        Box {
            Art(
                LocalHearthsounds.current.artUrl(index, place.face),
                Modifier.align(Alignment.CenterEnd).fillMaxHeight().fillMaxWidth(ART_WIDTH),
            )
            // The art comes out of the color that is behind the words.
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(1 - ART_WIDTH to color, 0.55f to color.copy(alpha = 0.7f), 0.85f to Color.Transparent)))
            Column(Modifier.fillMaxHeight().fillMaxWidth(0.66f).padding(start = 16.dp), verticalArrangement = Arrangement.Center) {
                Text(place.name, fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                place.year?.let { Text(it.toString(), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyMedium) }
                Text(whatIsThere(place, counts), style = MaterialTheme.typography.bodyMedium, maxLines = 2)
            }
        }
    }
}

private const val ART_WIDTH = 0.7f

/** The two kinds that say the most about a place. */
@Composable
private fun whatIsThere(
    place: Place,
    counts: Map<Pair<String?, String>, Int>,
): String {
    val kinds: List<Pair<String, PluralStringResource>> = listOf("HERO" to Res.plurals.count_bosses, "MINION" to Res.plurals.count_minions, "SPELL" to Res.plurals.count_spells)
    return kinds
        .mapNotNull { (kind, name) -> counts[place.id to kind]?.let { it to name } }
        .take(2)
        .map { (count, name) -> pluralStringResource(name, count, formatNumber(count)) }
        .joinToString()
}

/** The frame of a boss has no name on it. The picture has some room below the frame, so the name goes in there. */
@Composable
internal fun Named(
    name: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy((-18).dp), horizontalAlignment = Alignment.CenterHorizontally) {
        content()
        Text(
            name,
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
            fontSize = 15.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
