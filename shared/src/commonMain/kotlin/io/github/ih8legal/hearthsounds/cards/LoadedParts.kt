package io.github.ih8legal.hearthsounds.cards

import io.github.ih8legal.hearthsounds.art.TextureSource

/** A texture's pixels, the lowest row first. */
class LoadedPixels(
    val source: TextureSource,
    val pixels: ByteArray,
)

/** A mesh with the bytes of its points and corners, just like they are in the game's files. */
class LoadedMesh(
    val mesh: Mesh,
    val points: ByteArray,
    val corners: ByteArray,
) {
    /** For each corner of a piece's triangles, the three numbers of its place and the two of its place on the first texture. */
    fun corners(piece: Int): List<FloatArray> {
        val (uvStart, uvSize) = checkNotNull(mesh.uv)
        val (from, count) = mesh.piece(piece)
        return (from until from + count).map { corner ->
            val at = mesh.cornersStart + corner * mesh.cornerSize
            val number = if (mesh.cornerSize == 4) corners.intLE(at) else corners.u16(at)
            val point = mesh.pointsStart + number * mesh.pointSize
            FloatArray(5) { i ->
                val here = if (i < 3) point + i * 4 else point + uvStart + (i - 3) * uvSize
                if (i < 3 || uvSize == 4) points.floatLE(here) else halfToFloat(points.u16(here))
            }
        }
    }
}

private fun ByteArray.u16(at: Int): Int = (this[at].toInt() and 0xff) or ((this[at + 1].toInt() and 0xff) shl 8)

private fun ByteArray.intLE(at: Int): Int =
    u16(at) or ((this[at + 2].toInt() and 0xff) shl 16) or (this[at + 3].toInt() shl 24)

private fun ByteArray.floatLE(at: Int): Float = Float.fromBits(intLE(at))

/** The same conversion as Android's `Half.toFloat`. */
private fun halfToFloat(bits: Int): Float {
    val h = bits and 0xffff
    var mant = h and 0x03ff
    var exp = h and 0x7c00
    if (exp == 0x7c00) {
        exp = 0x3fc00
    } else if (exp != 0) {
        exp += 0x1c000
    } else if (mant != 0) {
        exp = 0x1c400
        while (mant and 0x400 == 0) {
            mant = mant shl 1
            exp -= 0x400
        }
        mant = mant and 0x3ff
    }
    return Float.fromBits(((h and 0x8000) shl 16) or ((exp or mant) shl 13))
}
