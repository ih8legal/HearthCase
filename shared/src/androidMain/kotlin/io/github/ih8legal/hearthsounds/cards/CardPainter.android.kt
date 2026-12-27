package io.github.ih8legal.hearthsounds.cards

import android.graphics.Bitmap
import android.opengl.GLUtils

/** A phone's picture. Its colors already have their alpha in them, and the first row is the top. */
fun CardPainter.texture(picture: Bitmap): GlTexture =
    upload(picture.width, picture.height) {
        GLUtils.texImage2D(Gl.GL_TEXTURE_2D, 0, picture, 0)
    }
