package io.github.ih8legal.hearthsounds.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage

@Composable
actual fun CardArtImage(url: String, modifier: Modifier, contentScale: ContentScale, thumbnail: Boolean) {
    AsyncImage(model = url, contentDescription = null, modifier = modifier, contentScale = contentScale)
}
