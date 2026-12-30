package io.github.ih8legal.hearthsounds.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale

/** A card's art, without the bars that many of these pictures have around them. */
@Composable
expect fun CardArtImage(url: String, modifier: Modifier, contentScale: ContentScale, thumbnail: Boolean, alignment: Alignment = Alignment.Center)
