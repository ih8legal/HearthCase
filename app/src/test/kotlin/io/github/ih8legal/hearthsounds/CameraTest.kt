package io.github.ih8legal.hearthsounds

import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.cards.CardBox
import io.github.ih8legal.hearthsounds.entrances.Camera
import io.github.ih8legal.hearthsounds.entrances.Entrance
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
    fun `it follows a minion without going back for it`() {
        val camera = camera(entrance(listOf(0, 3, 0, -3), listOf(1.5, 3, 0, -3), listOf(2, 0, 0, 0)))
        val all = camera.all()
        assertTrue("What it sees keeps its size", all.all { it.wide == REST })
        assertTrue("${camera.at(1.0).right}", camera.at(1.0).right > 2f)
        assertTrue("${camera.at(1.0).up}", camera.at(1.0).up < -1f)
        assertEquals(listOf(REST, 0f, 0f), camera.at(3.5).numbers())
        assertNeverJumps(all)
    }

    @Test
    fun `it goes back for what would look larger than at the end`() {
        val camera = camera(entrance(listOf(0, 0, 8, 0), listOf(1.5, 0, 8, 0), listOf(2, 0, 0, 0)))
        // This is a third larger, because it is a quarter of the way to the camera.
        assertEquals(REST * 4 / 3, camera.at(0.5).wide, 0.01f)
        assertEquals(REST, camera.at(3.5).wide, 1e-3f)
        assertNeverJumps(camera.all())
    }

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
        val end = camera(restless).at(restless.isOver.toDouble())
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
