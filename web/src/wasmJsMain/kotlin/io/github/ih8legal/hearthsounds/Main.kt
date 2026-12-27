@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.ih8legal.hearthsounds

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ComposeViewport
import io.github.ih8legal.hearthsounds.art.BrowserArtStore
import io.github.ih8legal.hearthsounds.platform.BrowserHearthsoundsPlatform
import io.github.ih8legal.hearthsounds.platform.LocalHearthsounds
import io.github.ih8legal.hearthsounds.ui.AppTheme
import io.github.ih8legal.hearthsounds.ui.BrowserCardPicture
import io.github.ih8legal.hearthsounds.ui.BrowserFullArt
import io.github.ih8legal.hearthsounds.ui.BrowserLibraryModel
import io.github.ih8legal.hearthsounds.ui.CardPage
import io.github.ih8legal.hearthsounds.ui.IndexState
import io.github.ih8legal.hearthsounds.ui.LibraryScreen
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.Stat
import io.github.ih8legal.hearthsounds.ui.CardTile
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
    val library = remember(platform) { BrowserLibraryModel(platform.cardList, platform.librarySettings, scope) }
    var hash by remember { mutableStateOf(currentHash().ifEmpty { "#library" }) }

    LaunchedEffect(Unit) {
        var previous = currentHash()
        if (previous.isEmpty()) {
            navigateHash("#library")
            previous = "#library"
        }
        while (isActive) {
            delay(120)
            val next = currentHash()
            if (next != previous) {
                previous = next
                hash = next.ifEmpty { "#library" }
            }
        }
    }

    val state by library.index.collectAsState()
    val asked by library.details.collectAsState()
    val index = (state as? IndexState.Ready)?.index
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

    CompositionLocalProvider(LocalHearthsounds provides platform) {
        when {
            hash.startsWith("#settings") ->
                SettingsScreen(
                    VERSION,
                    index?.built?.take(DAY),
                    asked == true,
                    library::showDetails,
                    Opening(false, false),
                    onOpening = {},
                    onBack = {
                        navigateHash("#library")
                        hash = "#library"
                    },
                    showOpening = false,
                )
            card != null && index != null && artRoute -> {
                val offered = card.views(asked == true).filter { !it.isWhole }
                BrowserFullArt(
                    card,
                    offered.find { it.name == artView } ?: CardView.ART,
                    index,
                    platform.artUrl(index, card.id),
                    looks,
                ) {
                    val back = "#card/${card.id}"
                    navigateHash(back)
                    hash = back
                }
            }
            card != null && index != null ->
                CardPage(
                    index,
                    card,
                    details = asked == true,
                    onBack = {
                        navigateHash("#library")
                        hash = "#library"
                    },
                    // Whole and diamond cards are later tasks. Their views stay off until something can draw them.
                    views = card.views(asked == true).filter { !it.isWhole },
                    webNotice = true,
                    picture = { view, shown ->
                        BrowserCardPicture(card, view, index, shown, platform.artUrl(index, card.id), looks) {
                            val route = "#art/${card.id}/${view.name}"
                            navigateHash(route)
                            hash = route
                        }
                    },
                )
            asked == null && !cardRoute ->
                WelcomeScreen(index, library::showDetails) { example, cards ->
                    CardTile(example, platform.artUrl(cards, example.id), Stat.MANA, onClick = {}, enabled = false)
                }
            else ->
                LibraryScreen(
                    model = library,
                    details = asked == true,
                    onCard = { chosen, _ ->
                        val route = "#card/${chosen.id}"
                        navigateHash(route)
                        hash = route
                    },
                    onSettings = {
                        navigateHash("#settings")
                        hash = "#settings"
                    },
                    isFlying = { false },
                    webNotice = true,
                )
        }
    }
}
