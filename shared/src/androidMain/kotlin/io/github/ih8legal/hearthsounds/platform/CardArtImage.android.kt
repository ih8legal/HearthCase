package io.github.ih8legal.hearthsounds.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.AsyncImage
import io.github.ih8legal.hearthsounds.art.artRequest

@Composable
actual fun CardArtImage(url: String, modifier: Modifier, contentScale: ContentScale, thumbnail: Boolean, alignment: Alignment) {
    AsyncImage(
        model = artRequest(LocalContext.current, url, thumbnail),
        contentDescription = null,
        modifier = modifier,
        contentScale = contentScale,
        alignment = alignment,
    )
}
