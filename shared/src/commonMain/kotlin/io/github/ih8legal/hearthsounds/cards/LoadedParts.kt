package io.github.ih8legal.hearthsounds.cards

import io.github.ih8legal.hearthsounds.art.TextureSource

/** A texture's pixels, the lowest row first. */
class LoadedPixels(
    val source: TextureSource,
    val pixels: ByteArray,
)
