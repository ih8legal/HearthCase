package io.github.ih8legal.hearthsounds

import io.github.ih8legal.hearthsounds.landing.Ashes
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** How a card burns away. */
class AshesTest {
    private val ashes = Ashes.make()

    private fun left(burnt: Float) = ashes.map { (it * Ashes.HARD + Ashes.left(burnt)).coerceIn(0f, 1f) }

    @Test
    fun `all of the card is there before it burns, and nothing after that`() {
        assertEquals(Ashes.WIDTH * Ashes.HEIGHT, ashes.size)
        assertTrue(left(0f).min() > 0.999f)
        assertTrue(left(1f).max() < 0.001f)
        // It is about even in between, and goes on.
        val shares = listOf(0.25f, 0.5f, 0.75f).map { left(it).average() }
        assertEquals(shares.sortedDescending(), shares)
        assertTrue("$shares", shares[1] in 0.25..0.75)
    }

    @Test
    fun `what burns next glows`() {
        val (soon, later) = listOf(0.05f, 0.5f).map { more ->
            val gone = -Ashes.left(0.4f) / Ashes.HARD
            (gone + 1 / Ashes.HARD + more) * -Ashes.SOFT + Ashes.glows(0.4f)
        }
        assertTrue("$soon", soon > 0.3f)
        assertTrue("$later", later <= 0f)
    }

    @Test
    fun `it burns from the same places each time`() = assertArrayEquals(ashes, Ashes.make(), 0f)
}
