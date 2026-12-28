package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Up to this wide, the page is the phone's page. */
val PHONE_WIDTH = 600.dp

/** Above this, the page is laid out for a computer. Between the two, only the columns change. */
val COMPUTER_WIDTH = 1000.dp

/** A card in the library stays about this wide once there is room for more than a phone. */
val CARD_CAP = 260.dp

enum class Room { PHONE, TABLET, COMPUTER }

@Composable
fun roomOfWindow(): Room {
    val width = windowWidth()
    return when {
        width <= PHONE_WIDTH -> Room.PHONE
        width <= COMPUTER_WIDTH -> Room.TABLET
        else -> Room.COMPUTER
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
