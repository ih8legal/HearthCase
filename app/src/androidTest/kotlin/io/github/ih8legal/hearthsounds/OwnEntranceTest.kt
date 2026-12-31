package io.github.ih8legal.hearthsounds

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.os.SystemClock
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.ih8legal.hearthsounds.ui.OwnEntrance
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs

/** The best minions come into play in their own way, and so do heroes that replace the one before. */
@RunWith(AndroidJUnit4::class)
class OwnEntranceTest : OutsideTest() {
    /**
     * Taps a card in the library, and puts what happens then next to each other, until nothing changes any longer.
     *
     * @return how many different pictures there were
     */
    private fun film(
        card: String,
        name: String,
    ): Int {
        search(card)
        place(card)
        animations(1f)
        Thread.sleep(PICTURES_MS)
        tap(card)
        val pictures = mutableListOf<Bitmap>()
        val end = SystemClock.uptimeMillis() + FILM_MS
        var changed = SystemClock.uptimeMillis()
        while (SystemClock.uptimeMillis() < end && (pictures.size < 2 || SystemClock.uptimeMillis() - changed < STILL_MS)) {
            val screen = phone.takeScreenshot()?.copy(Bitmap.Config.ARGB_8888, false) ?: continue // It is busy.
            val picture = createBitmap(WIDTH, HEIGHT)
            Canvas(picture).drawBitmap(screen, Rect(0, 0, screen.width, screen.width * HEIGHT / WIDTH), Rect(0, 0, WIDTH, HEIGHT), null)
            if (pictures.isNotEmpty() && picture.isLike(pictures.last())) continue
            pictures += picture
            changed = SystemClock.uptimeMillis()
        }
        val sheet = createBitmap(COLUMNS * WIDTH, ROWS * HEIGHT)
        val shown = COLUMNS * ROWS
        for (i in 0 until minOf(shown, pictures.size)) {
            val picture = pictures[if (pictures.size <= shown) i else i * (pictures.size - 1) / (shown - 1)]
            Canvas(sheet).drawBitmap(picture, (i % COLUMNS * WIDTH).toFloat(), (i / COLUMNS * HEIGHT).toFloat(), null)
        }
        Phone.save(sheet, "$name-large")
        Phone.report("${pictures.size} different pictures of how $card comes into play")
        return pictures.size
    }

    /** The clock at the top of the screen may change. */
    private fun Bitmap.isLike(other: Bitmap): Boolean {
        fun Bitmap.numbers() = IntArray(WIDTH * (HEIGHT - CLOCK)).also { getPixels(it, 0, WIDTH, 0, CLOCK, WIDTH, HEIGHT - CLOCK) }
        val (mine, others) = numbers() to other.numbers()
        return mine.indices.count { abs(Color.green(mine[it]) - Color.green(others[it])) > 12 } < mine.size / 200
    }

    /** Only once nothing covers the card any longer, a swipe goes to its next view. */
    private fun assertThatItIsOver() {
        val end = SystemClock.uptimeMillis() + WAIT_MS
        while (!isChosen("Golden card") && SystemClock.uptimeMillis() < end) {
            Phone.shell("input swipe 900 500 200 500 200")
            Thread.sleep(1_000)
        }
        assertTrue(isChosen("Golden card"))
    }

    @Test
    fun aLegendaryMinionComesIntoPlayInItsOwnWay() {
        OwnEntrance.patience = 90f
        open(slams = true) {
            val pictures = film("Deathwing", "54-own-entrance")
            assertTrue("Only $pictures pictures", pictures >= WHOLE_ENTRANCE)
            assertThatItIsOver()
        }
    }

    @Test
    fun whatIsBelowTheBoardCanBeUsedMeanwhile() {
        OwnEntrance.patience = 90f
        open(slams = true) {
            // This one jumps over what is below the board. Everything for it is on the phone the second time.
            assertTrue(film("Deathwing", "54-own-entrance-below") >= WHOLE_ENTRANCE)
            tap("Back")
            tap("Deathwing")
            place("Back")
            Thread.sleep(PICTURES_MS)
            assertTrue("The entrance plays", change(MOMENT_MS) > MOVES)
            choose("Art")
            assertTrue("It still does", change(MOMENT_MS) > MOVES)
        }
    }

    @Test
    fun aMinionBurstsThroughTheBoard() {
        OwnEntrance.patience = 90f
        open(slams = true) {
            // The hole is a hidden picture, and another one says what shape it has.
            val pictures = film("Ragnaros the Firelord", "56-hidden-pictures")
            assertTrue("Only $pictures pictures", pictures >= WHOLE_ENTRANCE)
            assertThatItIsOver()
        }
    }

    @Test
    fun aHeroReplacesTheOneBefore() {
        OwnEntrance.patience = 90f
        open(slams = true) {
            // The first one is a picture above the old one before he is there, and all of the board is behind the second.
            for ((hero, name) in listOf("Scourgelord Garrosh" to "55-hero", "Lightforged Cariel" to "55-hero-from-far-away")) {
                val pictures = film(hero, name)
                assertTrue("Only $pictures pictures of $hero", pictures >= WHOLE_ENTRANCE)
                assertThatItIsOver()
                tap("Back")
            }
        }
    }

    @Test
    fun aWeaponIsMadeNextToItsHero() {
        OwnEntrance.patience = 90f
        open(slams = true) {
            val pictures = film("Blade of The Black Empire", "60-weapon-entrance")
            assertTrue("Only $pictures pictures", pictures >= WHOLE_ENTRANCE)
            assertThatItIsOver()
        }
    }

    @Test
    fun withoutAnimationsTheCardIsJustThere() {
        open(slams = true) {
            search("King Plush")
            place("King Plush")
            animations(0f)
            tap("King Plush")
            place("Back")
            Thread.sleep(PICTURES_MS)
            // The second time, everything is on the phone already, and nothing appears late.
            tap("Back")
            tap("King Plush")
            place("Back")
            // A slow phone may still be painting the page. An entrance goes on for longer than that.
            Thread.sleep(MOMENT_MS)
            assertFalse("nothing moves", change() > MOVES)
            assertThatItIsOver()
        }
    }

    private companion object {
        const val PICTURES_MS = 4_000L
        const val MOMENT_MS = 700L

        /** A film is over when nothing has changed for longer than it takes to load an entrance, or after a minute. */
        const val STILL_MS = 20_000L
        const val FILM_MS = 90_000L

        /** A card that doesn't move makes up to seven: the library, and its page while that appears. */
        const val WHOLE_ENTRANCE = 20
        const val COLUMNS = 6
        const val ROWS = 4
        const val WIDTH = 300
        const val HEIGHT = 510

        /** Up to here there is the clock. */
        const val CLOCK = 20
    }
}
