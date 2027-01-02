package io.github.ih8legal.hearthsounds.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import io.github.ih8legal.hearthsounds.App
import io.github.ih8legal.hearthsounds.BuildConfig
import io.github.ih8legal.hearthsounds.platform.LocalHearthsounds
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.hasOthersThan
import io.github.ih8legal.hearthsounds.data.home
import kotlinx.coroutines.delay

private const val FADE_MS = 220

/** Somebody who only scrolls past a card doesn't need anything for it. */
private const val LOOKS_MS = 600L
private const val LIBRARY = "library"
private const val FULL_SCREEN = "picture/{id}/{view}"

/** The length of the day in a time such as 2026-12-24T12:00:00Z. */
private const val DAY = 10

@Composable
fun AppRoot() {
    val app = LocalContext.current.applicationContext as App
    CompositionLocalProvider(LocalHearthsounds provides app) {
        AppRootContent()
    }
}

@Composable
private fun AppRootContent() {
    val library: LibraryViewModel = viewModel()
    val state by library.index.collectAsStateWithLifecycle()
    val chosen by library.details.collectAsStateWithLifecycle()
    val opening by library.opening.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val index = (state as? IndexState.Ready)?.index
    // Most people come for the cards, so the list of NPCs waits until somebody wants one of them.
    var needsNpcs by rememberSaveable { mutableStateOf(false) }
    val npcs: NpcViewModel? = if (needsNpcs) viewModel<NpcViewModel>() else null
    val npcState = npcs?.index?.collectAsStateWithLifecycle()?.value
    val npcIndex = (npcState as? IndexState.Ready)?.index
    var arrival by remember { mutableStateOf<Arrival?>(null) }
    var tab by rememberSaveable { mutableStateOf(HomeTab.CARDS) }
    val phone = rememberCoroutineScope().coroutineContext[MotionDurationScale]

    /** Shows a card's screen, or nothing while the list is still loading after the app was restored. */
    @Composable
    fun ForCard(
        id: String?,
        content: @Composable (CardIndex, Card) -> Unit,
    ) {
        if (index == null) return
        val card = id?.let { index.card(it) ?: npcIndex?.card(it) }
        if (card != null) {
            if (card.place != null) NpcScreen { content(card.home(index, npcIndex), card) } else content(index, card)
        } else {
            LaunchedEffect(id, npcState) {
                when (npcState) {
                    null -> needsNpcs = true
                    IndexState.Loading -> {}
                    // A newer list came in, and the card is no longer in it.
                    else -> nav.popBackStack(LIBRARY, inclusive = false)
                }
            }
        }
    }

    /** Opens a card's page. With a [place], it flies there from that. */
    fun open(
        card: Card,
        place: Rect?,
    ) {
        arrival = Arrival(card, place, waits = opening.sounds && card.hasOpener, hasBoard = true)
        nav.navigate("card/${card.id}")
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        val details = chosen
        if (details == null) {
            WelcomeScreen(index, onChoose = library::showDetails) { card, cards ->
                WholeCardTile(card, cards, onClick = {}, enabled = false)
            }
            ButtonShade()
            return@Surface
        }
        // Nothing flies while the phone's animations are switched off.
        val slams = details && opening.slams && phone?.scaleFactor != 0f
        val app = LocalContext.current.applicationContext as App
        val ahead = app.ahead
        val marked by app.favorites.marked.collectAsStateWithLifecycle()
        LaunchedEffect(tab, index, marked) {
            if (tab == HomeTab.NPCS || (tab == HomeTab.FAVORITES && index != null && marked.hasOthersThan(index))) needsNpcs = true
        }
        if (index != null && slams) {
            LaunchedEffect(index) { app.prepareLandings(index) }
        }
        NavHost(
            nav,
            startDestination = LIBRARY,
            enterTransition = { fadeIn(tween(FADE_MS)) },
            exitTransition = { fadeOut(tween(FADE_MS)) },
        ) {
            composable(LIBRARY) {
                BackHandler(tab != HomeTab.CARDS) { tab = HomeTab.CARDS }
                HomeScreen(
                    library,
                    npcs,
                    details,
                    tab,
                    onTab = { tab = it },
                    onCard = { card, place ->
                        // Someone can tap twice, because the library is still there while it fades out.
                        if (nav.currentDestination?.route == LIBRARY) open(card, place.takeIf { slams })
                    },
                    onSettings = { nav.navigate("settings") { launchSingleTop = true } },
                    isFlying = { it.id == arrival?.takeIf(Arrival::hasLeft)?.card?.id },
                    shade = { ButtonShade() },
                    wholeCard = { card, index, onClick, isGone ->
                        WholeCardTile(card, index, onClick, isGone = isGone)
                        if (slams) {
                            LaunchedEffect(card, index) {
                                delay(LOOKS_MS)
                                ahead.fetch(card, index)
                            }
                        }
                    },
                )
            }
            composable("card/{id}") { entry ->
                ForCard(entry.arguments?.getString("id")) { index, card ->
                    val own = arrival?.takeIf { it.card.id == card.id }
                    // It only arrives once, and not again when someone comes back to it.
                    DisposableEffect(own) { onDispose { if (arrival === own) arrival = null } }
                    CardScreen(
                        index,
                        card,
                        details,
                        own,
                        hasEntrance = details && opening.sounds,
                        onPicture = { nav.navigate("picture/${card.id}/${it.name}") { launchSingleTop = true } },
                        onCard = { other, place ->
                            if (nav.currentBackStackEntry == entry) open(other, place.takeIf { slams })
                        },
                        onBack = { nav.popBackStack() },
                    )
                }
            }
            composable(FULL_SCREEN) { entry ->
                ForCard(entry.arguments?.getString("id")) { index, card ->
                    val views = card.views(details)
                    val view = views.find { it.name == entry.arguments?.getString("view") }
                    ArtScreen(index, card, view ?: views.first(), onBack = { nav.popBackStack() })
                }
            }
            composable("settings") {
                SettingsScreen(
                    BuildConfig.VERSION_NAME,
                    index?.built?.take(DAY),
                    details,
                    library::showDetails,
                    opening,
                    library::openLike,
                    onBack = { nav.popBackStack() },
                    onWords = { nav.navigate("words") { launchSingleTop = true } },
                )
            }
            composable("words") { WordsScreen(index, onBack = { nav.popBackStack() }) }
        }
        arrival?.takeIf(Arrival::isFlying)?.let { flying -> index?.let { FlyingCard(flying, flying.card.home(it, npcIndex)) } }
        val screen by nav.currentBackStackEntryAsState()
        // The library draws it below its bar.
        if (screen?.destination?.route != FULL_SCREEN && screen?.destination?.route != LIBRARY) {
            val isNpc = screen?.arguments?.getString("id")?.let { npcIndex?.card(it) } != null
            NpcTheme(isNpc) { ButtonShade() }
        }
    }
}

/** Keeps the back, home and recents buttons readable. Phones that use gestures have none, so it isn't drawn there. */
@Composable
private fun ButtonShade() {
    val height = WindowInsets.tappableElement.asPaddingValues().calculateBottomPadding()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(height)
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.9f)),
        )
    }
}
