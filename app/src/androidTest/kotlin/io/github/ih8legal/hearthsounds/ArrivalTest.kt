package io.github.ih8legal.hearthsounds

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect as PixelRect
import androidx.activity.compose.setContent
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.height
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.ih8legal.hearthsounds.ui.Arrival
import io.github.ih8legal.hearthsounds.ui.FlyingCard
import io.github.ih8legal.hearthsounds.ui.OwnEntrance
import io.github.ih8legal.hearthsounds.ui.land
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Cards on their way from the library to their pages. */
@RunWith(AndroidJUnit4::class)
class ArrivalTest : ScreenTest(details = true, slams = true) {
    /** Puts what is on the screen at some moments after a card was tapped next to each other. */
    private fun film(
        card: String,
        name: String,
    ) {
        // The first time gets everything on the phone.
        openCard(card)
        shot("$name-page")
        button("Back").performClick()
        val tile = findCard(card)
        compose.waitForIdle()
        Thread.sleep(PICTURES_MS / 2)

        val phone = InstrumentationRegistry.getInstrumentation().uiAutomation
        val rows = (THERE.size + BACK.size) / COLUMNS
        val sheet = Bitmap.createBitmap(COLUMNS * WIDTH, rows * HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        var place = 0

        /** Goes on for so many milliseconds, and adds what is on the screen then. */
        fun add(passed: Long) {
            compose.mainClock.advanceTimeBy(passed)
            Thread.sleep(150) // Until that is on the screen.
            val picture = checkNotNull(phone.takeScreenshot()).copy(Bitmap.Config.ARGB_8888, false)
            val (left, top) = place % COLUMNS * WIDTH to place / COLUMNS * HEIGHT
            canvas.drawBitmap(picture, null, PixelRect(left, top, left + WIDTH, top + HEIGHT), null)
            place++
        }

        compose.mainClock.autoAdvance = false
        tile.performClick()
        for ((i, moment) in THERE.withIndex()) {
            add(moment - (THERE.getOrNull(i - 1) ?: 0L))
            if (moment == FLIES) {
                compose.onNode(hasTestTag("flying card")).assertExists()
                compose.onNodeWithTag("picture").performClick() // This must not open the full screen now.
            }
            if (moment > LANDS) compose.onNode(hasTestTag("flying card")).assertDoesNotExist()
        }
        // Its place in the library must not be empty any more.
        compose.onNodeWithContentDescription("Back").performClick()
        BACK.forEach(::add)
        compose.mainClock.autoAdvance = true
        Phone.save(sheet, "$name-large")
    }

    @Test
    fun anExpensiveCardLandsHard() = film("War Golem", "47-heavy-landing")

    /** What happens on the board after that is in OwnEntranceTest. */
    @Test
    fun aLegendaryMinionFliesToTheBoardToo() = film("N'Zoth, Dream's End", "53-legendary-flight")

    @Test
    fun aCheapCardLandsLightly() = film("Leper Gnome", "48-light-landing")

    @Test
    fun aCardInBetweenAtNight() {
        Phone.shell("cmd uimode night yes")
        film("Chillwind Yeti", "49-medium-landing")
    }

    @Test
    fun aLocationHasAnotherFrameOnTheBoard() = film("Forge of Origination", "57-location")

    @Test
    fun aSpellOnlyGoesToItsPage() = film("Fireball", "50-spell")

    @Test
    fun aStartingHeroFindsAnEmptyPlace() = film("Uther Lightbringer", "59-starting-hero")

    @Test
    fun aWeaponIsPutDownAndTakenOut() = film("Fiery War Axe", "58-weapon")

    private fun change(what: () -> Unit) =
        compose.runOnUiThread {
            what()
            Snapshot.sendApplyNotifications()
        }

    /** Shows cards only on their way, and stops the time. `start` gets the name of one, and whether it waits for its sound. */
    private fun onlyFlying(use: (start: (String, Boolean) -> Arrival) -> Unit) {
        button("change set") // Now the list is there.
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as App
        val index = runBlocking { app.repository.load().getOrThrow() }
        var arrival by mutableStateOf<Arrival?>(null)
        compose.runOnUiThread { compose.activity.setContent { arrival?.let { FlyingCard(it, index) } } }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        use { card, waits ->
            val new = Arrival(index.cards.first { it.name == card }, Rect(0f, 900f, 300f, 1_320f), waits)
            new.to = Rect(200f, 100f, 800f, 940f)
            new.hasToken = true // It can be painted in time, however slow the emulator is.
            change { arrival = new }
            new
        }
        compose.mainClock.autoAdvance = true
    }

    @Test
    fun aCardWaitsForItsSoundButNotForLong() =
        onlyFlying { start ->
            val ready = start("Chillwind Yeti", false)
            compose.mainClock.advanceTimeBy(LANDS)
            assertTrue(ready.hasLanded)

            // It comes down as soon as the sound is there,
            val waiting = start("Chillwind Yeti", true)
            compose.mainClock.advanceTimeBy(LANDS)
            assertFalse(waiting.hasLanded)
            change { waiting.hasSound = true }
            compose.mainClock.advanceTimeBy(FALLS)
            assertTrue(waiting.hasLanded)

            // or the board, because it would lie on nothing before that,
            val above = start("Chillwind Yeti", false)
            change { above.hasGround = false }
            compose.mainClock.advanceTimeBy(LANDS)
            assertFalse(above.hasLanded)
            change { above.hasGround = true }
            compose.mainClock.advanceTimeBy(FALLS)
            assertTrue(above.hasLanded)

            // and also when that takes too long.
            val late = start("Chillwind Yeti", true)
            compose.mainClock.advanceTimeBy(LANDS + 2_700)
            assertFalse(late.hasLanded)
            compose.mainClock.advanceTimeBy(FALLS)
            assertTrue(late.hasLanded)
        }

    @Test
    fun aSpellWaitsForItsSoundToo() =
        onlyFlying { start ->
            val ready = start("Fireball", false)
            compose.mainClock.advanceTimeBy(LANDS)
            assertTrue(ready.hasLanded)
            val waiting = start("Fireball", true)
            compose.mainClock.advanceTimeBy(LANDS)
            assertFalse(waiting.hasLanded)
            change { waiting.hasSound = true }
            compose.mainClock.advanceTimeBy(FALLS + 70)
            assertTrue(waiting.hasLanded)
        }

    /** Lets cards come into play in their own way, and stops the time. `start` gets whether one waits for its sound. */
    private fun onTheBoard(
        card: String = "King Plush",
        use: (start: (Boolean) -> Arrival) -> Unit,
    ) {
        button("change set") // Now the list is there.
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as App
        val index = runBlocking { app.repository.load().getOrThrow() }
        var arrival by mutableStateOf<Arrival?>(null)
        compose.runOnUiThread { compose.activity.setContent { arrival?.let { LaunchedEffect(it) { it.land(app, index) } } } }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        use { waits ->
            Arrival(index.cards.first { it.name == card }, Rect(0f, 900f, 300f, 1_320f), waits).also {
                change {
                    it.isInPlace = true // There is nothing here that could show it on its way.
                    arrival = it
                }
            }
        }
        compose.mainClock.autoAdvance = true
    }

    @Test
    fun aCardWithItsOwnEntranceFliesToTheBoardFirst() =
        onlyFlying { start ->
            val arrival = start("King Plush", false)
            compose.mainClock.advanceTimeBy(FALLS / 2)
            assertTrue(arrival.isFlying)
            assertEquals("Only one of it can be seen", 0f, arrival.change)
            compose.mainClock.advanceTimeBy(LANDS)
            assertFalse(arrival.isFlying)
            assertEquals("Now it lies on its page", 1f, arrival.change)
            assertTrue("It can burn there", arrival.isBurning)
        }

    @Test
    fun aCardWithItsOwnEntranceBurnsAwayOnTheBoard() =
        onTheBoard { start ->
            val arrival = start(false)
            arrival.to = Rect(200f, 100f, 800f, 940f)
            compose.mainClock.advanceTimeBy(LANDS)
            assertFalse("It doesn't fly", arrival.isFlying)
            assertNull("It doesn't slam", arrival.landing)
            // It smolders there until its entrance can start.
            assertEquals(1f, arrival.change)
            assertTrue("${arrival.burnt}", arrival.burnt > 0f)
            compose.mainClock.advanceTimeBy(5 * LANDS)
            assertTrue("${arrival.burnt}", arrival.burnt < 0.5f)
            assertFalse(arrival.hasLanded)
            change { checkNotNull(arrival.own).isReady = true }
            compose.mainClock.advanceTimeBy(BURNS)
            assertTrue("${arrival.burnt}", arrival.burnt in 0.5f..0.98f)
            assertFalse(arrival.hasLanded)
            compose.mainClock.advanceTimeBy(LANDS)
            assertTrue(arrival.hasLanded)
            assertEquals("Now there is only the minion", 0f, arrival.change)
        }

    @Test
    fun whatLandsTurnsBackIntoTheCard() =
        onTheBoard("Chillwind Yeti") { start ->
            val arrival = start(false)
            compose.mainClock.advanceTimeBy(LANDS)
            assertFalse("It hasn't come down yet", arrival.hasLanded || arrival.isOver)
            change { arrival.hasLanded = true }
            compose.mainClock.advanceTimeBy(LANDS)
            assertEquals("It stays for a moment", 0f, arrival.change)
            compose.mainClock.advanceTimeBy(LANDS)
            assertTrue("${arrival.change}", arrival.change in 0.1f..0.99f)
            compose.mainClock.advanceTimeBy(LANDS)
            assertTrue(arrival.isOver)

            // Whoever has seen enough of it doesn't have to wait.
            val hurried = start(false)
            change { hurried.hasLanded = true }
            compose.mainClock.advanceTimeBy(FALLS)
            change { hurried.skip() }
            compose.mainClock.advanceTimeBy(LANDS + FALLS)
            assertTrue(hurried.isOver)
        }

    @Test
    fun aCardStaysIfItsEntranceIsNotReadyInTime() =
        onTheBoard { start ->
            val late = start(false)
            compose.mainClock.advanceTimeBy((OwnEntrance.patience * 1000).toLong() + LANDS)
            val missing = start(true)
            change { missing.own = null }
            compose.mainClock.advanceTimeBy(LANDS)
            assertFalse("Its sound isn't there yet", missing.isOver)
            change { missing.hasSound = true }
            compose.mainClock.advanceTimeBy(LANDS)
            for (arrival in listOf(late, missing)) {
                assertTrue(arrival.isOver)
                assertEquals(listOf(1f, 0f), listOf(arrival.change, arrival.burnt))
            }
        }

    @Test
    fun aTapLeavesOutTheEntrance() =
        onTheBoard { start ->
            val waiting = start(true)
            compose.mainClock.advanceTimeBy(LANDS)
            change { waiting.skip() }
            compose.mainClock.advanceTimeBy(LANDS)
            assertTrue("It just stays", waiting.isOver)
            // Once it burns, it has to come back out of the minion.
            for (taps in listOf(false, true)) {
                val arrival = start(false)
                val own = checkNotNull(arrival.own as? OwnEntrance)
                change { own.isReady = true }
                compose.mainClock.advanceTimeBy(BURNS)
                if (taps) change { arrival.skip() }
                compose.mainClock.advanceTimeBy(LANDS)
                assertSame(own, arrival.own)
                change {
                    own.start(isOver = 4.0)
                    repeat(10) { own.goOn(OwnEntrance.LONGEST) }
                }
                assertEquals(if (taps) 1f else 0f, own.change)
            }
        }

    @Test
    fun aCardThatIsHigherThanTheScreenKeepsItsSize() {
        button("change set") // Now the list is there.
        Phone.layOnItsSide()
        button("change set")
        val search = compose.onNode(hasSetTextAction())
        search.performTextReplacement("Chillwind Yeti")
        search.performImeAction() // The keyboard leaves no room for any cards.
        val tile = button("Chillwind Yeti")
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        tile.performClick()
        compose.mainClock.advanceTimeBy(FLIES)
        val flying = compose.onNodeWithTag("flying card").getUnclippedBoundsInRoot()
        compose.mainClock.autoAdvance = true
        button("Back")
        val landed = compose.onNode(hasContentDescription("Chillwind Yeti") and hasClickAction()).getUnclippedBoundsInRoot()
        val screen = compose.onRoot().getUnclippedBoundsInRoot()
        assertTrue("$landed on $screen", landed.height > screen.height)
        assertEquals(landed, flying)
    }

    private companion object {
        const val COLUMNS = 8
        const val WIDTH = 300
        const val HEIGHT = 667
        const val FLIES = 304L

        /** Its page has to be there before it can start, and the flight takes a bit more than half a second. */
        const val LANDS = 750L

        /** It takes less than this from above its place. */
        const val FALLS = 330L

        /** By then a part of a card that comes into play in its own way has burnt. */
        const val BURNS = 250L

        /** In milliseconds after the tap. */
        val THERE = listOf(32L, 160L, 208L, 256L, FLIES, 368L, 464L, 528L, 592L, 704L, 1_104L, 1_696L, 1_840L, 1_984L, 2_128L, 2_608L)

        /** The same on the way back to the library, but each after the one before. */
        val BACK = listOf(48L, 48L, 48L, 48L, 48L, 48L, 48L, 200L)
    }
}
