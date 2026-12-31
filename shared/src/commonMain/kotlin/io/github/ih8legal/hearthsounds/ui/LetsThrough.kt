package io.github.ih8legal.hearthsounds.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.IntSize

/**
 * Lets touches also get to what is behind something. Compose only gives them to whatever is in front, and one of Android's
 * views counts for that even where it is empty. This has to be on each parent that has something else behind it, too.
 */
fun Modifier.letsTouchesThrough(): Modifier = this then LetsThrough

private data object LetsThrough : ModifierNodeElement<LetsThroughNode>() {
    override fun create() = LetsThroughNode()

    override fun update(node: LetsThroughNode) = Unit

    override fun InspectorInfo.inspectableProperties() {
        name = "letsTouchesThrough"
    }
}

private class LetsThroughNode :
    Modifier.Node(),
    PointerInputModifierNode {
    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize,
    ) = Unit

    override fun onCancelPointerInput() = Unit

    override fun sharePointerInputWithSiblings() = true
}
