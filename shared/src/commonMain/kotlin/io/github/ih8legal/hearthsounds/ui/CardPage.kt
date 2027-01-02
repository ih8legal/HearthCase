package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ih8legal.hearthsounds.cards.belongingTo
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.CardSound
import io.github.ih8legal.hearthsounds.data.Voice
import io.github.ih8legal.hearthsounds.data.saved
import io.github.ih8legal.hearthsounds.data.words
import io.github.ih8legal.hearthsounds.platform.CardArtImage
import io.github.ih8legal.hearthsounds.platform.LocalHearthsounds
import io.github.ih8legal.hearthsounds.resources.Res
import io.github.ih8legal.hearthsounds.resources.about_this_card
import io.github.ih8legal.hearthsounds.resources.add_favorite
import io.github.ih8legal.hearthsounds.resources.back
import io.github.ih8legal.hearthsounds.resources.ic_back
import io.github.ih8legal.hearthsounds.resources.ic_heart
import io.github.ih8legal.hearthsounds.resources.ic_heart_filled
import io.github.ih8legal.hearthsounds.resources.no_sounds
import io.github.ih8legal.hearthsounds.resources.remove_favorite
import io.github.ih8legal.hearthsounds.resources.sounds
import io.github.ih8legal.hearthsounds.resources.view_art
import io.github.ih8legal.hearthsounds.share.ShareRequest
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import io.github.ih8legal.hearthsounds.resources.close
import io.github.ih8legal.hearthsounds.resources.ic_close

private const val FEW_SOUNDS = 6
private val widest = 640.dp

/**
 * The one card page, in the app and on the website.
 *
 * @param picture draws one view. The second value is false while that view is off to the side.
 * @param overlay is in front of the board. It gets whether the page goes on below that, which it can also cover a bit of.
 * @param nudge and [quake] are the landing, which only the app has so far
 */
@Composable
fun CardPage(
    index: CardIndex,
    card: Card,
    details: Boolean,
    onBack: () -> Unit,
    onPicture: (CardView) -> Unit = {},
    /** Opens the page of a card that belongs to this one. It also gets where that is on the whole screen now. */
    onCard: (Card, Rect?) -> Unit = { _, _ -> },
    views: List<CardView> = card.views(details),
    pagingEnabled: Boolean = true,
    nudge: Offset = Offset.Zero,
    quake: Float = 0f,
    backdrop: (@Composable () -> Unit)? = null,
    overlay: (@Composable (goesOn: Boolean) -> Unit)? = null,
    picture: @Composable (CardView, Boolean) -> Unit = { _, _ ->
        val platform = LocalHearthsounds.current
        CardArtImage(
            platform.artUrl(index, card.id),
            Modifier
                .fillMaxSize()
                .clickable(onClickLabel = stringResource(Res.string.view_art)) { onPicture(CardView.ART) },
            ContentScale.Crop,
            thumbnail = false,
        )
    },
    webNotice: Boolean = false,
    /** Whether it is open next to the library. Then it looks like on a phone, and can be closed. */
    isBeside: Boolean = false,
    /** A name the website's screenshots look for. The phone does not use one. */
    pageTag: String? = null,
) {
    var sharing by remember(card.id) { mutableStateOf<ShareRequest?>(null) }
    val platform = LocalHearthsounds.current
    val artUrl = platform.artUrl(index, card.id)
    val marked by platform.favorites.marked.collectAsStateWithLifecycle()
    val mine by platform.corrections.mine.collectAsStateWithLifecycle()
    var held by remember(card.id) { mutableStateOf<Voice?>(null) }
    val pager = rememberPagerState { views.size }
    val scope = rememberCoroutineScope()
    // The next card's sound may have started by the time this page is gone.
    var hasMovedOn by remember(card.id) { mutableStateOf(false) }
    DisposableEffect(card.id) { onDispose { if (!hasMovedOn) platform.soundPlayback.stop() } }
    val others = remember(index, card) { index.belongingTo(card) }
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val scroll = rememberLazyListState()
    val computer = !isBeside && roomOfWindow() == Room.COMPUTER
    // Signature art is as tall as a short computer window, so the chips that were just pressed start below it.
    var chipsBottom by remember { mutableFloatStateOf(0f) }
    val windowHeightPx = LocalWindowInfo.current.containerSize.height.toFloat()
    val shownView = views.getOrNull(pager.settledPage)
    if (!computer) {
        LaunchedEffect(chipsBottom, windowHeightPx, shownView) {
            if (shownView != CardView.SIGNATURE_ART) return@LaunchedEffect
            val hidden = chipsBottom - windowHeightPx
            if (hidden > 1f) scroll.animateScrollBy(hidden + 16f)
        }
    }
    val keys =
        Modifier.cardKeys(
            enabled = sharing == null && held == null,
            onBack = onBack,
            onView = { scope.launch { pager.animateScrollToPage(it) } },
            view = pager.currentPage,
            last = views.lastIndex,
        )
    // Keys only go to what has the focus. Next to the library, that would still be nothing after a click on a card.
    val focus = remember { FocusRequester() }
    if (isBeside) LaunchedEffect(Unit) { focus.requestFocus() }
    fun androidx.compose.foundation.lazy.LazyListScope.facts(withChips: Boolean) {
        if (withChips && views.size > 1) {
            item(contentType = "views") {
                ViewChips(card, views, pager.targetPage) { scope.launch { pager.animateScrollToPage(it) } }
            }
        }
        item(contentType = "title") { Title(card, details) }
        if (others.isNotEmpty()) {
            item(contentType = "belonging") {
                Belonging(index, card, others, details) { other, place ->
                    platform.soundPlayback.stop()
                    hasMovedOn = true
                    onCard(other, place)
                }
            }
        }
        if (card.sounds.isEmpty()) {
            item(contentType = "heading") { Heading(stringResource(Res.string.sounds)) }
            item(contentType = "note") {
                Text(
                    stringResource(Res.string.no_sounds),
                    Modifier.padding(horizontal = 20.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        val groups = card.sounds.groupBy { it.group }.entries
        val toCheck = groups.find { (_, sounds) -> sounds.any { index.toCheck(it) != null } }
        for ((group, sounds) in groups) {
            item(contentType = "heading") { Heading(index.groups.getOrNull(group) ?: stringResource(Res.string.sounds)) }
            if (group == toCheck?.key) item(contentType = "help") { HelpFix(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp)) }
            itemsIndexed(sounds, contentType = { _, _ -> "sound" }) { i, sound ->
                SoundRow(
                    key = card.keyOf(sound),
                    sound = sound,
                    index = index,
                    words = remember(index, sound, mine) { index.words(sound, mine) },
                    small = card.sounds.size > FEW_SOUNDS,
                    shape = RoundedCornerShape(
                        topStart = if (i == 0) 20.dp else 6.dp,
                        topEnd = if (i == 0) 20.dp else 6.dp,
                        bottomStart = if (i == sounds.lastIndex) 20.dp else 6.dp,
                        bottomEnd = if (i == sounds.lastIndex) 20.dp else 6.dp,
                    ),
                    loved = marked.saved(card, sound) != null,
                    onLove = { platform.favorites.toggle(marked.saved(card, sound) ?: card.saved(sound)) },
                    onShare = {
                        sharing =
                            ShareRequest(card.name, sound.label, artUrl, it) {
                                platform.soundRepository.load(sound, index).getOrThrow()
                            }
                    },
                    onHold = index.toCheck(sound)?.let { file -> { held = Voice(card, sound, file) } },
                )
            }
        }
        item(contentType = "heading") { Heading(stringResource(Res.string.about_this_card)) }
        item(contentType = "facts") { Facts(index, card, details) }
        item(contentType = "notice") { Notice(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp), web = webNotice) }
    }
    if (computer) {
        // As tall as the window, and never so wide that the facts have nowhere to sit.
        val pane = (windowHeight() * 0.78f).coerceAtMost(windowWidth() * 0.56f).coerceIn(240.dp, (windowWidth() - 320.dp).coerceAtLeast(240.dp))
        Row(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .then(keys)
                .testTag(pageTag ?: "card-page"),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .width(pane)
                    .graphicsLayer {
                        translationX = nudge.x.dp.toPx()
                        translationY = nudge.y.dp.toPx()
                        scaleX = 1 + 2 * quake.dp.toPx() / size.width
                        scaleY = scaleX
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    }
                    .wheelScrolls(scroll),
            ) {
                Box(Modifier.fillMaxSize().testTag("picture")) {
                    backdrop?.invoke()
                    HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = pagingEnabled) { page ->
                        val view = views[page]
                        val onScreen by remember(pager, page) {
                            derivedStateOf { pager.layoutInfo.visiblePagesInfo.any { it.index == page } }
                        }
                        picture(view, onScreen)
                    }
                    overlay?.invoke(false)
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent))),
                )
                RoundButton(
                    Res.drawable.ic_back,
                    stringResource(Res.string.back),
                    onBack,
                    Modifier.align(Alignment.TopStart).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).padding(8.dp),
                )
                HeartButton(
                    card,
                    loved = card.id in marked.cards,
                    Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).padding(8.dp),
                )
            }
            LazyColumn(
                Modifier.weight(1f).fillMaxHeight(),
                state = scroll,
                contentPadding = PaddingValues(bottom = bottom + 24.dp),
            ) { facts(withChips = true) }
        }
    } else Box(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .then(keys)
            .then(if (isBeside) Modifier.focusRequester(focus).focusable() else Modifier)
            .testTag(pageTag ?: "card-page"),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            Modifier.widthIn(max = widest).fillMaxSize().graphicsLayer {
                translationX = nudge.x.dp.toPx()
                translationY = nudge.y.dp.toPx()
                scaleX = 1 + 2 * quake.dp.toPx() / size.width
                scaleY = scaleX
                transformOrigin = TransformOrigin(0.5f, size.width / WHOLE_ART / 2 / size.height)
            },
            state = scroll,
            contentPadding = PaddingValues(bottom = bottom + 24.dp),
        ) {
            item(contentType = "picture") {
                // What flies over the board is in front of everything that comes below it.
                Box(Modifier.zIndex(1f).letsTouchesThrough().testTag("picture").fillMaxWidth().fitting(views, pager)) {
                    Box(Modifier.fillMaxSize().clip(boardShape)) {
                        backdrop?.invoke()
                        HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = pagingEnabled) { page ->
                            val view = views[page]
                            val onScreen by remember(pager, page) {
                                derivedStateOf { pager.layoutInfo.visiblePagesInfo.any { it.index == page } }
                            }
                            picture(view, onScreen)
                        }
                    }
                    overlay?.invoke(true)
                }
            }
            if (views.size > 1) {
                item(contentType = "views") {
                    ViewChips(
                        card,
                        views,
                        pager.targetPage,
                        Modifier.onPlaced { chipsBottom = it.positionInRoot().y + it.size.height },
                    ) { scope.launch { pager.animateScrollToPage(it) } }
                }
            }
            facts(withChips = false)
        }
        ClockShade(scroll)
        RoundButton(
            if (isBeside) Res.drawable.ic_close else Res.drawable.ic_back,
            stringResource(if (isBeside) Res.string.close else Res.string.back),
            onBack,
            Modifier.align(Alignment.TopStart).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).padding(8.dp),
        )
        HeartButton(
            card,
            loved = card.id in marked.cards,
            Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)).padding(8.dp),
        )
    }
    held?.let { voice -> WordsSheet(index, voice, onDismiss = { held = null }) }
    sharing?.let { ShareSheet(it) { sharing = null } }
}

@Composable
private fun HeartButton(
    card: Card,
    loved: Boolean,
    modifier: Modifier,
) {
    val favorites = LocalHearthsounds.current.favorites
    RoundButton(
        if (loved) Res.drawable.ic_heart_filled else Res.drawable.ic_heart,
        stringResource(if (loved) Res.string.remove_favorite else Res.string.add_favorite, card.name),
        { favorites.toggle(card) },
        modifier,
        tint = if (loved) extraColors.heading else Color.Unspecified,
    )
}


@Composable
private fun ClockShade(scroll: LazyListState) {
    val pictureIsGone by remember(scroll) { derivedStateOf { scroll.firstVisibleItemIndex > 0 } }
    if (pictureIsGone) {
        Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(extraColors.bar))
    } else {
        Box(
            Modifier
                .widthIn(max = widest)
                .fillMaxWidth()
                .height(80.dp)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent))),
        )
    }
}

@Composable
private fun ViewChips(
    card: Card,
    views: List<CardView>,
    chosen: Int,
    modifier: Modifier = Modifier,
    onChoose: (Int) -> Unit,
) {
    val scroll = rememberScrollState()
    val side = with(LocalDensity.current) { 20.dp.toPx() }
    val middles = remember { FloatArray(CardView.entries.size) }
    LaunchedEffect(chosen) { scroll.animateScrollTo((side + middles[chosen] - scroll.viewportSize / 2f).roundToInt()) }
    Row(
        modifier.wheelScrolls(scroll).fillMaxWidth().horizontalScroll(scroll).padding(start = 20.dp, end = 20.dp, top = 12.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        views.forEachIndexed { i, view ->
            FilterChip(
                selected = i == chosen,
                onClick = { onChoose(i) },
                label = { Text(stringResource(card.nameOf(view)), maxLines = 1) },
                modifier = Modifier.onPlaced { middles[i] = it.boundsInParent().center.x },
            )
        }
    }
}

@Composable
private fun Title(
    card: Card,
    details: Boolean,
) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            card.name,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Medium,
        )
        if (details) {
            Numbers(listOfNotNull(card.mana(), card.strength(), card.endurance()))
            card.plainText?.let {
                Text(cardText(it), Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
        val flavor = card.flavor
        if (!flavor.isNullOrBlank()) {
            Text(
                flavor,
                style = MaterialTheme.typography.bodyLarge,
                fontStyle = FontStyle.Italic,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Numbers(numbers: List<Pair<NumberKind, Int>>) {
    if (numbers.isEmpty()) return
    FlowRow(
        Modifier.padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (number in numbers) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                NumberBadge(number, size = 36.dp)
                Text(
                    stringResource(number.first.label),
                    Modifier.clearAndSetSemantics {},
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun Heading(text: String) {
    Text(
        text,
        Modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp).semantics { heading() },
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        color = extraColors.heading,
    )
}
