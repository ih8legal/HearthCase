package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.ih8legal.hearthsounds.data.Card

/** Up to this wide, the page is the phone's page. */
val PHONE_WIDTH = 600.dp

/** Above this, the page is laid out for a computer. Between the two, only the columns change. */
val COMPUTER_WIDTH = 1000.dp

/** A card in the library stays about this wide once there is room for more than a phone. */
val CARD_CAP = 260.dp

enum class Room { PHONE, TABLET, COMPUTER }

/**
 * A card that is open next to the library. Only the website does this, on a computer.
 *
 * @property left how wide the library still is
 * @property card the id of that card
 */
@Immutable
data class Beside(
    val left: Dp,
    val card: String,
)

val LocalBeside = compositionLocalOf<Beside?> { null }

@Composable
fun roomOfWindow(): Room = roomFor(windowWidth())

/** What there is room for in the library. That is less while a card is open next to it. */
@Composable
internal fun roomOfLibrary(): Room = roomFor(LocalBeside.current?.left ?: windowWidth())

private fun roomFor(width: Dp): Room =
    when {
        width <= PHONE_WIDTH -> Room.PHONE
        width <= COMPUTER_WIDTH -> Room.TABLET
        else -> Room.COMPUTER
    }

/** How wide an open card is next to the library: like on a phone, with enough room below its picture to say what it does. */
@Composable
fun widthOfOpenCard(): Dp {
    val fits = (windowHeight() - ROOM_BELOW_CARD) * WHOLE_ART
    return (windowWidth() * 0.36f).coerceAtMost(fits).coerceIn(OPEN_CARD)
}

private val ROOM_BELOW_CARD = 330.dp
private val OPEN_CARD = 380.dp..620.dp

/** Which card in the library is the one that is open next to it. */
@Composable
internal fun Modifier.ifOpen(card: Card): Modifier =
    if (LocalBeside.current?.card == card.id) border(3.dp, extraColors.gold, RoundedCornerShape(16.dp)) else this

/**
 * Keeps the card that is open in sight, because the cards move closer together when it opens.
 *
 * @param before how many other things come before the [cards]
 */
@Composable
internal fun KeepOpenCardInSight(
    cards: List<Card>,
    scroll: LazyGridState,
    before: Int = 0,
) {
    val first by rememberUpdatedState(before)
    val open = LocalBeside.current?.card ?: return
    LaunchedEffect(open) {
        val place = cards.indexOfFirst { it.id == open }
        if (place < 0) return@LaunchedEffect
        repeat(2) { withFrameNanos {} } // Then they are where they belong.
        val page = scroll.layoutInfo
        val isInSight =
            page.visibleItemsInfo.any {
                it.key == open && it.offset.y >= page.viewportStartOffset && it.offset.y + it.size.height <= page.viewportEndOffset
            }
        if (!isInSight) scroll.animateScrollToItem(first + place, -page.viewportSize.height / 4)
    }
}

@Composable
fun windowWidth(): Dp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }

@Composable
fun windowHeight(): Dp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() }

/** The phone keeps the old column size. Wider pages add a column before a card grows past [CARD_CAP]. */
internal fun libraryColumns(grid: Boolean, room: Room): GridCells =
    if (room == Room.PHONE) {
        GridCells.Adaptive(if (grid) 156.dp else 320.dp)
    } else {
        CappedCells(min = if (grid) 156.dp else 280.dp, max = if (grid) CARD_CAP else 520.dp)
    }

private data class CappedCells(val min: Dp, val max: Dp) : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        if (availableSize <= 0) return listOf(0)
        val minPx = min.roundToPx().coerceAtLeast(1)
        val maxPx = max.roundToPx().coerceAtLeast(minPx)
        var count = ((availableSize + spacing) / (minPx + spacing)).coerceAtLeast(1)
        while (count < 24) {
            val cell = (availableSize - spacing * (count - 1)) / count
            if (cell <= maxPx) break
            count++
        }
        val cell = (availableSize - spacing * (count - 1)) / count
        val extra = availableSize - cell * count - spacing * (count - 1)
        return List(count) { index -> cell + if (index < extra) 1 else 0 }
    }
}
