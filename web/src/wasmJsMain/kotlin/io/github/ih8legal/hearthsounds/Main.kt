@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.ih8legal.hearthsounds

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.geometry.Offset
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
import io.github.ih8legal.hearthsounds.ui.BrowserFlightCard
import io.github.ih8legal.hearthsounds.ui.FlyingCard
import io.github.ih8legal.hearthsounds.ui.browserAsksForLessMotion
import io.github.ih8legal.hearthsounds.ui.landOnPage
import io.github.ih8legal.hearthsounds.ui.playCardEntrance
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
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
import io.github.ih8legal.hearthsounds.ui.LibraryScreen
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.ui.Opening
import io.github.ih8legal.hearthsounds.ui.SettingsScreen
import io.github.ih8legal.hearthsounds.ui.WelcomeScreen
import io.github.ih8legal.hearthsounds.ui.views
import io.github.ih8legal.hearthsounds.ui.CardView
import io.github.ih8legal.hearthsounds.resources.Res
import io.github.ih8legal.hearthsounds.resources.app_name
import org.jetbrains.compose.resources.stringResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@JsFun("() => window.location.hash")
private external fun currentHash(): String

@JsFun("(hash) => { if (window.location.hash !== hash) window.location.hash = hash; }")
private external fun navigateHash(hash: String)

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
    val library = remember(platform) { BrowserLibraryModel(platform.cardList, platform.librarySettings, scope) }
    val thuds = remember(platform) { BrowserThuds(platform.soundRepository) }
    var hash by remember { mutableStateOf(currentHash().ifEmpty { "#library" }) }
    var arrival by remember { mutableStateOf<Arrival?>(null) }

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

    val state by library.index.collectAsState()
    val asked by library.details.collectAsState()
    val opening by library.opening.collectAsState()
    val index = (state as? IndexState.Ready)?.index
    val details = asked == true
    val slams = details && opening.slams && !browserAsksForLessMotion()
    val artRoute = hash.startsWith("#art/")
    val cardRoute = hash.startsWith("#card/") || artRoute
    val cardId =
        when {
            artRoute -> hash.removePrefix("#art/").substringBefore("/")
            hash.startsWith("#card/") -> hash.removePrefix("#card/").substringBefore("/")
            else -> null
        }
    val card = index?.cards?.firstOrNull { it.id == cardId }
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
        for (landing in Landing.entries) runCatching { thuds.prepare(landing, loaded) }
    }

    CompositionLocalProvider(LocalHearthsounds provides platform) {
        HoldPageGl()
        when {
            hash.startsWith("#diamond-check") && index != null -> DiamondCheckScreen(index, diamonds)
            hash.startsWith("#entrance-check") && index != null -> EntranceCheckScreen(index, entrances)
            hash.startsWith("#settings") ->
                SettingsScreen(
                    VERSION,
                    index?.built?.take(DAY),
                    details,
                    library::showDetails,
                    opening,
                    library::openLike,
                    onBack = {
                        navigateHash("#library")
                        hash = "#library"
                    },
                )
            card != null && index != null && artRoute -> {
                val offered = card.webViews(details)
                val view = offered.find { it.name == artView } ?: CardView.ART
                val close = {
                    val back = "#card/${card.id}"
                    navigateHash(back)
                    hash = back
                }
                if (view.isWhole) BrowserWholeFull(card, view, index, whole, looks, diamonds, close)
                else BrowserFullArt(card, view, index, platform.artUrl(index, card.id), looks, close)
            }
            card != null && index != null -> {
                val offered = card.webViews(details)
                val here = arrival?.takeIf { it.card.id == card.id }
                var ground by remember(card.set, index.frames) { mutableStateOf<ImageBitmap?>(null) }
                LaunchedEffect(card.set, index.frames) { ground = runCatching { whole.board(card.set, index) }.getOrNull() }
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
                    onBack = {
                        navigateHash("#library")
                        hash = "#library"
                    },
                    // Diamond cards are drawn with the same scene painter as the phone.
                    views = offered,
                    webNotice = true,
                    pagingEnabled = here?.isOver != false,
                    nudge = here?.shake ?: Offset.Zero,
                    quake = here?.quake ?: 0f,
                    pageTag = if (here?.isOver != false) "card settled" else "card arriving",
                    backdrop =
                        if (offered.any(CardView::isWhole)) {
                            { Board(ground, Modifier.fillMaxSize().shadedBy(here)) }
                        } else {
                            null
                        },
                    overlay =
                        if (here?.own != null) {
                            { BrowserEntranceOnBoard(here, index, entrances, Modifier.fillMaxSize()) }
                        } else {
                            null
                        },
                    picture = { view, shown ->
                        val open = {
                            val route = "#art/${card.id}/${view.name}"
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
            asked == null && !cardRoute ->
                WelcomeScreen(index, library::showDetails) { example, cards ->
                    BrowserWholeTile(example, cards, whole, onClick = {}, enabled = false)
                }
            else ->
                LibraryScreen(
                    model = library,
                    details = details,
                    onCard = { chosen, place ->
                        // The click is the gesture the browser needs before any sound. A link to a card is not one.
                        platform.soundPlayback.unlock()
                        arrival =
                            Arrival(
                                chosen,
                                place.takeIf { slams },
                                waits = opening.sounds && chosen.entrance != null,
                            )
                        val route = "#card/${chosen.id}"
                        navigateHash(route)
                        hash = route
                    },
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
        val flying = arrival?.takeIf(Arrival::isFlying)
        val loaded = index
        if (flying != null && loaded != null) {
            FlyingCard(
                flying,
                card = { modifier -> BrowserFlightCard(flying.card, loaded, whole, onBoard = false, modifier) },
                token = { modifier ->
                    BrowserFlightCard(flying.card, loaded, whole, onBoard = true, modifier) { flying.hasToken = true }
                },
            )
        }
    }
}

/** Every view the app can draw, this page can too. */
private fun Card.webViews(details: Boolean) = views(details)
