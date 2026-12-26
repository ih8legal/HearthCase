package io.github.ih8legal.hearthsounds.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.ih8legal.hearthsounds.cards.CardBox
import io.github.ih8legal.hearthsounds.cards.WholeCardImage
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex

/** Android's detailed-card tile, kept with the Android-only whole-card renderer. */
@Composable
fun WholeCardTile(
    card: Card,
    index: CardIndex,
    onClick: (Rect?) -> Unit,
    enabled: Boolean = true,
    isGone: () -> Boolean = { false },
) {
    val place = remember { Place() }
    WholeCardImage(
        card,
        index,
        Modifier
            .fillMaxWidth()
            .aspectRatio(CardBox.RATIO)
            .onGloballyPositioned { place.of = it }
            .graphicsLayer { alpha = if (isGone()) 0f else 1f }
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled, role = Role.Button) { onClick(place.of?.place()) },
    )
}
private class Place {
    var of: LayoutCoordinates? = null
}
