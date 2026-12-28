package io.github.ih8legal.hearthsounds.ui

import androidx.compose.ui.graphics.ImageBitmap
import io.github.ih8legal.hearthsounds.cards.BoardLook

/** The shadow of any card. It is small, because it is blurred anyway. */
expect fun cardShadow(): ImageBitmap

/** Its shadow, in a picture of the same part of the board. */
expect fun BoardLook.tokenShadow(): ImageBitmap
