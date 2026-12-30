package io.github.ih8legal.hearthsounds.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.ih8legal.hearthsounds.cards.BoardLook
import kotlin.math.roundToInt

/** The seconds that go by until a weapon's doors open after it is in its place, and that this takes. */
internal const val DOORS_WAIT = 0.15f
internal const val DOORS_OPEN = 0.4f

/** The picture of the closed doors is so wide, in the game's unit, and this is what of it is the doors. They go on below the frame. */
private const val PICTURE = 1.98f
private const val ROUND = 0.67f
private val MIDDLE = Offset(0.005f, 0.02f)

/** Each door turns around one end of the gap between them. */
private val HINGES = listOf(Offset(0.598f, 0.488f), Offset(-0.565f, -0.437f))
private const val TURNS = 90f

/**
 * A hero's weapon is behind two doors until it is the hero's turn. This opens them once it has been put down. The frame with
 * its swords and its shield has to be painted once more after this, because the doors are behind that.
 */
fun Modifier.doors(arrival: Arrival): Modifier =
    if (arrival.look != BoardLook.WEAPON) {
        this
    } else {
        drawWithContent {
            drawContent()
            val doors = arrival.doors
            if (doors != null && arrival.hasFrame && arrival.open < 1) doors(doors, arrival.open)
        }
    }

private fun DrawScope.doors(
    picture: ImageBitmap,
    open: Float,
) {
    val box = BoardLook.WEAPON.box
    val unit = size.width / box.width

    fun place(at: Offset) = Offset((at.x - box.left) * unit, size.height + (box.bottom - at.y) * unit)
    val hole = Path().apply { addOval(Rect(place(MIDDLE), ROUND * unit)) }
    val corner = place(MIDDLE + Offset(-PICTURE, PICTURE) / 2f)
    clipPath(hole) {
        for ((i, hinge) in HINGES.withIndex()) {
            rotate(TURNS * open, place(hinge)) {
                clipPath(half(::place, first = i == 0)) {
                    drawImage(
                        picture,
                        dstOffset = IntOffset(corner.x.roundToInt(), corner.y.roundToInt()),
                        dstSize = (PICTURE * unit).roundToInt().let { IntSize(it, it) },
                    )
                }
            }
        }
    }
}

/** Everything on one side of the gap between the doors. */
private fun half(
    place: (Offset) -> Offset,
    first: Boolean,
): Path {
    val (upper, lower) = HINGES
    val along = upper - lower
    val away = Offset(-along.y, along.x) * if (first) 2f else -2f
    return Path().apply {
        val corners = listOf(lower - along, upper + along, upper + along + away, lower - along + away).map(place)
        corners.forEachIndexed { i, corner -> if (i == 0) moveTo(corner.x, corner.y) else lineTo(corner.x, corner.y) }
        close()
    }
}
