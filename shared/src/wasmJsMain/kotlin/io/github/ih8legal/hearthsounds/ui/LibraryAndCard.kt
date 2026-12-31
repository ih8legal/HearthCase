package io.github.ih8legal.hearthsounds.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.ih8legal.hearthsounds.data.Card

private const val COMES_MS = 260
private const val GOES_MS = 200
private val shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)

/**
 * The library, and the page of a card that comes in from the right next to it. The library makes room for that, and somebody
 * can go on looking through it and pick the next card.
 *
 * @param open the card whose page is there, if any
 * @param moves if the page may slide
 */
@Composable
fun LibraryAndCard(
    open: Card?,
    moves: Boolean,
    onClose: () -> Unit,
    library: @Composable () -> Unit,
    page: @Composable (Card) -> Unit,
) {
    // While the page slides away, it still shows the card.
    var last by remember { mutableStateOf(open) }
    SideEffect { if (open != null) last = open }
    val wide = widthOfOpenCard()
    val window = windowWidth()
    Box(
        Modifier.fillMaxSize().onKeyEvent {
            // This only gets what nothing else had a use for, such as a sheet or the page itself.
            val closes = open != null && it.type == KeyEventType.KeyDown && it.key == Key.Escape
            if (closes) onClose()
            closes
        },
    ) {
        CompositionLocalProvider(LocalBeside provides open?.let { Beside(window - wide, it.id) }) {
            Box(Modifier.fillMaxSize().padding(end = if (open != null) wide else 0.dp)) { library() }
        }
        AnimatedVisibility(
            open != null,
            Modifier.align(Alignment.CenterEnd),
            enter = if (moves) slideInHorizontally(tween(COMES_MS)) { it } else EnterTransition.None,
            exit = if (moves) slideOutHorizontally(tween(GOES_MS)) { it } else ExitTransition.None,
        ) {
            Surface(
                Modifier.width(wide).fillMaxHeight().testTag("open card"),
                shape = shape,
                color = MaterialTheme.colorScheme.background,
                shadowElevation = 12.dp,
            ) {
                (open ?: last)?.let { page(it) }
            }
        }
    }
}
