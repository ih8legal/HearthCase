package io.github.ih8legal.hearthsounds

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith

/** Marks cards and sounds with a heart, and puts them on a board. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class FavoritesOnPhoneTest : ScreenTest(details = true) {
    private val pad = hasTestTag("pad")

    private fun tab(name: String) {
        compose.waitUntilAtLeastOneExists(hasText(name) and isTab, WAIT_MS)
        compose.onNode(hasText(name) and isTab).performClick()
        compose.waitForIdle()
    }

    private fun love(
        card: String,
        vararg sounds: String,
    ) {
        openCard(card)
        button("Add $card to your favorites").performClick()
        button("Remove $card from your favorites")
        for (sound in sounds) {
            scrollTo(sound)
            button("Add $sound to your favorites").performClick()
            button("Remove $sound from your favorites")
        }
    }

    @Test
    fun soundsOnBoardsAndCards() {
        tab("Favorites")
        text("No favorite sounds yet")
        shot("70-no-favorites")
        tab("Cards")

        love("King Krush", "Play", "Attack")
        shot("71-hearts")
        button("Back").performClick()
        love("War Golem", "Play", "Death")
        button("Back").performClick()

        tab("Favorites")
        tab("Sounds 4")
        shot("72-favorite-sounds")

        // Onto a new board, from the menu of a sound.
        compose.onNode(pad and hasText("Attack")).performTouchInput { longClick() }
        text("Remove from favorites")
        shot("73-sound-menu")
        text("New board").performClick()
        compose.waitUntilAtLeastOneExists(hasSetTextAction(), WAIT_MS)
        compose.onNode(hasSetTextAction()).performTextInput("Roars")
        text("Save").performClick()
        compose.waitUntilDoesNotExist(hasSetTextAction(), WAIT_MS)
        shot("74-sound-on-a-board")
        Phone.shell("input keyevent KEYCODE_BACK")
        compose.waitUntilDoesNotExist(hasText("Remove from favorites"), WAIT_MS)
        text("Roars").performClick()
        compose.waitForIdle()
        compose.onAllNodes(pad).assertCountEquals(1)

        // A tap plays it, like on the card's page.
        val player = (compose.activity.application as App).player
        val middle = compose.onNode(pad).fetchSemanticsNode().boundsInWindow.center
        Phone.shell("input tap ${middle.x.toInt()} ${middle.y.toInt()}")
        compose.waitUntil("the pad plays", WAIT_MS) { (player.playback.value?.progress ?: 0f) > 0.2f }
        Phone.screenshot("75-playing-pad")
        compose.waitUntil("the sound ends", WAIT_MS) { player.playback.value == null }

        tab("Cards 2")
        shot("76-favorite-cards")
        button("King Krush").performClick()
        button("Remove King Krush from your favorites").performClick()
        button("Back").performClick()
        tab("Cards 1")
    }

    @Test
    fun theBarMakesRoom() {
        val bar = compose.onNodeWithTag("home-bar")
        button("change set")
        compose.waitUntilAtLeastOneExists(hasTestTag("home-bar"), WAIT_MS)
        bar.assertIsDisplayed()
        shot("77-bottom-bar")
        val cards = compose.onAllNodes(hasScrollToNodeAction() and isOnScreen and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)).onFirst()
        cards.performTouchInput { swipeUp(startY = centerY) } // Below that is the bar.
        compose.waitForIdle()
        bar.assertIsNotDisplayed()
        shot("78-bar-is-away")
        cards.performTouchInput { swipeDown(endY = centerY) }
        compose.waitForIdle()
        bar.assertIsDisplayed()
    }
}
