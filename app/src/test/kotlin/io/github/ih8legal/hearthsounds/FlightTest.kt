package io.github.ih8legal.hearthsounds

import io.github.ih8legal.hearthsounds.cards.BoardLook
import io.github.ih8legal.hearthsounds.entrances.Entrance
import io.github.ih8legal.hearthsounds.entrances.Flight
import io.github.ih8legal.hearthsounds.entrances.FlightRoom
import io.github.ih8legal.hearthsounds.entrances.Pose
import kotlinx.serialization.json.Json
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** Minions on their way to the board. */
class FlightTest {
    /** @param at after how many seconds one is how far to the right, above the board, and away from us */
    private fun entrance(vararg at: List<Number>): Entrance {
        val places = at.joinToString { (time, right, high, up) -> "[$time, 1, 0, 0, $right, 0, 1, 0, $high, 0, 0, 1, $up]" }
        return Json.decodeFromString(
            """{"servers": [], "files": [], "pieces": [], "textures": [], "meshes": [], "things": [], "length": 5, "lands": 2,
            "card": {"at": [$places], "when": [[0, 9]]}}""",
        )
    }

    private fun flight(
        dives: Boolean,
        vararg at: List<Number>,
    ) = Flight(entrance(*at), BoardLook.MINION, FlightRoom(LEFT, RIGHT, LOW, HIGH, dives))

    /** The edges of what can be seen of it: left, right, lower and upper. */
    private fun Flight.edges(moment: Double): List<Float> {
        val pose = checkNotNull(at(moment))
        val high = pose.place[7]
        val deep = 1 - high * near
        val size = pose.place[0] / deep
        val (x, y) = (pose.place[3] + pose.lean[0] * high) / deep to (pose.place[11] + pose.lean[1] * high) / deep
        return listOf(x - 0.69f * size, x + 1.02f * size, y - 0.9f * size, y + 1.07f * size)
    }

    private fun assertInside(edges: List<Float>) {
        val (left, right, low, high) = edges
        assertTrue("$edges", left > LEFT - 0.01f && right < RIGHT + 0.01f && low > LOW - 0.01f && high < HIGH + 0.01f)
    }

    @Test
    fun `it lies in its place at the end`() {
        val pose = flight(true, listOf(0, 0, 10, 0), listOf(2, 0, 0, 0)).at(3.0) as Pose
        assertArrayEquals(floatArrayOf(1f, 0f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 0f, 1f, 0f), pose.place, 1e-4f)
        assertArrayEquals(floatArrayOf(0f, 0f), pose.lean, 1e-4f)
    }

    @Test
    fun `what jumps never touches the edge of the screen`() {
        for (dives in listOf(false, true)) {
            for (high in listOf(1, 6, 10, 16, 29)) {
                for ((right, up) in listOf(0.0 to 0.0, 0.3 to 0.2, -0.3 to -0.4)) {
                    val flight = flight(dives, listOf(0, right, high, up), listOf(1.5, 0, high, 0), listOf(2, 0, 0, 0))
                    for (i in 0..60) assertInside(flight.edges(i / 20.0))
                }
            }
        }
    }

    @Test
    fun `it goes to the lower edge at the top of its jump, if it should`() {
        fun lowest(dives: Boolean) = flight(dives, listOf(0, 0, 6, 0), listOf(1.5, 0, 6, 0), listOf(2, 0, 0, 0)).edges(1.0)[2]
        assertEquals(LOW, lowest(true), 0.02f)
        assertTrue("${lowest(false)}", lowest(false) > LOW + 0.1f)
    }

    @Test
    fun `what comes from far away flies in from there`() {
        val flight = flight(false, listOf(0, 20, 3, 0), listOf(2, 0, 3, 0), listOf(2.5, 0, 0, 0))
        assertTrue("It is still behind the edge", flight.edges(0.5)[0] > RIGHT)
        val left = (0..50).map { flight.edges(it / 20.0)[0] }
        assertTrue("$left", left.zipWithNext().all { (before, after) -> after <= before + 0.05f })
        assertInside(flight.edges(1.95))
    }

    @Test
    fun `it never jumps from one place to another`() {
        for (dives in listOf(false, true)) {
            val flight = flight(dives, listOf(0, 9, 3, 5), listOf(1.5, 0, 10, 0), listOf(2, 0, 0, 0))
            val all = (0..200).map { flight.edges(it / 80.0) }
            val most = all.zipWithNext().maxOf { (a, b) -> a.zip(b).maxOf { (x, y) -> abs(x - y) } }
            assertTrue("$most", most < 0.4f)
        }
    }

    @Test
    fun `there is nothing to paint while it isn't there`() = assertNull(flight(true, listOf(0, 0, 0, 0)).at(9.5))

    private companion object {
        /** On a phone. */
        const val LEFT = -1.52f
        const val RIGHT = 1.61f
        const val LOW = -2.04f
        const val HIGH = 1.58f
    }
}
