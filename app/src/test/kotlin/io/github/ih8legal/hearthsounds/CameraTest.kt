package io.github.ih8legal.hearthsounds

import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.entrances.Camera
import io.github.ih8legal.hearthsounds.entrances.Entrance
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Cards that look like on the board, about as large as a card. */
class CameraTest {
    /** @param at after how many seconds something is how far to the right, above the board, and away from us */
    private fun entrance(
        vararg at: List<Number>,
        seen: String = "",
    ): Entrance {
        val places = at.joinToString { (time, right, high, up) -> "[$time, 1, 0, 0, $right, 0, 1, 0, $high, 0, 0, 1, $up]" }
        return Json.decodeFromString(
            """{"servers": [], "files": [], "pieces": [], "textures": [], "meshes": [], "things": [], "length": 5, "lands": 2,
            "card": {"at": [$places]$seen}}""",
        )
    }

    private fun camera(
        entrance: Entrance,
        look: BoardLook = BoardLook.MINION,
    ) = Camera(entrance, look, REST, TALL)

    @Test
    fun `it is close when everything is in its place`() {
        val camera = camera(entrance(listOf(0, 0, 0, 0)))
        for (moment in listOf(0.0, 2.5, 5.0, 9.0)) {
            val sight = camera.at(moment)
            assertEquals(REST, sight.wide, 1e-3f)
            assertEquals(0f, sight.up, 1e-3f)
        }
    }

    @Test
    fun `it goes back for what is above the board or far away, but never looks to the side`() {
        val camera = camera(entrance(listOf(0, 4, 8, -5), listOf(1, 4, 8, -5), listOf(2, 0, 0, 0)))
        assertTrue(camera.at(0.5).wide > 2 * REST)
        assertEquals(REST, camera.at(3.0).wide, 1e-3f)
        val all = (0..300).map { camera.at(it / 60.0) }
        assertTrue("It always looks at the same place", all.all { it.up == 0f })
        assertTrue("It never jumps", all.zipWithNext().all { (a, b) -> abs(a.wide - b.wide) < 0.2f })
    }

    @Test
    fun `a hero never changes its size, and it looks up until the new one comes down`() {
        val camera = camera(entrance(listOf(0, 0, 2, 2.7), listOf(1.5, 0, 2, 2.7), listOf(2, 0, 0, 0)), BoardLook.HERO)
        val all = (0..300).map { camera.at(it / 60.0) }
        assertTrue(all.all { it.wide == REST })
        assertEquals(0f, all.first().up, 1e-3f)
        assertTrue("${camera.at(1.0).up}", camera.at(1.0).up > 0.9f)
        assertEquals(0f, camera.at(2.6).up, 1e-3f)
        assertTrue("It never jumps", all.zipWithNext().all { (a, b) -> abs(a.up - b.up) < 0.09f })
        val still = camera(entrance(listOf(0, 0, 0, 0)), BoardLook.HERO)
        assertTrue("There is nothing up there", (0..50).all { still.at(it / 10.0).up == 0f })
    }

    @Test
    fun `there is more to see before anything is there, but not once it is gone`() {
        val camera = camera(entrance(listOf(0, 0, 0, 0), seen = """, "when": [[2, 3]]"""))
        assertTrue(camera.at(0.5).wide > 1.4f * REST)
        assertEquals(REST, camera.at(4.0).wide, 1e-3f)
    }

    @Test
    fun `a hero is there until the new one is in its place for good`() {
        assertEquals(0.0, entrance(listOf(0, 0, 9, 0)).replaces, 0.0)
        assertEquals(2.0, entrance(listOf(0, 0, 0, 0), seen = """, "when": [[0.5, 1], [2, 9]]""").replaces, 1e-6)
        assertEquals(1.65, entrance(listOf(0, 0, 0, 4), listOf(2, 0, 0, 0)).replaces, 0.05)
    }

    @Test
    fun `a card and what it is on the board have their art in the same place while one becomes the other`() {
        for (look in BoardLook.entries) {
            assertEquals("The card is where it belongs in the end", listOf(1f, 0f, 0f), look.card(1f).let { listOf(it.size, it.right, it.up) })
            assertTrue("It is larger on the board", look.at(0f).size > look.at(1f).size)
            assertEquals(BoardLook.MIDDLE, look.at(0f).up, 0f)
            val end = look.at(1f)
            for (change in listOf(0f, 0.3f, 0.8f)) {
                val (token, card) = look.at(change) to look.card(change)
                assertEquals(token.size, end.size * card.size, 1e-5f)
                assertEquals(token.right, card.right + end.right * card.size, 1e-5f)
                assertEquals(token.up, card.up + end.up * card.size, 1e-5f)
            }
        }
    }

    private companion object {
        const val REST = 2.7f
        const val TALL = 1.1f
    }
}
