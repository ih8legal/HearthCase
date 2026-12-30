package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * A pointer over something that can be clicked darkens it, and a keyboard focus draws a ring.
 * The ring is only there while it is focused, so a resting page looks the same.
 */
object ShownIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = HoverFocusNode(interactionSource)

    override fun equals(other: Any?) = other === this

    override fun hashCode() = 31
}

private class HoverFocusNode(private val source: InteractionSource) : Modifier.Node(), DrawModifierNode {
    private var hovered by mutableStateOf(false)
    private var focused by mutableStateOf(false)
    private var pressed by mutableStateOf(false)

    override fun onAttach() {
        coroutineScope.launch {
            source.interactions.collect { interaction ->
                when (interaction) {
                    is HoverInteraction.Enter -> hovered = true
                    is HoverInteraction.Exit -> hovered = false
                    is FocusInteraction.Focus -> focused = true
                    is FocusInteraction.Unfocus -> focused = false
                    is PressInteraction.Press -> pressed = true
                    is PressInteraction.Release, is PressInteraction.Cancel -> pressed = false
                }
                invalidateDraw()
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (pressed || hovered) drawRect(Color.Black.copy(alpha = if (pressed) 0.12f else 0.07f))
        if (focused) {
            val w = 2.dp.toPx()
            drawRoundRect(
                color = Color(0xFFF0C04E),
                topLeft = Offset(w / 2f, w / 2f),
                size = Size(size.width - w, size.height - w),
                cornerRadius = CornerRadius(8.dp.toPx()),
                style = Stroke(w),
            )
        }
    }
}

/** A vertical wheel moves a sideways row when that row is the thing under the pointer. */
fun Modifier.wheelScrolls(state: ScrollState): Modifier =
    pointerInput(state) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull() ?: continue
                val delta = change.scrollDelta
                val amount = if (abs(delta.y) >= abs(delta.x)) delta.y else delta.x
                if (amount == 0f) continue
                val before = state.value
                state.dispatchRawDelta(amount)
                if (state.value != before) change.consume()
            }
        }
    }

/** The wheel over the picture still moves the facts, which scroll on their own. */
fun Modifier.wheelScrolls(list: LazyListState): Modifier =
    pointerInput(list) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull() ?: continue
                val amount = change.scrollDelta.y
                if (amount == 0f) continue
                val before = list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset
                list.dispatchRawDelta(amount)
                val after = list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset
                if (after != before) change.consume()
            }
        }
    }

/**
 * Arrows move to the next thing, "/" goes to the search, and Escape closes a sheet.
 * Nothing here runs while a letter is being typed, and the browser keeps Ctrl, Alt and Meta.
 */
fun Modifier.libraryKeys(
    typing: Boolean,
    onSearch: () -> Unit,
    onEscape: () -> Boolean,
    focus: FocusManager,
): Modifier =
    onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false
        if (event.key == Key.Escape) return@onPreviewKeyEvent onEscape()
        if (typing) return@onPreviewKeyEvent false
        when (event.key) {
            Key.Slash -> {
                onSearch()
                true
            }
            Key.DirectionUp -> focus.moveFocus(FocusDirection.Up)
            Key.DirectionDown -> focus.moveFocus(FocusDirection.Down)
            Key.DirectionLeft -> focus.moveFocus(FocusDirection.Left)
            Key.DirectionRight -> focus.moveFocus(FocusDirection.Right)
            else -> false
        }
    }

/** Left and right change the view. Escape goes back. Space is left for the sound that is focused. */
fun Modifier.cardKeys(
    enabled: Boolean,
    onBack: () -> Unit,
    onView: (Int) -> Unit,
    view: Int,
    last: Int,
): Modifier =
    onPreviewKeyEvent { event ->
        if (!enabled) return@onPreviewKeyEvent false
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false
        when (event.key) {
            Key.Escape -> {
                onBack()
                true
            }
            Key.DirectionRight -> {
                if (view < last) onView(view + 1)
                true
            }
            Key.DirectionLeft -> {
                if (view > 0) onView(view - 1)
                true
            }
            else -> false
        }
    }
