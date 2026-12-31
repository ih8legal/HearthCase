package io.github.ih8legal.hearthsounds.ui

import io.github.ih8legal.hearthsounds.resources.*
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ih8legal.hearthsounds.platform.LocalHearthsounds
import io.github.ih8legal.hearthsounds.cards.isBoss
import io.github.ih8legal.hearthsounds.data.ALL_CARDS
import io.github.ih8legal.hearthsounds.data.ALL_CLASSES
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.Names
import io.github.ih8legal.hearthsounds.data.Stat
import io.github.ih8legal.hearthsounds.data.Sort
import io.github.ih8legal.hearthsounds.data.count
import kotlinx.coroutines.launch

/** Draws a whole card that can be tapped, or leaves its place empty while it flies. */
typealias WholeCardMaker = @Composable (Card, CardIndex, (Rect?) -> Unit, () -> Boolean) -> Unit

private enum class Sheet { SETS, SORT, FILTERS }

/** On a phone lying on its side, less height than this is left for the whole app. */
internal val SHORT = 480.dp

/**
 * All the cards.
 *
 * @param onCard gets a card that was picked, and its place on the whole screen
 * @param isFlying if a card is just on its way to its page
 * @param below how much something else covers at the bottom
 */
@Composable
fun LibraryScreen(
    model: LibraryModel,
    details: Boolean,
    onCard: (Card, Rect?) -> Unit,
    onSettings: () -> Unit,
    isFlying: (Card) -> Boolean,
    showSettings: Boolean = true,
    webNotice: Boolean = false,
    below: Dp = 0.dp,
    wholeCard: WholeCardMaker? = null,
) {
    val state by model.index.collectAsStateWithLifecycle()
    val choice by model.choice.collectAsStateWithLifecycle()
    val results by model.results.collectAsStateWithLifecycle()
    val lastPage by model.page.collectAsStateWithLifecycle()
    val grid by model.grid.collectAsStateWithLifecycle()
    var sheet by rememberSaveable { mutableStateOf<Sheet?>(null) }

    val index = (state as? IndexState.Ready)?.index
    val chosen = choice
    val found = results
    if (index == null || chosen == null || found == null) {
        Box(Modifier.fillMaxSize().background(extraColors.bar), contentAlignment = Alignment.Center) {
            CompositionLocalProvider(LocalContentColor provides extraColors.onBar) {
                if (state is IndexState.Failed) {
                    Message(
                        stringResource(Res.string.load_failed),
                        stringResource(if (webNotice) Res.string.load_failed_web else Res.string.load_failed_help),
                    )
                } else {
                    CircularProgressIndicator(color = extraColors.onBar)
                }
            }
        }
        return
    }

    val focus = LocalFocusManager.current
    var typing by remember { mutableStateOf(false) }
    var asLines by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(chosen.query.isBlank()) { if (chosen.query.isBlank()) asLines = false } // The next search starts with cards.
    val searchFocus = remember { FocusRequester() }
    val room = roomOfLibrary()
    // What nobody can collect has no sets to choose, so it needs nothing at the side.
    val isNpcs = index.places.isNotEmpty()
    val computer = room == Room.COMPUTER && !isNpcs

    /** Opens a sheet and puts the keyboard away, so it doesn't come back when the sheet closes. */
    fun open(which: Sheet) {
        focus.clearFocus()
        sheet = which
    }

    val short = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } < SHORT
    val page = lastPage.takeIf(found.pages::contains) ?: ALL_CLASSES
    val keys =
        Modifier.libraryKeys(
            typing = typing,
            onSearch = { searchFocus.requestFocus() },
            onEscape = {
                if (sheet != null) {
                    sheet = null
                    true
                } else {
                    false
                }
            },
            focus = focus,
        )
    val pages: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier.imePadding()) {
            Header(
                index,
                found,
                page,
                grid,
                short,
                model,
                onSets = { open(Sheet.SETS) },
                onSettings = onSettings,
                showSettings = showSettings,
                searchFocus = searchFocus,
                onTyping = { typing = it },
                setOpens = !computer && !isNpcs,
            )
            // Another set has other pages, so it starts with a new pager.
            val classPages = found.pages
            key(found.choice.setId, classPages) {
                val pager = rememberPagerState(classPages.indexOf(page)) { classPages.size }
                val scope = rememberCoroutineScope()
                val turnTo = { to: Int ->
                    scope.launch { pager.animateScrollToPage(to) }
                    Unit
                }
                val known by rememberUpdatedState(page)
                LaunchedEffect(pager) {
                    snapshotFlow { classPages[pager.settledPage] }.collect { if (it != known) model.choosePage(it) }
                }
                if (classPages.size > 1) ClassTabs(index, classPages, pager.targetPage, short, turnTo)
                if (isNpcs) {
                    NpcChips(index, found, model, onSort = { open(Sheet.SORT) })
                } else if (!computer) {
                    Chips(chosen, onSort = { open(Sheet.SORT) }, onFilter = { open(Sheet.FILTERS) })
                }
                HorizontalPager(pager, Modifier.weight(1f)) {
                    if (isNpcs && classPages[it] == ALL_CLASSES && chosen.query.isBlank() && chosen.filters.isEmpty) {
                        Places(index, room, webNotice, below) { place -> turnTo(classPages.indexOf(place.id)) }
                        return@HorizontalPager
                    }
                    Cards(
                        index,
                        found,
                        classPages[it],
                        grid,
                        details,
                        room,
                        onCard = { card, place ->
                            focus.clearFocus() // The keyboard would hide where the card lands.
                            onCard(card, place)
                        },
                        isFlying,
                        webNotice = webNotice,
                        below = below,
                        wholeCard = wholeCard,
                        asLines = asLines,
                        onLines = { asLines = it },
                        onAllClasses = { turnTo(0) },
                        onAllCards = {
                            model.choosePage(ALL_CLASSES)
                            model.chooseSet(ALL_CARDS)
                        },
                    )
                }
            }
        }
    }
    // The cards stay the same ones when the side goes away, so they don't lose their place.
    Row(Modifier.fillMaxSize().then(keys)) {
        if (computer) LibrarySide(index, chosen, found.count(page), model)
        pages(Modifier.weight(1f).fillMaxHeight())
    }

    if (!computer) {
        when (sheet) {
            Sheet.SETS ->
                SetSheet(index, chosen.setId, onDismiss = { sheet = null }) {
                    model.chooseSet(it)
                    sheet = null
                }
            Sheet.SORT ->
                SortSheet(chosen.sort, onDismiss = { sheet = null }, offered = Sort.entries) {
                    model.sort(it)
                    sheet = null
                }
            Sheet.FILTERS ->
                FilterSheet(
                    chosen.filters,
                    count = found.count(page),
                    onChange = model::filter,
                    onDismiss = { sheet = null },
                )
            null -> {}
        }
    }
}

@Composable
private fun Header(
    index: CardIndex,
    results: Results,
    page: String,
    grid: Boolean,
    short: Boolean,
    model: LibraryModel,
    onSets: () -> Unit,
    onSettings: () -> Unit,
    showSettings: Boolean,
    searchFocus: FocusRequester,
    onTyping: (Boolean) -> Unit,
    setOpens: Boolean,
) {
    val setId = results.choice.setId
    // Counted once, not again for every letter typed.
    val total = remember(index, setId, page) { index.count(setId, page) }
    val hint =
        if (index.places.isNotEmpty()) {
            if (page == ALL_CLASSES) stringResource(Res.string.search_npcs, formatNumber(total)) else stringResource(Res.string.search_place, index.pageName(page))
        } else if (page == ALL_CLASSES) {
            stringResource(Res.string.search_cards, formatNumber(total))
        } else {
            pluralStringResource(Res.plurals.search_class, total, formatNumber(total), className(page))
        }
    Surface(color = extraColors.bar, contentColor = extraColors.onBar) {
        Column(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(bottom = if (results.pages.size > 1) 4.dp else 16.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 4.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SetName(index.set(setId)?.name ?: stringResource(if (index.places.isEmpty()) Res.string.all_cards else Res.string.npcs), onSets, Modifier.weight(1f), opens = setOpens)
                if (short) SearchField(results.choice.query, hint, Modifier.weight(1f), model::search, searchFocus, onTyping)
                IconButton(onClick = { model.showGrid(!grid) }) {
                    Icon(
                        painterResource(if (grid) Res.drawable.ic_list else Res.drawable.ic_grid),
                        stringResource(if (grid) Res.string.show_list else Res.string.show_grid),
                    )
                }
                if (showSettings) {
                    IconButton(onClick = onSettings) {
                        Icon(painterResource(Res.drawable.ic_settings), stringResource(Res.string.settings))
                    }
                }
            }
            if (!short) {
                SearchField(results.choice.query, hint, Modifier.fillMaxWidth().padding(horizontal = 16.dp), model::search, searchFocus, onTyping)
            }
        }
    }
}

@Composable
private fun SetName(
    name: String,
    onClick: () -> Unit,
    modifier: Modifier,
    opens: Boolean,
) {
    val description = stringResource(Res.string.change_set, name)
    Box(modifier) {
        Row(
            Modifier
                .clip(RoundedCornerShape(12.dp))
                .then(if (opens) Modifier.clickable(onClick = onClick) else Modifier)
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp)
                .clearAndSetSemantics {
                    heading()
                    contentDescription = description
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Long set names shrink before they are cut off.
            BasicText(
                name,
                Modifier.weight(1f, fill = false),
                style =
                    MaterialTheme.typography.headlineSmall.copy(
                        color = extraColors.onBar,
                        fontWeight = FontWeight.Medium,
                    ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 17.sp, maxFontSize = 24.sp, stepSize = 0.5.sp),
            )
            if (opens) Icon(painterResource(Res.drawable.ic_expand), null, Modifier.size(28.dp))
        }
    }
}

@Composable
internal fun SearchField(
    query: String,
    hint: String,
    modifier: Modifier,
    onChange: (String) -> Unit,
    focusRequester: FocusRequester,
    onTyping: (Boolean) -> Unit,
    canClear: Boolean = true,
) {
    val focus = LocalFocusManager.current
    // Typing shows at once. The search itself follows a moment later on another thread.
    // The view model keeps the query, so this must not be saved a second time here.
    // The value keeps its own selection. A plain string used to crash when everything was selected and then typed over.
    var field by remember { mutableStateOf(TextFieldValue(query)) }
    LaunchedEffect(query) {
        if (field.text != query) field = TextFieldValue(query, TextRange(query.length))
    }
    val change = { next: TextFieldValue ->
        val end = next.text.length
        val safe =
            if (next.selection.min < 0 || next.selection.max > end) {
                next.copy(selection = TextRange(end.coerceAtLeast(0)))
            } else {
                next
            }
        field = safe
        onChange(safe.text)
    }
    TextField(
        value = field,
        onValueChange = change,
        modifier =
            modifier
                .focusRequester(focusRequester)
                .onFocusChanged { onTyping(it.isFocused) },
        placeholder = { Text(hint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(painterResource(Res.drawable.ic_search), null) },
        trailingIcon = {
            if (canClear && field.text.isNotEmpty()) {
                IconButton(onClick = { change(TextFieldValue("")) }) {
                    Icon(painterResource(Res.drawable.ic_close), stringResource(Res.string.clear_search))
                }
            }
        },
        singleLine = true,
        shape = CircleShape,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        colors =
            TextFieldDefaults.colors(
                focusedContainerColor = extraColors.field,
                unfocusedContainerColor = extraColors.field,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
    )
}

@Composable
private fun Chips(
    choice: Choice,
    onSort: () -> Unit,
    onFilter: () -> Unit,
) {
    val filters = choice.filters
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
            label = { Text(stringResource(choice.sort.label), maxLines = 1) },
            leadingIcon = { Icon(painterResource(Res.drawable.ic_sort), stringResource(Res.string.sort), Modifier.size(18.dp)) },
        )
        VerticalDivider(Modifier.height(24.dp))
        Chip(stringResource(Res.string.mana), filters.costs.sorted().map(::costLabel), onFilter)
        Chip(stringResource(Res.string.filter_type), filters.types.map { Names.of(Names.types, it) }, onFilter)
        Chip(stringResource(Res.string.filter_rarity), filters.rarities.map { Names.of(Names.rarities, it) }, onFilter)
    }
}

@Composable
private fun Chip(
    name: String,
    chosen: List<String>,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = chosen.isNotEmpty(),
        onClick = onClick,
        label = { Text(if (chosen.isEmpty()) name else "$name: ${chosen.joinToString()}", maxLines = 1) },
        trailingIcon = { Icon(painterResource(Res.drawable.ic_expand), null, Modifier.size(18.dp)) },
    )
}

/** One page of cards: those of a class, or of all classes with a heading for each. */
@Composable
private fun Cards(
    index: CardIndex,
    results: Results,
    page: String,
    grid: Boolean,
    details: Boolean,
    room: Room,
    onCard: (Card, Rect?) -> Unit,
    isFlying: (Card) -> Boolean,
    webNotice: Boolean,
    below: Dp,
    wholeCard: WholeCardMaker?,
    asLines: Boolean,
    onLines: (Boolean) -> Unit,
    onAllClasses: () -> Unit,
    onAllCards: () -> Unit,
) {
    val cards = results.cards(page)
    val lines = remember(results, page) { results.lines(page) }
    if (cards.isEmpty() && lines == null) return // It may still turn out that a card says it.
    if (cards.isEmpty() && lines.isNullOrEmpty()) {
        NoCards(index, results, page, webNotice, below, onAllClasses, onAllCards)
        return
    }
    if (!lines.isNullOrEmpty() && (asLines || cards.isEmpty())) {
        Lines(index, lines, results.choice, cards.size, room, webNotice, below, onCards = { onLines(false) }) { onCard(it, null) }
        return
    }
    // Other results start at the top, but the place is kept when coming back from a card or another page.
    val scroll = key(results.choice.toString()) { rememberLazyGridState() }
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    // It is there before the lines are. The grid stays with the card at the top, so what comes in above it can't be seen.
    val hasFound = lines == null || lines.isNotEmpty()
    KeepOpenCardInSight(cards, scroll, before = if (hasFound) 1 else 0)
    val wide: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
    // The pictures of whole cards have some room around the card already.
    val gap = if (grid && details) 4.dp else 12.dp
    val side = if (grid && details) 8.dp else 16.dp
    LazyVerticalGrid(
        columns = libraryColumns(grid, room),
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        state = scroll,
        contentPadding = PaddingValues(start = side, end = side, bottom = bottom + below + 24.dp),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalArrangement = Arrangement.spacedBy(if (grid) gap else 3.dp),
    ) {
        if (hasFound) {
            item(key = "found", span = wide, contentType = "found") { Found(cards.size, lines?.size, asLines = false) { onLines(it) } }
        }
        items(
            cards,
            key = { card -> card.id },
            contentType = { grid },
        ) { card ->
            val art = LocalHearthsounds.current.artUrl(index, card.id)
            val stat = results.choice.sort.stat ?: Stat.MANA
            val open = { place: Rect? -> onCard(card, place) }
            Box(Modifier.ifOpen(card), propagateMinConstraints = true) {
                when {
                    !grid -> CardRow(card, art, stat, details, open)
                    details && wholeCard != null && card.isBoss -> Named(card.name) { wholeCard(card, index, open) { isFlying(card) } }
                    details && wholeCard != null -> wholeCard(card, index, open) { isFlying(card) }
                    else -> CardTile(card, art, stat, onClick = { open(null) })
                }
            }
        }
        item(key = "notice", span = wide, contentType = "notice") { Notice(Modifier.padding(top = 24.dp), web = webNotice) }
    }
}

@Composable
private fun NoCards(
    index: CardIndex,
    results: Results,
    page: String,
    webNotice: Boolean,
    below: Dp,
    onAllClasses: () -> Unit,
    onAllCards: () -> Unit,
) {
    // It can scroll, because the keyboard may leave little room.
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = below),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Message(
            if (page == ALL_CLASSES) {
                stringResource(Res.string.no_matches)
            } else {
                stringResource(Res.string.no_class_matches, index.pageName(page))
            },
            stringResource(Res.string.no_matches_help),
        )
        if (results.count(ALL_CLASSES) > 0) {
            Button(onClick = onAllClasses) { Text(stringResource(if (index.places.isEmpty()) Res.string.look_in_all_classes else Res.string.look_everywhere)) }
        } else if (results.choice.setId != ALL_CARDS) {
            Button(onClick = onAllCards) { Text(stringResource(Res.string.search_all)) }
        }
        Notice(Modifier.padding(top = 32.dp, bottom = 16.dp), web = webNotice)
    }
}

@Composable
fun Message(
    title: String,
    help: String,
) {
    Column(
        Modifier.padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(help, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibrarySide(
    index: CardIndex,
    choice: Choice,
    count: Int,
    model: LibraryModel,
) {
    Column(
        Modifier
            .width(320.dp)
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Bottom))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SheetHeading(stringResource(Res.string.sort_by))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (sort in Sort.entries) {
                FilterChip(
                    selected = choice.sort == sort,
                    onClick = { model.sort(sort) },
                    label = { Text(stringResource(sort.label), maxLines = 1) },
                )
            }
        }
        FilterChoices(choice.filters, model::filter)
        SheetHeading(stringResource(Res.string.choose_a_set))
        SetsBlock(index, choice.setId, model::chooseSet)
        Text(
            if (count == 1) stringResource(Res.string.show_one_card) else stringResource(Res.string.show_cards, formatNumber(count)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
