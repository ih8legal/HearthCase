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
import io.github.ih8legal.hearthsounds.platform.BrowserHearthsoundsPlatform
import io.github.ih8legal.hearthsounds.platform.LocalHearthsounds
import io.github.ih8legal.hearthsounds.ui.AppTheme
import io.github.ih8legal.hearthsounds.ui.BrowserLibraryModel
import io.github.ih8legal.hearthsounds.ui.CardPage
import io.github.ih8legal.hearthsounds.ui.IndexState
import io.github.ih8legal.hearthsounds.ui.LibraryScreen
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
    val index = (state as? IndexState.Ready)?.index
    val cardId = hash.removePrefix("#card/").takeIf { hash.startsWith("#card/") }
    val card = index?.cards?.firstOrNull { it.id == cardId }

    val name = stringResource(Res.string.app_name)
    LaunchedEffect(card?.id, name) {
        setPageTitle(card?.let { "${it.name} · $name" } ?: name)
    }

    CompositionLocalProvider(LocalHearthsounds provides platform) {
        if (card != null && index != null) {
            CardPage(index, card) {
                navigateHash("#library")
                hash = "#library"
            }
        } else {
            LibraryScreen(
                model = library,
                details = false,
                onCard = { chosen, _ ->
                    val route = "#card/${chosen.id}"
                    navigateHash(route)
                    hash = route
                },
                onSettings = {},
                isFlying = { false },
                showSettings = false,
                webNotice = true,
            )
        }
    }
}
