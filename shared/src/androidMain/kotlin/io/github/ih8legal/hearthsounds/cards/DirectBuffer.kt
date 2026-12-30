package io.github.ih8legal.hearthsounds.cards

import java.nio.Buffer
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** A copy that code outside of Java can read. */
fun directBuffer(
    bytes: ByteArray,
    start: Int = 0,
    size: Int = bytes.size,
): ByteBuffer {
    val buffer = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder()).put(bytes, start, size)
    (buffer as Buffer).rewind() // ByteBuffer has its own rewind() only on newer phones.
    return buffer
}
