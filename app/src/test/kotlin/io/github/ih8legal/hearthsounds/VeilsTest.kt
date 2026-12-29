package io.github.ih8legal.hearthsounds

import io.github.ih8legal.hearthsounds.entrances.Entrance
import io.github.ih8legal.hearthsounds.entrances.Veils
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What is in front of a minion that has landed, and shouldn't stay there. */
class VeilsTest {
    private val nothing = floatArrayOf(1f, 1f, 1f, 1f)

    private fun veils(vararg things: String) =
        Veils(
            Json.decodeFromString<Entrance>(
                """{"servers": [], "files": [], "pieces": [], "textures": [], "meshes": [], "length": 5, "lands": 2,
                "card": {"at": [1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0]}, "things": [${things.joinToString()}]}""",
            ),
        )

    private fun cloud(
        size: Float,
        blend: String = "[5, 10, 1, 10]",
        right: Int = 0,
    ) = """{"at": [1, 0, 0, $right, 0, 1, 0, 0, 0, 0, 1, 0], "blend": $blend, "paint": {}, "system":
        {"lasts": 1, "most": 9, "life": 1, "speed": 0, "size": $size, "color": [1, 1, 1, 1], "grows": [[0, 0.5], [1, 2]]}}"""

    @Test
    fun `clouds in front of the minion get thin once it has landed`() {
        val veils = veils(cloud(1f), cloud(1f, blend = "[1, 10, 1, 10]"))
        assertArrayEquals(nothing, veils.at(0, 2.1), 0f)
        val later = veils.at(0, 3.0)
        assertArrayEquals("Only its alpha changes", floatArrayOf(1f, 1f, 1f), later.take(3).toFloatArray(), 0f)
        assertTrue(later[3] < 0.2f)
        assertTrue("Its colors have the alpha in them", veils.at(1, 3.0).all { it == later[3] })
    }

    @Test
    fun `black smoke gets thin as well`() {
        val smoke = cloud(1f).replace(""""paint": {}""", """"paint": {"color": [0, 0, 0, 1]}""")
        val veils = veils(smoke)
        assertEquals(0.6f, veils.at(0, 1.0)[3], 1e-5f)
        assertTrue(veils.at(0, 4.0)[3] < 0.1f)
    }

    @Test
    fun `small ones, light, and what is somewhere else stay as they are`() {
        val veils = veils(cloud(0.3f), cloud(1f, blend = "[5, 1, 0, 1]"), cloud(1f, right = 4))
        for (thing in 0..2) assertArrayEquals(nothing, veils.at(thing, 4.0), 0f)
    }

    @Test
    fun `something that lies on the minion for good gets thin too`() {
        fun square(high: Float) = """{"mesh": -1, "at": [2, 0, 0, 0, 0, 2, 0, $high, 0, 0, 2, 0], "blend": [5, 10, 1, 10], "paint": {}}"""
        val veils = veils(square(1f), square(0.05f))
        assertTrue(veils.at(0, 4.0)[3] < 0.2f)
        assertArrayEquals("This one is around it", nothing, veils.at(1, 4.0), 0f)
    }

    @Test
    fun `a shadow never is a black hole`() {
        fun shadow(
            color: String,
            blend: Int = 2,
        ) = """{"mesh": -1, "at": [2, 0, 0, 0, 0, 2, 0, 0, 0, 0, 2, 0], "blend": [$blend, 10, 1, 10], "paint": {"color": $color}}"""
        val veils = veils(shadow("[[0, 0, 0, 0, 0], [2, 0, 0, 0, 3]]"), shadow("[0, 0, 0, 0.5]"), shadow("[0.5, 0.2, 0.1, 1]"), shadow("[0, 0, 0, 1]", blend = 5))
        assertEquals("There can't be more than all of its alpha", 0.6f, veils.at(0, 1.0)[3], 1e-5f)
        for (thing in 1..2) assertArrayEquals(nothing, veils.at(thing, 1.0), 0f)
        assertEquals("What flies above the board has one like this", 0.6f, veils.at(3, 1.0)[3], 1e-5f)
    }
}
