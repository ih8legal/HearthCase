package io.github.ih8legal.hearthsounds

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith

/** Looks at what nobody can collect: where players met it, a boss, and his place among the favorites. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class NpcTest : ScreenTest(details = true) {
    private fun tab(name: String) {
        compose.waitUntilAtLeastOneExists(hasText(name) and isTab, WAIT_MS)
        compose.onNode(hasText(name) and isTab).performClick()
        compose.waitForIdle()
    }

    @Test
    fun aBossOfAnAdventure() {
        tab("NPCs")
        text("Curse of Naxxramas")
        shot("64-npc-places")
        text("Curse of Naxxramas").performClick()
        waitForPage("Naxxramas")
        shot("65-npcs-of-a-place")

        val search = compose.onNode(hasSetTextAction())
        search.performTextReplacement(BOSS)
        search.performImeAction()
        val boss = hasContentDescription(BOSS) and isOnScreen
        compose.waitUntilAtLeastOneExists(boss, WAIT_MS)
        compose.waitUntilDoesNotExist(hasContentDescription("Maexxna") and isOnScreen, WAIT_MS)
        compose.onAllNodes(boss).onFirst().performClick()
        button("Back")
        shot("66-boss")
        scrollTo("During the fight")
        shot("67-what-a-boss-says")
        button("Add $BOSS to your favorites").performClick()
        button("Remove $BOSS from your favorites")
        button("Back").performClick()

        tab("Favorites")
        // Another test may have left some there.
        val cards = hasText("Cards ", substring = true) and isTab
        compose.waitUntilAtLeastOneExists(cards, WAIT_MS)
        compose.onNode(cards).performClick()
        button(BOSS)
        shot("68-favorite-boss")
        button(BOSS).performClick()
        button("Remove $BOSS from your favorites").performClick()
        button("Back").performClick()

        // The cards are still the way they were.
        tab("Cards")
        waitForPage("All")
        button("All cards, change set")
    }

    private companion object {
        const val BOSS = "Kel'Thuzad"
    }
}
