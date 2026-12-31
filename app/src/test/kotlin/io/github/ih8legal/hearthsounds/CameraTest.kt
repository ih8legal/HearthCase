package io.github.ih8legal.hearthsounds

import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.cards.CardBox
import io.github.ih8legal.hearthsounds.entrances.Camera
import io.github.ih8legal.hearthsounds.entrances.Entrance
import io.github.ih8legal.hearthsounds.entrances.Jump
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

/** Cards that look like on the board, about as large as a card. */
class CameraTest {
    /** @param at after how many seconds something is how far to the right, above the board, and away from us */
    private fun entrance(
        vararg at: List<Number>,
        seen: String = "",
        things: String = "",
    ): Entrance {
        val places = at.joinToString { (time, right, high, up) -> "[$time, 1, 0, 0, $right, 0, 1, 0, $high, 0, 0, 1, $up]" }
        return Json.decodeFromString(
            """{"servers": [], "files": [], "pieces": [], "textures": [], "meshes": [], "things": [$things], "length": 5, "lands": 2,
            "card": {"at": [$places]$seen}}""",
        )
    }

    private fun camera(
        entrance: Entrance,
        look: BoardLook = BoardLook.MINION,
    ) = Camera(entrance, look, REST, ABOVE, BELOW)

    private fun Camera.all() = (0..300).map { at(it / 60.0) }

    private fun assertNeverJumps(all: List<Camera.Sight>) =
        assertTrue("It never jumps", all.zipWithNext().all { (a, b) -> abs(a.wide - b.wide) < 0.15f && abs(a.up - b.up) < 0.15f && abs(a.right - b.right) < 0.15f })

    @Test
    fun `it is close and still when everything is in its place`() {
        val camera = camera(entrance(listOf(0, 0, 0, 0)))
        for (moment in listOf(0.0, 2.5, 5.0, 9.0)) assertEquals(listOf(REST, 0f, 0f), camera.at(moment).numbers())
    }

    @Test
    fun `it never moves for a minion`() {
        val camera = camera(entrance(listOf(0, 9, 8, -5), listOf(1.5, 0, 8, 0), listOf(2, 0, 0, 0)))
        assertTrue(camera.all().all { it.numbers() == listOf(REST, 0f, 0f) })
    }

    /** How much larger than at the end something is that is so far above the board. */
    private fun largest(high: Number) = 1 / (1 - high.toFloat() * camera(entrance(listOf(0, 0, high, 0), listOf(2, 0, 0, 0))).near)

    @Test
    fun `what jumps comes closer than in the game, but not too close`() {
        assertEquals("It hardly leaves the board", 32 / 30f, largest(2), 0.01f)
        assertEquals("It doesn't jump that high", 2f, largest(8), 0.01f)
        assertEquals(2.3f, largest(10), 0.01f)
        assertEquals(2.3f, largest(14), 0.01f)
        assertEquals("It is as large as in the game", 32 / 12f, largest(20), 0.01f)
        assertEquals("It would fill the screen", 4f, largest(28), 0.01f)
        val sizes = (1..56).map { largest(it / 2f) }
        assertTrue("$sizes", sizes.zipWithNext().all { (lower, higher) -> higher > lower - 0.01f })
    }

    @Test
    fun `what is still far away doesn't count`() {
        val far = camera(entrance(listOf(0, 20, 25, 0), listOf(1, 20, 25, 0), listOf(1.1, 0, 0, 0)))
        assertEquals(1 / 32f, far.near, 1e-6f)
    }

    @Test
    fun `it is known how far below the board something can be seen`() {
        fun lowest(vararg at: List<Number>) = Jump(entrance(*at), BoardLook.MINION).lowest
        assertEquals("The lower edge of a minion", 0.89f, lowest(listOf(0, 0, 0, 0)), 0.01f)
        assertEquals("It is a bit larger, and a bit lower", 2.4f, lowest(listOf(0, 0, 2, -1.36), listOf(2, 0, 0, 0)), 0.05f)
        assertTrue("It jumps", lowest(listOf(0, 0, 10, 0), listOf(2, 0, 0, 0)) > 1.8f)
    }

    @Test
    fun `heroes stay as they are in the game`() = assertEquals(1 / 32f, camera(entrance(listOf(0, 0, 10, 0), listOf(2, 0, 0, 0)), BoardLook.HERO).near, 1e-6f)

    @Test
    fun `both heroes can be seen until the new one comes down`() {
        val camera = camera(entrance(listOf(0, 0, 2, 2.7), listOf(1.5, 0, 2, 2.7), listOf(2, 0, 0, 0)), BoardLook.HERO)
        val before = camera.at(1.0)
        val large = before.wide / REST
        assertTrue("The upper edge of the new one", before.up + ABOVE * large > 2.7f * 32 / 30 + 1f)
        assertTrue("The lower edge of the old one", before.up - BELOW * large < -0.9f)
        assertEquals(listOf(REST, 0f, 0f), camera.at(3.6).numbers())
        assertNeverJumps(camera.all())
        val still = camera(entrance(listOf(0, 0, 0, 0)), BoardLook.HERO)
        assertTrue("There is nothing up there", still.all().all { it.numbers() == listOf(REST, 0f, 0f) })
    }

    @Test
    fun `a new hero can also be a picture above the old one`() {
        val picture = """{"mesh": 0, "at": [1, 0, 0, 0, 0, 1, 0, 3.09, 0, 0, 1, 2.44], "paint": {}}"""
        val later = """, "when": [[3, 9]]"""
        val with = camera(entrance(listOf(0, 0, 0, 0), seen = later, things = picture), BoardLook.HERO).at(0.8)
        assertTrue("The upper edge of the picture", with.up + ABOVE * with.wide / REST > 2.44f * 32 / 29 + 1f)
        val without = camera(entrance(listOf(0, 0, 0, 0), seen = later), BoardLook.HERO)
        assertTrue("There is nothing up there", without.all().all { it.numbers() == listOf(REST, 0f, 0f) })
    }

    @Test
    fun `it is at rest before the card takes the place of what is there`() {
        // This one never stays where it belongs.
        val restless = entrance(listOf(0, 1, 9, 2), listOf(4.9, 3, 9, 2))
        val end = camera(restless, BoardLook.HERO).at(restless.isOver.toDouble())
        assertEquals(REST, end.wide, 0.02f)
        assertEquals(0f, end.right, 0.02f)
        assertEquals(0f, end.up, 0.02f)
    }

    private fun Camera.Sight.numbers() = listOf(wide, right, up).map { (it * 1000).roundToInt() / 1000f + 0f }

    @Test
    fun `a hero is there until the new one is in its place for good`() {
        assertEquals(0.0, entrance(listOf(0, 0, 9, 0)).replaces, 0.0)
        assertEquals(2.0, entrance(listOf(0, 0, 0, 0), seen = """, "when": [[0.5, 1], [2, 9]]""").replaces, 1e-6)
        assertEquals(1.65, entrance(listOf(0, 0, 0, 4), listOf(2, 0, 0, 0)).replaces, 0.05)
    }

    @Test
    fun `what is on the board is smaller than the card, and higher up`() {
        for (look in BoardLook.entries) {
            assertTrue("$look ${look.spot.size}", look.spot.size in 0.7f..1.1f)
            assertTrue("$look ${look.spot.up}", look.spot.up in 0.4f..0.8f)
            assertEquals(0f, look.spot.right, 0.05f)
        }
    }

    @Test
    fun `it never looks past the board around a hero`() {
        for ((right, up) in listOf(20 to 0, -20 to 0, 0 to 20, 0 to -20, -20 to -20)) {
            val all = camera(entrance(listOf(0, right, 12, up), listOf(1.9, right, 12, up), listOf(2, 0, 0, 0)), BoardLook.HERO).all()
            assertTrue("It goes back", all.maxOf { it.wide } > REST * 1.4f)
            for (sight in all) {
                val (wide, size) = sight.wide / REST to BoardLook.HERO.inScenes
                val (left, low) = (sight.right - sight.wide / 2) / size to (sight.up - BELOW * wide) / size
                val high = (sight.up + ABOVE * wide) / size
                assertTrue("$right $up: $left, $low, $high", left > CardBox.BOARD.left && left + sight.wide / size < -CardBox.BOARD.left)
                assertTrue("$right $up: $low, $high", low > CardBox.BOARD.bottom && high < CardBox.BOARD.bottom + CardBox.BOARD.height)
            }
        }
    }

    private companion object {
        const val REST = 2.7f
        const val ABOVE = 1.3f
        const val BELOW = 2f
    }
}
