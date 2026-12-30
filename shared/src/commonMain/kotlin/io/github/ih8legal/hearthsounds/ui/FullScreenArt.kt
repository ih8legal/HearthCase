package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import io.github.ih8legal.hearthsounds.resources.Res
import io.github.ih8legal.hearthsounds.resources.close
import io.github.ih8legal.hearthsounds.resources.ic_close
import org.jetbrains.compose.resources.stringResource

private const val MOST_ZOOM = 5f
private const val TAP_ZOOM = 2.5f

/**
 * A picture on its own, as large as the screen. Pinch or double-tap to zoom, drag to look around.
 * The app and the website both use this. What is drawn is [picture].
 */
@Composable
fun FullScreenArt(
    onBack: () -> Unit,
    overlay: @Composable BoxScope.() -> Unit = {},
    picture: @Composable (zoomable: Modifier, reportSize: (Size) -> Unit) -> Unit,
) {
    val zoomed = remember { mutableStateOf(ArtView()) }
    var art by remember { mutableStateOf(Size.Unspecified) }

    fun move(
        area: IntSize,
        focus: Offset,
        pan: Offset,
        zoom: Float,
    ) {
        val current = zoomed.value
        if (art.isSpecified && !art.isEmpty()) zoomed.value = current.moved(area.toSize(), art, focus, pan, zoom)
    }

    val placed = zoomed.value
    val zoomable =
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { focus, pan, change, _ ->
                    move(size, focus, pan, (zoomed.value.zoom * change).coerceIn(1f, MOST_ZOOM))
                }
            }.pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { move(size, it, Offset.Zero, if (zoomed.value.zoom > 1f) 1f else TAP_ZOOM) })
            }.graphicsLayer(
                scaleX = placed.zoom,
                scaleY = placed.zoom,
                translationX = placed.offset.x,
                translationY = placed.offset.y,
            )

    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        picture(zoomable) { art = it }
        overlay()
        RoundButton(
            Res.drawable.ic_close,
            stringResource(Res.string.close),
            onBack,
            Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(8.dp),
        )
    }
}
