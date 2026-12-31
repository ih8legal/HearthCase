package io.github.ih8legal.hearthsounds.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.platform.LocalHearthsounds
import io.github.ih8legal.hearthsounds.resources.Res
import io.github.ih8legal.hearthsounds.resources.cards
import io.github.ih8legal.hearthsounds.resources.favorites
import io.github.ih8legal.hearthsounds.resources.ic_cards
import io.github.ih8legal.hearthsounds.resources.ic_heart
import io.github.ih8legal.hearthsounds.resources.ic_heart_filled
import io.github.ih8legal.hearthsounds.resources.ic_npcs
import io.github.ih8legal.hearthsounds.resources.npcs
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/** The places that the bar at the bottom leads to. */
enum class HomeTab(
    val label: StringResource,
    val icon: DrawableResource,
    val chosenIcon: DrawableResource,
) {
    CARDS(Res.string.cards, Res.drawable.ic_cards, Res.drawable.ic_cards),
    NPCS(Res.string.npcs, Res.drawable.ic_npcs, Res.drawable.ic_npcs),
    FAVORITES(Res.string.favorites, Res.drawable.ic_heart, Res.drawable.ic_heart_filled),
}

private val BAR = 80.dp
private const val BAR_MS = 250
private const val TAB_MS = 180

/**
 * The library, what nobody can collect, and the favorites, with a bar at the bottom to go from one to the other. The bar makes room while somebody
 * scrolls down, and comes back when they scroll up. Where there is little height or a lot of width, it stands at the side.
 *
 * @param npcs has what nobody can collect. Its list is only loaded when somebody wants to see it.
 * @param shade is drawn over the pages, but below the bar
 */
@Composable
fun HomeScreen(
    model: LibraryModel,
    npcs: LibraryModel?,
    details: Boolean,
    tab: HomeTab,
    onTab: (HomeTab) -> Unit,
    onCard: (Card, Rect?) -> Unit,
    onSettings: () -> Unit,
    isFlying: (Card) -> Boolean,
    webNotice: Boolean = false,
    shade: @Composable () -> Unit = {},
    wholeCard: WholeCardMaker? = null,
) {
    val state by model.index.collectAsStateWithLifecycle()
    val index = (state as? IndexState.Ready)?.index
    val npcState = npcs?.index?.collectAsStateWithLifecycle()?.value
    val npcIndex = (npcState as? IndexState.Ready)?.index
    val player = LocalHearthsounds.current.soundPlayback
    val aside = roomOfWindow() == Room.COMPUTER || windowHeight() < SHORT
    val pages = rememberSaveableStateHolder()
    var shown by remember { mutableStateOf(true) }
    val scrolls =
        remember {
            object : NestedScrollConnection {
                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    // What is too short to scroll must not keep it away.
                    if (consumed.y < 0) shown = false else if (consumed.y > 0 || available.y > 0) shown = true
                    return Offset.Zero
                }
            }
        }
    // Another page can be too short to scroll, and then the bar couldn't be brought back there.
    LaunchedEffect(tab, aside) { shown = true }

    // There are other ways to the other tab, such as the phone's and the browser's back.
    var last by remember { mutableStateOf(tab) }
    LaunchedEffect(tab) {
        if (tab != last) player.stop()
        last = tab
    }

    Row(Modifier.fillMaxSize()) {
        if (aside && index != null) NpcTheme(tab == HomeTab.NPCS) { SideBar(tab, onTab) }
        Box(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .then(if (aside && index != null) Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)) else Modifier)
                .nestedScroll(scrolls),
        ) {
            val below = if (aside) 0.dp else BAR
            Crossfade(tab, animationSpec = tween(TAB_MS)) { page ->
                pages.SaveableStateProvider(page) {
                    if (page == HomeTab.FAVORITES && index != null) {
                        FavoritesScreen(
                            index,
                            npcIndex,
                            details,
                            below,
                            onBarBack = { shown = true },
                            onCard = { card, place ->
                                player.stop()
                                onCard(card, place)
                            },
                            isFlying,
                            wholeCard,
                        )
                    } else if (page == HomeTab.NPCS) {
                        NpcTheme {
                            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                                if (npcs != null) {
                                    LibraryScreen(
                                        npcs,
                                        details,
                                        onCard,
                                        onSettings,
                                        isFlying,
                                        webNotice = webNotice,
                                        below = below,
                                        wholeCard = wholeCard,
                                    )
                                }
                            }
                        }
                    } else {
                        LibraryScreen(
                            model,
                            details,
                            onCard,
                            onSettings,
                            isFlying,
                            webNotice = webNotice,
                            below = below,
                            wholeCard = wholeCard,
                        )
                    }
                }
            }
            shade()
            if (!aside && index != null) {
                val there by animateFloatAsState(if (shown) 1f else 0f, tween(BAR_MS), label = "bar")
                val place = Modifier.align(Alignment.BottomCenter).graphicsLayer { translationY = size.height * (1 - there) }
                NpcTheme(tab == HomeTab.NPCS) { BottomBar(tab, onTab, place) }
            }
        }
    }
}

@Composable
private fun BottomBar(
    tab: HomeTab,
    onTab: (HomeTab) -> Unit,
    modifier: Modifier,
) {
    NavigationBar(modifier.testTag("home-bar"), containerColor = extraColors.card) {
        for (one in HomeTab.entries) {
            NavigationBarItem(
                selected = one == tab,
                onClick = { onTab(one) },
                icon = { TabIcon(one, one == tab) },
                label = { Text(stringResource(one.label)) },
            )
        }
    }
}

@Composable
private fun SideBar(
    tab: HomeTab,
    onTab: (HomeTab) -> Unit,
) {
    NavigationRail(
        Modifier.testTag("home-bar"),
        containerColor = extraColors.card,
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start),
    ) {
        Spacer(Modifier.height(4.dp))
        for (one in HomeTab.entries) {
            NavigationRailItem(
                selected = one == tab,
                onClick = { onTab(one) },
                icon = { TabIcon(one, one == tab) },
                label = { Text(stringResource(one.label)) },
            )
        }
    }
}

@Composable
private fun TabIcon(
    tab: HomeTab,
    chosen: Boolean,
) {
    Icon(painterResource(if (chosen) tab.chosenIcon else tab.icon), null)
}
