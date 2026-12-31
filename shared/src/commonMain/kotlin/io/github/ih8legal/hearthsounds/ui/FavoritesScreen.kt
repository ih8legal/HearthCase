package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ih8legal.hearthsounds.cards.isBoss
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.FavoriteSound
import io.github.ih8legal.hearthsounds.data.SavedSound
import io.github.ih8legal.hearthsounds.data.Sort
import io.github.ih8legal.hearthsounds.data.SoundBoard
import io.github.ih8legal.hearthsounds.data.Stat
import io.github.ih8legal.hearthsounds.data.find
import io.github.ih8legal.hearthsounds.data.hasOthersThan
import io.github.ih8legal.hearthsounds.data.home
import io.github.ih8legal.hearthsounds.data.matches
import io.github.ih8legal.hearthsounds.data.sorted
import io.github.ih8legal.hearthsounds.platform.LocalHearthsounds
import io.github.ih8legal.hearthsounds.resources.Res
import io.github.ih8legal.hearthsounds.resources.all_sounds
import io.github.ih8legal.hearthsounds.resources.cards
import io.github.ih8legal.hearthsounds.resources.clear_search
import io.github.ih8legal.hearthsounds.resources.dots_of_a_sound
import io.github.ih8legal.hearthsounds.resources.edit_board
import io.github.ih8legal.hearthsounds.resources.empty_board
import io.github.ih8legal.hearthsounds.resources.empty_board_dots
import io.github.ih8legal.hearthsounds.resources.empty_board_help
import io.github.ih8legal.hearthsounds.resources.favorites
import io.github.ih8legal.hearthsounds.resources.hold_a_sound
import io.github.ih8legal.hearthsounds.resources.ic_add
import io.github.ih8legal.hearthsounds.resources.ic_close
import io.github.ih8legal.hearthsounds.resources.ic_edit
import io.github.ih8legal.hearthsounds.resources.ic_heart
import io.github.ih8legal.hearthsounds.resources.ic_more
import io.github.ih8legal.hearthsounds.resources.ic_retry
import io.github.ih8legal.hearthsounds.resources.ic_search
import io.github.ih8legal.hearthsounds.resources.ic_sort
import io.github.ih8legal.hearthsounds.resources.new_board
import io.github.ih8legal.hearthsounds.resources.no_favorite_cards
import io.github.ih8legal.hearthsounds.resources.no_favorite_cards_help
import io.github.ih8legal.hearthsounds.resources.no_favorite_matches
import io.github.ih8legal.hearthsounds.resources.no_favorite_sounds
import io.github.ih8legal.hearthsounds.resources.no_favorite_sounds_help
import io.github.ih8legal.hearthsounds.resources.no_matches_help
import io.github.ih8legal.hearthsounds.resources.npcs_failed
import io.github.ih8legal.hearthsounds.resources.npcs_failed_help
import io.github.ih8legal.hearthsounds.resources.search_favorites
import io.github.ih8legal.hearthsounds.resources.sort
import io.github.ih8legal.hearthsounds.resources.sound_menu
import io.github.ih8legal.hearthsounds.resources.sounds
import io.github.ih8legal.hearthsounds.share.ShareRequest
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val SOUNDS = 0
private const val CARDS = 1
private const val KEY_SORT = "favorites-sort"
private val padShape = RoundedCornerShape(16.dp)

/**
 * What somebody has marked with a heart: the sounds as pads on boards, and the cards.
 *
 * @param npcState the list with what nobody can collect, if somebody needed it already
 * @param below how much the bar covers at the bottom
 * @param onBarBack brings that bar back, because a page can be too short to scroll
 */
@Composable
internal fun FavoritesScreen(
    index: CardIndex,
    npcState: IndexState?,
    details: Boolean,
    below: Dp,
    onBarBack: () -> Unit,
    onCard: (Card, Rect?) -> Unit,
    isFlying: (Card) -> Boolean,
    wholeCard: WholeCardMaker?,
) {
    val platform = LocalHearthsounds.current
    val marked by platform.favorites.marked.collectAsStateWithLifecycle()
    val npcs = (npcState as? IndexState.Ready)?.index
    // Some favorites may only be missing because their list isn't there yet, or can't be read.
    val missing = remember(index, marked) { marked.hasOthersThan(index) }
    val lack: (@Composable () -> Unit)? =
        when {
            !missing || npcs != null -> null
            npcState is IndexState.Failed -> {
                { Empty(stringResource(Res.string.npcs_failed), stringResource(Res.string.npcs_failed_help), below) }
            }
            else -> {
                { Box(Modifier.fillMaxSize().padding(bottom = below), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            }
        }
    val sounds = remember(index, npcs, marked.sounds) { index.find(marked.sounds, npcs) }
    val cards = remember(index, npcs, marked.cards) { marked.cards.asReversed().mapNotNull { index.card(it) ?: npcs?.card(it) } }
    var sort by remember { mutableStateOf(Sort.entries.find { it.name == platform.librarySettings.string(KEY_SORT) }) }
    var sorting by remember { mutableStateOf(false) }
    // Null while nobody searches.
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    var typing by remember { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    val focus = LocalFocusManager.current
    val pager = rememberPagerState { 2 }
    val scope = rememberCoroutineScope()
    LaunchedEffect(pager.settledPage) { onBarBack() }

    fun stopSearching() {
        query = null
        typing = false
    }

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .testTag("favorites")
            .libraryKeys(
                typing = typing,
                onSearch = { query = query.orEmpty() },
                onEscape = {
                    val searched = query != null
                    stopSearching()
                    searched
                },
                focus = focus,
            ),
    ) {
        Surface(color = extraColors.bar, contentColor = extraColors.onBar) {
            Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val words = query
                    if (words == null) {
                        Text(
                            stringResource(Res.string.favorites),
                            Modifier.weight(1f).semantics { heading() },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Medium,
                        )
                        IconButton(onClick = { query = "" }) {
                            Icon(painterResource(Res.drawable.ic_search), stringResource(Res.string.search_favorites))
                        }
                    } else {
                        SearchField(
                            words,
                            stringResource(Res.string.search_favorites),
                            Modifier.weight(1f),
                            { query = it },
                            searchFocus,
                            onTyping = { typing = it },
                            canClear = false,
                        )
                        LaunchedEffect(Unit) { searchFocus.requestFocus() }
                        IconButton(onClick = ::stopSearching) {
                            Icon(painterResource(Res.drawable.ic_close), stringResource(Res.string.clear_search))
                        }
                    }
                    // The sounds are in the person's own order.
                    if (pager.targetPage == CARDS) {
                        IconButton(onClick = { sorting = true }) {
                            Icon(painterResource(Res.drawable.ic_sort), stringResource(Res.string.sort))
                        }
                    }
                }
                Tabs(pager.targetPage, sounds.size, cards.size) { scope.launch { pager.animateScrollToPage(it) } }
            }
        }
        val words = query.orEmpty().trim()
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            if (page == SOUNDS) {
                SoundsPage({ it.home(index, npcs) }, sounds, marked.boards, words, below, lack, onBarBack) { onCard(it, null) }
            } else {
                val shown = remember(cards, words, sort) { (sort?.let { index.sorted(cards, npcs, it) } ?: cards).filter { it.matches(words) } }
                CardsPage({ it.home(index, npcs) }, shown, words, details, below, lack, sort?.stat ?: Stat.MANA, onCard, isFlying, wholeCard)
            }
        }
    }
    if (sorting) {
        SortSheet<Sort?>(sort, onDismiss = { sorting = false }, offered = listOf(null) + Sort.entries) {
            sort = it
            platform.librarySettings.putString(KEY_SORT, it?.name.orEmpty())
            sorting = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Tabs(
    chosen: Int,
    sounds: Int,
    cards: Int,
    onChoose: (Int) -> Unit,
) {
    PrimaryTabRow(
        chosen,
        containerColor = extraColors.bar,
        contentColor = extraColors.onBar,
        indicator = {
            TabRowDefaults.PrimaryIndicator(
                Modifier.tabIndicatorOffset(chosen, matchContentSize = true),
                width = Dp.Unspecified,
                color = extraColors.gold,
            )
        },
        divider = {},
    ) {
        listOf(Res.string.sounds to sounds, Res.string.cards to cards).forEachIndexed { i, (name, count) ->
            Tab(
                selected = i == chosen,
                onClick = { onChoose(i) },
                text = { Text("${stringResource(name)} $count", style = MaterialTheme.typography.titleSmall, maxLines = 1) },
                selectedContentColor = extraColors.onBar,
                unselectedContentColor = extraColors.onBar.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun SoundsPage(
    indexOf: (Card) -> CardIndex,
    sounds: List<FavoriteSound>,
    boards: List<SoundBoard>,
    words: String,
    below: Dp,
    lack: (@Composable () -> Unit)?,
    onBarBack: () -> Unit,
    onOpen: (Card) -> Unit,
) {
    val platform = LocalHearthsounds.current
    val favorites = platform.favorites
    // Nobody thinks of holding something with a mouse, so there are dots to click.
    val withMouse = roomOfWindow() == Room.COMPUTER
    var boardId by rememberSaveable { mutableStateOf<Int?>(null) }
    val board = boards.find { it.id == boardId }
    var held by remember { mutableStateOf<SavedSound?>(null) }
    var naming by remember { mutableStateOf<Naming?>(null) }
    var sharing by remember { mutableStateOf<ShareRequest?>(null) }
    val onBoard = if (board == null) sounds else sounds.associateBy { it.saved }.let { all -> board.sounds.mapNotNull(all::get) }
    val shown = onBoard.filter { it.card.matches(words, it.sound.label) }

    Column(Modifier.fillMaxSize()) {
        // Without any sounds there is nothing to put on a board.
        if (sounds.isNotEmpty() || boards.isNotEmpty()) {
            BoardChips(
                boards,
                board,
                onChoose = {
                    boardId = it
                    onBarBack()
                },
                onEdit = { naming = Naming(board = it) },
                onNew = { naming = Naming() },
            )
        }
        if (shown.isEmpty()) {
            when {
                lack != null && words.isEmpty() -> lack()
                sounds.isEmpty() -> Empty(stringResource(Res.string.no_favorite_sounds), stringResource(Res.string.no_favorite_sounds_help), below, heart = true)
                onBoard.isEmpty() -> Empty(stringResource(Res.string.empty_board), stringResource(if (withMouse) Res.string.empty_board_dots else Res.string.empty_board_help), below)
                else -> Empty(stringResource(Res.string.no_favorite_matches), stringResource(Res.string.no_matches_help), below)
            }
        } else {
            LazyVerticalGrid(
                GridCells.Adaptive(if (roomOfLibrary() == Room.PHONE) 100.dp else 140.dp),
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomOf(below)),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(shown, key = { it.key }) { one ->
                    Pad(indexOf(one.card), one, Modifier.animateItem(), onHold = { held = one.saved })
                }
                item(key = "hint", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        stringResource(if (withMouse) Res.string.dots_of_a_sound else Res.string.hold_a_sound),
                        Modifier.padding(vertical = 12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }

    val one = sounds.find { it.saved == held }
    if (one != null) {
        SoundSheet(
            indexOf(one.card),
            one,
            boards,
            place = shown.indexOf(one),
            count = shown.size,
            onMove = { by -> favorites.move(one.saved, board?.id, by, shown.map { it.saved }) },
            onBoard = { favorites.toggle(one.saved, it) },
            onNewBoard = { naming = Naming(sound = one.saved) },
            onOpen = {
                held = null
                onOpen(one.card)
            },
            onShare = {
                held = null
                sharing = it
            },
            onRemove = {
                held = null
                favorites.toggle(one.saved)
            },
            onDismiss = { held = null },
        )
    }
    naming?.let { now ->
        BoardDialog(
            now.board,
            onDismiss = { naming = null },
            onSave = { name ->
                if (now.board != null) {
                    favorites.renameBoard(now.board.id, name)
                } else {
                    val new = favorites.addBoard(name)
                    if (new != null && now.sound != null) favorites.toggle(now.sound, new) else boardId = new
                }
                naming = null
            },
            onDelete = {
                now.board?.let { favorites.removeBoard(it.id) }
                boardId = null
                naming = null
            },
        )
    }
    sharing?.let { ShareSheet(it) { sharing = null } }
}

/** A board that gets a name: an old one, or a new one that [sound] goes on. */
private class Naming(
    val board: SoundBoard? = null,
    val sound: SavedSound? = null,
)

private val FavoriteSound.key get() = "pad ${saved.card} ${saved.group} ${saved.label} ${saved.files.joinToString()}"

@Composable
private fun BoardChips(
    boards: List<SoundBoard>,
    chosen: SoundBoard?,
    onChoose: (Int?) -> Unit,
    onEdit: (SoundBoard) -> Unit,
    onNew: () -> Unit,
) {
    val scroll = rememberScrollState()
    Row(
        Modifier
            .wheelScrolls(scroll)
            .horizontalScroll(scroll)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(chosen == null, { onChoose(null) }, { Text(stringResource(Res.string.all_sounds)) })
        for (board in boards) {
            val open = board.id == chosen?.id
            FilterChip(
                open,
                // The one that is open can be changed.
                { if (open) onEdit(board) else onChoose(board.id) },
                { Text(board.name, maxLines = 1) },
                trailingIcon =
                    if (open) {
                        { Icon(painterResource(Res.drawable.ic_edit), stringResource(Res.string.edit_board), Modifier.size(18.dp)) }
                    } else {
                        null
                    },
            )
        }
        IconButton(onClick = onNew) { Icon(painterResource(Res.drawable.ic_add), stringResource(Res.string.new_board)) }
    }
}

/** A sound as a button of a soundboard, with its card's art. */
@Composable
private fun Pad(
    index: CardIndex,
    one: FavoriteSound,
    modifier: Modifier,
    onHold: () -> Unit,
) {
    val tap = rememberSoundTap(one.key, one.sound, index)
    val gold = extraColors.gold
    val progress = tap.progress
    Box(
        modifier
            .fillMaxWidth()
            .height(116.dp)
            .clip(padShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(
                onClickLabel = tap.label,
                role = Role.Button,
                onLongClickLabel = stringResource(Res.string.sound_menu),
                onLongClick = onHold,
                onClick = tap.press,
            ).testTag("pad"),
    ) {
        Art(LocalHearthsounds.current.artUrl(index, one.card.id), Modifier.fillMaxSize())
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.25f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.85f)))
                .then(if (progress == null) Modifier else Modifier.border(3.dp, gold, padShape))
                .drawWithContent {
                    drawContent()
                    if (progress != null) drawRect(gold, Offset(0f, size.height - 6.dp.toPx()), Size(size.width * progress, 6.dp.toPx()))
                },
        )
        Column(Modifier.align(Alignment.BottomStart).padding(start = 10.dp, end = 10.dp, bottom = 10.dp)) {
            Text(
                one.sound.label,
                color = Color.White,
                fontSize = 15.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                one.card.name,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 12.sp,
                lineHeight = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        when {
            tap.isAwaited -> CircularProgressIndicator(Modifier.align(Alignment.Center).size(32.dp), color = gold, strokeWidth = 3.dp)
            tap.failed -> Icon(painterResource(Res.drawable.ic_retry), null, Modifier.align(Alignment.Center).size(32.dp), Color.White)
        }
        if (roomOfWindow() == Room.COMPUTER) {
            IconButton(onClick = onHold, Modifier.align(Alignment.TopEnd)) {
                Icon(painterResource(Res.drawable.ic_more), stringResource(Res.string.sound_menu), tint = Color.White)
            }
        }
    }
}

@Composable
private fun CardsPage(
    indexOf: (Card) -> CardIndex,
    cards: List<Card>,
    words: String,
    details: Boolean,
    below: Dp,
    lack: (@Composable () -> Unit)?,
    stat: Stat,
    onCard: (Card, Rect?) -> Unit,
    isFlying: (Card) -> Boolean,
    wholeCard: WholeCardMaker?,
) {
    if (cards.isEmpty()) {
        if (lack != null && words.isEmpty()) {
            lack()
        } else if (words.isEmpty()) {
            Empty(stringResource(Res.string.no_favorite_cards), stringResource(Res.string.no_favorite_cards_help), below, heart = true)
        } else {
            Empty(stringResource(Res.string.no_favorite_matches), stringResource(Res.string.no_matches_help), below)
        }
        return
    }
    // The pictures of whole cards have some room around the card already.
    val gap = if (details) 4.dp else 12.dp
    val side = if (details) 8.dp else 16.dp
    val scroll = rememberLazyGridState()
    KeepOpenCardInSight(cards, scroll)
    LazyVerticalGrid(
        libraryColumns(grid = true, roomOfLibrary()),
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
        scroll,
        contentPadding = PaddingValues(start = side, end = side, top = 12.dp, bottom = bottomOf(below)),
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        items(cards, key = { it.id }) { card ->
            Box(Modifier.animateItem().ifOpen(card)) {
                if (details && wholeCard != null && card.isBoss) {
                    Named(card.name) { wholeCard(card, indexOf(card), { onCard(card, it) }) { isFlying(card) } }
                } else if (details && wholeCard != null) {
                    wholeCard(card, indexOf(card), { onCard(card, it) }) { isFlying(card) }
                } else {
                    CardTile(card, LocalHearthsounds.current.artUrl(indexOf(card), card.id), stat, onClick = { onCard(card, null) })
                }
            }
        }
    }
}

@Composable
private fun bottomOf(below: Dp): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + below + 24.dp

/** It can scroll, because the keyboard may leave little room. */
@Composable
private fun Empty(
    title: String,
    help: String,
    below: Dp,
    heart: Boolean = false,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = below),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (heart) Icon(painterResource(Res.drawable.ic_heart), null, Modifier.size(56.dp), extraColors.heading)
        Message(title, help)
    }
}
