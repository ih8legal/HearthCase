package io.github.ih8legal.hearthsounds.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale

@Composable
expect fun CardArtImage(url: String, modifier: Modifier, contentScale: ContentScale, thumbnail: Boolean)
