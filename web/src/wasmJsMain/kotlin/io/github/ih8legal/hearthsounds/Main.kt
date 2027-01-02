@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.ih8legal.hearthsounds

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.ih8legal.hearthsounds.audio.BrowserThuds
import io.github.ih8legal.hearthsounds.landing.Landing
import io.github.ih8legal.hearthsounds.entrances.BrowserEntrances
import io.github.ih8legal.hearthsounds.ui.BrowserEntranceOnBoard
import io.github.ih8legal.hearthsounds.ui.EntranceCheckScreen
import io.github.ih8legal.hearthsounds.ui.OwnEntrance
import io.github.ih8legal.hearthsounds.ui.OwnMaker
import io.github.ih8legal.hearthsounds.ui.makeOwnEntrance
import io.github.ih8legal.hearthsounds.ui.shadedBy
import io.github.ih8legal.hearthsounds.ui.Arrival
import io.github.ih8legal.hearthsounds.ui.Board
import io.github.ih8legal.hearthsounds.ui.BoardPicture
import io.github.ih8legal.hearthsounds.cards.boardLook
import io.github.ih8legal.hearthsounds.cards.Seat
import io.github.ih8legal.hearthsounds.cards.seat
import io.github.ih8legal.hearthsounds.cards.standing
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.ih8legal.hearthsounds.ui.BrowserFlightCard
import io.github.ih8legal.hearthsounds.ui.BrowserToken
import io.github.ih8legal.hearthsounds.ui.FlyingCard
import io.github.ih8legal.hearthsounds.ui.browserAsksForLessMotion
import io.github.ih8legal.hearthsounds.ui.hasOpener
import io.github.ih8legal.hearthsounds.ui.landOnPage
import io.github.ih8legal.hearthsounds.ui.playCardEntrance
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeViewport
import io.github.ih8legal.hearthsounds.art.BrowserArtStore
import io.github.ih8legal.hearthsounds.cards.BrowserCards
import io.github.ih8legal.hearthsounds.cards.HoldPageGl
import io.github.ih8legal.hearthsounds.platform.BrowserHearthsoundsPlatform
import io.github.ih8legal.hearthsounds.platform.LocalHearthsounds
import io.github.ih8legal.hearthsounds.ui.AppTheme
import io.github.ih8legal.hearthsounds.models.BrowserDiamonds
import io.github.ih8legal.hearthsounds.ui.BrowserCardPicture
import io.github.ih8legal.hearthsounds.ui.DiamondCheckScreen
import io.github.ih8legal.hearthsounds.ui.BrowserFullArt
import io.github.ih8legal.hearthsounds.ui.BrowserLibraryModel
import io.github.ih8legal.hearthsounds.ui.BrowserWholeFull
import io.github.ih8legal.hearthsounds.ui.BrowserWholePicture
import io.github.ih8legal.hearthsounds.ui.BrowserWholeTile
import io.github.ih8legal.hearthsounds.ui.CardPage
import io.github.ih8legal.hearthsounds.ui.IndexState
import io.github.ih8legal.hearthsounds.ui.HomeScreen
import io.github.ih8legal.hearthsounds.ui.HomeTab
import io.github.ih8legal.hearthsounds.ui.Message
import io.github.ih8legal.hearthsounds.ui.Notice
import io.github.ih8legal.hearthsounds.ui.NpcScreen
import io.github.ih8legal.hearthsounds.ui.browserCanStore
import io.github.ih8legal.hearthsounds.data.ALL_CARDS
import io.github.ih8legal.hearthsounds.data.ALL_CLASSES
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.Filters
import io.github.ih8legal.hearthsounds.data.hasOthersThan
import io.github.ih8legal.hearthsounds.data.home
import io.github.ih8legal.hearthsounds.data.Sort
import io.github.ih8legal.hearthsounds.ui.Choice
import io.github.ih8legal.hearthsounds.ui.Opening
import io.github.ih8legal.hearthsounds.ui.SettingsScreen
import io.github.ih8legal.hearthsounds.ui.WelcomeScreen
import io.github.ih8legal.hearthsounds.ui.WordsScreen
import io.github.ih8legal.hearthsounds.ui.views
import io.github.ih8legal.hearthsounds.ui.CardView
import io.github.ih8legal.hearthsounds.resources.Res
import io.github.ih8legal.hearthsounds.resources.app_name
import io.github.ih8legal.hearthsounds.resources.back
import io.github.ih8legal.hearthsounds.resources.card_gone
import io.github.ih8legal.hearthsounds.resources.card_gone_help
import org.jetbrains.compose.resources.stringResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import androidx.compose.runtime.key
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.ui.LibraryAndCard
import io.github.ih8legal.hearthsounds.ui.Room
import io.github.ih8legal.hearthsounds.ui.roomOfWindow

@JsFun("() => window.location.hash")
private external fun currentHash(): String

@JsFun("(hash) => { if (window.location.hash !== hash) window.location.hash = hash; }")
private external fun navigateHash(hash: String)

@JsFun("(hash) => { if (window.location.hash === hash) return; history.replaceState(null, '', location.pathname + location.search + hash); }")
private external fun replaceHash(hash: String)

@JsFun("() => { history.back(); }")
private external fun goBack()

@JsFun("(s) => encodeURIComponent(s)")
private external fun encodePart(s: String): String

@JsFun("(s) => { try { return decodeURIComponent(s); } catch (_) { return s; } }")
private external fun decodePart(s: String): String

@JsFun("(title) => { document.title = title; }")
private external fun setPageTitle(title: String)

/** The same number as version.name. The website has no BuildConfig. */
private const val VERSION = "0.1.0"
private const val DAY = 10
/** Like in the app: if one thing can't be loaded, everything else goes on. A scope of Compose would stop the whole page. */
private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    ComposeViewport {
        AppTheme {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                BrowserApp()
            }
        }
    }
}

@Composable
private fun BrowserApp() {
    val platform = remember { BrowserHearthsoundsPlatform(scope) }
    val looks = remember { BrowserArtStore(scope) }
    val whole = remember { BrowserCards() }
    val diamonds = remember { BrowserDiamonds(whole) }
    val entrances = remember { BrowserEntrances(whole, scope = scope) }
    remember {
        // A card with its own entrance burns away on the board, the same as on the phone.
        makeOwnEntrance = OwnMaker { card -> if (card.scene != null) OwnEntrance() else null }
        true
    }
    val library = remember(platform) { BrowserLibraryModel(platform.cardList, platform.librarySettings, platform.corrections, scope) }
    val keepsNothing = remember { !browserCanStore() }
    val thuds = remember(platform) { BrowserThuds(platform.soundRepository) }
    var hash by remember { mutableStateOf(currentHash().ifEmpty { "#library" }) }
    var arrival by remember { mutableStateOf<Arrival?>(null) }
    var tab by remember { mutableStateOf(tabOf(hash) ?: HomeTab.CARDS) }
    val home = rememberSaveableStateHolder()
    // A card that somebody picks starts anew, even if it is the one that is open already.
    var visit by remember { mutableStateOf(0) }
    // Whether the full screen was opened on the card's page, and not with a link.
    var fromPage by remember { mutableStateOf(false) }
    LaunchedEffect(hash) { tabOf(hash)?.let { tab = it } }
    val state by library.index.collectAsState()
    val asked by library.details.collectAsState()
    val opening by library.opening.collectAsState()
    val index = (state as? IndexState.Ready)?.index
    val artRoute = hash.startsWith("#art/")
    val cardRoute = hash.startsWith("#card/") || artRoute
    val cardId =
        when {
            artRoute -> hash.removePrefix("#art/").substringBefore("/")
            hash.startsWith("#card/") -> hash.removePrefix("#card/").substringBefore("/")
            else -> null
        }

    // Most people come for the cards, so the list of NPCs waits until somebody wants one of them.
    var needsNpcs by remember { mutableStateOf(false) }
    val marked by platform.favorites.marked.collectAsState()
    LaunchedEffect(tab, index, cardId, marked) {
        val isMissing = index != null && (cardId?.let { index.card(it) == null } == true || (tab == HomeTab.FAVORITES && marked.hasOthersThan(index)))
        if (tab == HomeTab.NPCS || isMissing) needsNpcs = true
    }
    val npcs = if (needsNpcs) remember(platform) { BrowserLibraryModel(platform.npcList, platform.librarySettings, platform.corrections, scope, "npcs-") } else null
    val npcState = npcs?.index?.collectAsState()?.value
    val npcIndex = (npcState as? IndexState.Ready)?.index

    /** Back to the cards, the NPCs or the favorites, wherever somebody came from. */
    fun backToLibrary() {
        val next =
            when (tab) {
                HomeTab.FAVORITES -> FAVORITES
                HomeTab.NPCS -> npcs?.address(NPCS) ?: NPCS
                HomeTab.CARDS -> library.address(LIBRARY)
            }
        navigateHash(next)
        hash = next
    }

    LaunchedEffect(Unit) {
        if (currentHash().isEmpty()) navigateHash("#library")
        while (isActive) {
            delay(120)
            // Compare with the page that is shown, not with the last address we noticed. Otherwise a quick
            // back can return the address to where it was and this loop never follows it.
            val next = currentHash().ifEmpty { "#library" }
            if (next != hash) hash = next
        }
    }

    AddressOf(library, LIBRARY, hash) { hash = it }
    if (npcs != null) AddressOf(npcs, NPCS, hash) { hash = it }
    val details = asked == true
    val slams = details && opening.slams && !browserAsksForLessMotion()
    val card = cardId?.let { index?.card(it) ?: npcIndex?.card(it) }
    /** The list that the card is in. */
    val itsIndex = index?.let { card?.home(it, npcIndex) }
    LaunchedEffect(artRoute) { if (!artRoute) fromPage = false }
    val artView = hash.removePrefix("#art/").substringAfter("/", "")

    val name = stringResource(Res.string.app_name)
    LaunchedEffect(card?.id, name) {
        setPageTitle(card?.let { "${it.name} · $name" } ?: name)
    }
    LaunchedEffect(index?.frames, slams) {
        val loaded = index ?: return@LaunchedEffect
        if (!slams) return@LaunchedEffect
        runCatching { whole.dust(loaded) }
        runCatching { whole.cracks(loaded) }
        runCatching { whole.doors(loaded) }
        for (landing in Landing.entries) runCatching { thuds.prepare(landing, loaded) }
    }

    // With the first question still open there is no library yet that a card could be next to.
    val besides = asked != null && roomOfWindow() == Room.COMPUTER

    /** Opens a card's page. With a [place], it flies there from that. */
    fun open(
        chosen: Card,
        place: Rect?,
        replaces: Boolean,
    ) {
        // The click is the gesture the browser needs before any sound. A link to a card is not one.
        platform.soundPlayback.unlock()
        arrival = Arrival(chosen, place.takeIf { slams }, waits = opening.sounds && chosen.hasOpener, hasBoard = true)
        visit++
        val route = "#card/${chosen.id}"
        if (replaces) replaceHash(route) else navigateHash(route)
        hash = route
    }

    val onlyPage: @Composable (Card, CardIndex) -> Unit = { card, index ->
        // Its views and its place are still the same after a look at the full screen.
        home.SaveableStateProvider("card ${card.id} $visit") {
            key(card.id, visit) {
                val offered = card.webViews(details)
                val here = arrival?.takeIf { it.card.id == card.id }
                var board by remember(card, index.frames) { mutableStateOf<BoardPicture?>(null) }
                LaunchedEffect(card, index.frames) {
                    val seat = card.seat
                    val around = seat?.let { runCatching { whole.seat(card.set, it, index) }.getOrNull() }
                    val ground = around ?: runCatching { whole.board(card.set, index) }.getOrNull()
                    if (ground != null) board = BoardPicture(ground, seat.takeIf { around != null })
                    here?.hasGround = true
                }
                val standing = remember(card, index) { index.standing(card) }
                var far by remember(card, index.frames) { mutableStateOf<ImageBitmap?>(null) }
                if (here?.own != null && card.seat == Seat.HERO) {
                    LaunchedEffect(card, index.frames) { far = runCatching { whole.wholeBoard(card.set, index) }.getOrNull() }
                }
                if (here != null) {
                    LaunchedEffect(here) { here.landOnPage(whole, index) }
                    if (details && opening.sounds) {
                        LaunchedEffect(here) { playCardEntrance(here, index, platform.soundRepository, platform.soundPlayback, thuds) }
                    }
                    DisposableEffect(here) { onDispose { if (arrival === here) arrival = null } }
                }
                CardPage(
                    index,
                    card,
                    details = details,
                    onBack = { backToLibrary() },
                    // The browser's back returns to this card then.
                    onCard = { other, place -> open(other, place, replaces = false) },
                    // Diamond cards are drawn with the same scene painter as the phone.
                    views = offered,
                    webNotice = true,
                    pagingEnabled = here?.isOver != false,
                    nudge = here?.shake ?: Offset.Zero,
                    quake = here?.quake ?: 0f,
                    isBeside = besides,
                    pageTag = if (here?.isOver != false) "card settled" else "card arriving",
                    backdrop =
                        if (offered.any(CardView::isWhole)) {
                            {
                                Board(board, card.seat != null, card.boardLook, here, Modifier.fillMaxSize().shadedBy(here), standing, far) { one, place ->
                                    BrowserFlightCard(one, index, whole, onBoard = true, place.clearAndSetSemantics {})
                                }
                            }
                        } else {
                            null
                        },
                    overlay =
                        if (here?.own != null) {
                            { goesOn -> BrowserEntranceOnBoard(here, index, entrances, Modifier.fillMaxSize(), goesOn) }
                        } else {
                            null
                        },
                    picture = { view, shown ->
                        val open = {
                            val route = "#art/${card.id}/${view.name}"
                            fromPage = true
                            navigateHash(route)
                            hash = route
                        }
                        if (view.isWhole) {
                            BrowserWholePicture(
                                card,
                                view,
                                index,
                                shown,
                                whole,
                                looks,
                                diamonds,
                                open,
                                arrival = here?.takeIf { view == offered.first() },
                            )
                        } else {
                            BrowserCardPicture(card, view, index, shown, platform.artUrl(index, card.id), looks, open)
                        }
                    },
                )
            }
        }
    }
    val page: @Composable (Card, CardIndex) -> Unit = { card, index -> if (card.place != null) NpcScreen { onlyPage(card, index) } else onlyPage(card, index) }
    val cards: @Composable () -> Unit = {
        // What somebody looked at last is still there when they come back from a card.
        home.SaveableStateProvider("home") {
            HomeScreen(
                model = library,
                npcs = npcs,
                details = details,
                tab = tabOf(hash) ?: tab,
                onTab = {
                    tab = it
                    backToLibrary()
                },
                // After looking at one card after the other, the browser's back still closes the last one at once.
                onCard = { chosen, place -> open(chosen, place, replaces = cardRoute) },
                onSettings = {
                    navigateHash("#settings")
                    hash = "#settings"
                },
                isFlying = { it.id == arrival?.takeIf(Arrival::hasLeft)?.card?.id },
                webNotice = true,
                wholeCard =
                    if (details) {
                        { one, cards, onClick, isGone ->
                            BrowserWholeTile(one, cards, whole, onClick, isGone = isGone)
                        }
                    } else {
                        null
                    },
            )
        }
    }

    CompositionLocalProvider(LocalHearthsounds provides platform) {
        HoldPageGl()
        when {
            hash.startsWith("#diamond-check") && index != null -> DiamondCheckScreen(index, diamonds)
            hash.startsWith("#entrance-check") && index != null -> EntranceCheckScreen(index, entrances)
            hash.startsWith("#words") ->
                WordsScreen(
                    index,
                    onBack = {
                        navigateHash("#settings")
                        hash = "#settings"
                    },
                )
            hash.startsWith("#settings") ->
                SettingsScreen(
                    VERSION,
                    index?.built?.take(DAY),
                    details,
                    library::showDetails,
                    opening,
                    library::openLike,
                    onBack = { backToLibrary() },
                    onWords = {
                        navigateHash("#words")
                        hash = "#words"
                    },
                    web = true,
                    keepsNothing = keepsNothing,
                )
            card != null && itsIndex != null && artRoute -> {
                val offered = card.webViews(details)
                val view = offered.find { it.name == artView } ?: CardView.ART
                val close = {
                    if (fromPage) {
                        goBack() // To the card's page, which is the step before. The address says when it is there.
                    } else {
                        val back = "#card/${card.id}"
                        replaceHash(back)
                        hash = back
                    }
                }
                if (view.isWhole) BrowserWholeFull(card, view, itsIndex, whole, looks, diamonds, close)
                else BrowserFullArt(card, view, itsIndex, platform.artUrl(itsIndex, card.id), looks, close)
            }
            card != null && itsIndex != null && !besides -> page(card, itsIndex)
            index != null && cardRoute && card == null && (npcIndex != null || npcState is IndexState.Failed) ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Message(stringResource(Res.string.card_gone), stringResource(Res.string.card_gone_help))
                        Button(onClick = { backToLibrary() }) { Text(stringResource(Res.string.back)) }
                        Notice(Modifier, web = true)
                    }
                }
            asked == null && !cardRoute ->
                WelcomeScreen(index, library::showDetails, webNotice = true, keepsNothing = keepsNothing) { example, cards ->
                    BrowserWholeTile(example, cards, whole, onClick = {}, enabled = false)
                }
            else ->
                LibraryAndCard(
                    card.takeIf { index != null },
                    moves = !browserAsksForLessMotion(),
                    onClose = { backToLibrary() },
                    library = cards,
                    page = { open -> if (index != null) page(open, open.home(index, npcIndex)) },
                )
        }
        val flying = arrival?.takeIf(Arrival::isFlying)
        val loaded = index?.let { flying?.card?.home(it, npcIndex) }
        if (flying != null && loaded != null) {
            FlyingCard(
                flying,
                card = { modifier -> BrowserFlightCard(flying.card, loaded, whole, onBoard = false, modifier) },
                token = { modifier -> BrowserToken(flying, loaded, whole, modifier) },
            )
        }
    }
}

private const val LIBRARY = "#library"
private const val NPCS = "#npcs"
private const val FAVORITES = "#favorites"

/** The address of a card doesn't say. */
private fun tabOf(hash: String): HomeTab? =
    when {
        hash.startsWith(FAVORITES) -> HomeTab.FAVORITES
        hash.startsWith(NPCS) -> HomeTab.NPCS
        hash.startsWith(LIBRARY) -> HomeTab.CARDS
        else -> null
    }

/** Every view the app can draw, this page can too. */
private fun Card.webViews(details: Boolean) = views(details)

/** The address of what somebody looks at in one of the two lists. */
private fun BrowserLibraryModel.address(start: String): String = choice.value?.let { libraryAddress(start, it, page.value) } ?: start

/** Keeps the address and what is looked for in a list the same, whichever of them changes. */
@Composable
private fun AddressOf(
    model: BrowserLibraryModel,
    start: String,
    hash: String,
    onHash: (String) -> Unit,
) {
    val choice by model.choice.collectAsState()
    val page by model.page.collectAsState()
    val state by model.index.collectAsState()
    var linked by remember(model) { mutableStateOf(false) }
    LaunchedEffect(state) {
        if (state !is IndexState.Ready || linked) return@LaunchedEffect
        // A link to a search wins over what this browser looked at last. A plain visit keeps that.
        if (currentHash().startsWith("$start?")) {
            parseLibrary(start, currentHash())?.let { model.adopt(it.choice, it.page) }
        }
        linked = true
    }
    // The last address from here. Everything else comes from a link, or from the browser's back.
    var ours by remember(model) { mutableStateOf("") }

    fun publish() {
        val next = model.address(start)
        ours = next
        if (currentHash() != next) replaceHash(next)
        onHash(next)
    }
    LaunchedEffect(choice, page, linked) {
        if (linked && currentHash().startsWith(start)) publish()
    }
    LaunchedEffect(hash, linked) {
        if (!linked || !hash.startsWith(start) || hash == ours) return@LaunchedEffect
        val link = parseLibrary(start, hash) ?: return@LaunchedEffect
        // An address without anything doesn't ask for anything, so what was looked at last stays.
        if (hash == start) publish() else model.adopt(link.choice, link.page)
    }
}

private data class LibraryLink(val choice: Choice, val page: String)

/** The search, the set, the filters and the page, so a link to them can be sent. */
private fun libraryAddress(start: String, choice: Choice, page: String): String {
    val parts = mutableListOf<String>()
    fun add(key: String, value: String) {
        if (value.isNotEmpty()) parts += "$key=${encodePart(value)}"
    }
    if (choice.setId != ALL_CARDS) add("set", choice.setId)
    if (choice.query.isNotEmpty()) add("q", choice.query)
    if (choice.sort != Sort.MANA_UP) add("sort", choice.sort.name)
    if (page != ALL_CLASSES) add("page", page)
    if (choice.filters.costs.isNotEmpty()) add("cost", choice.filters.costs.sorted().joinToString("."))
    if (choice.filters.types.isNotEmpty()) add("type", choice.filters.types.sorted().joinToString("."))
    if (choice.filters.rarities.isNotEmpty()) add("rarity", choice.filters.rarities.sorted().joinToString("."))
    return if (parts.isEmpty()) start else "$start?" + parts.joinToString("&")
}

private fun parseLibrary(start: String, hash: String): LibraryLink? {
    if (!hash.startsWith(start)) return null
    val raw = hash.substringAfter("?", "")
    val map =
        raw.split("&").mapNotNull { part ->
            val cut = part.indexOf("=")
            if (cut <= 0) null else part.substring(0, cut) to decodePart(part.substring(cut + 1))
        }.toMap()
    val filters =
        Filters(
            costs = map["cost"].orEmpty().split(".").mapNotNull { it.toIntOrNull() }.toSet(),
            types = map["type"].orEmpty().split(".").filter { it.isNotEmpty() }.toSet(),
            rarities = map["rarity"].orEmpty().split(".").filter { it.isNotEmpty() }.toSet(),
        )
    return LibraryLink(
        Choice(map["set"] ?: ALL_CARDS, map["q"].orEmpty(), filters, Sort.entries.find { it.name == map["sort"] } ?: Sort.MANA_UP),
        map["page"] ?: ALL_CLASSES,
    )
}
