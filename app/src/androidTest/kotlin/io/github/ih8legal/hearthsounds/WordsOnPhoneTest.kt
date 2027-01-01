package io.github.ih8legal.hearthsounds

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.waitUntilAtLeastOneExists
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Checks and corrects what computers wrote down. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class WordsOnPhoneTest : ScreenTest(details = true) {
    private val corrections get() = (compose.activity.application as App).corrections.mine.value

    @Test
    fun holdingASoundFixesItsWords() {
        openCard("Pandaren Importer")
        scrollTo("Transcript wrong?")
        scrollTo("Attack")
        shot("80-transcript-wrong")
        compose.onAllNodes(hasTestTag("sound-row") and hasText("Attack")).onFirst().performTouchInput { longClick() }
        compose.waitUntilAtLeastOneExists(hasTestTag("words-sheet"), WAIT_MS)
        shot("81-check-the-words")
        text("Fix the words").performClick()
        val field = hasTestTag("words-field")
        compose.waitUntilAtLeastOneExists(field, WAIT_MS)
        compose.onNode(field).performTextReplacement("  Those were truly priceless! ")
        shot("82-fix-the-words")
        text("Save").performScrollTo().performClick()
        text("You have checked it")
        shot("83-words-are-fixed")
        assertEquals(listOf("Those were truly priceless!"), corrections.values.map { it.words })
        Phone.shell("input keyevent KEYCODE_BACK")
        compose.waitUntilDoesNotExist(hasTestTag("words-sheet"), WAIT_MS)
        text("“Those were truly priceless!”")
    }

    @Test
    fun oneLineAfterTheOther() {
        button("Settings").performClick()
        text("Help with the words").performScrollTo().performClick()
        val line = hasTestTag("line-to-check")
        compose.waitUntilAtLeastOneExists(line, WAIT_MS)
        shot("86-fantasy-names")
        text("Least certain").performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(line, WAIT_MS)
        shot("87-least-certain")
        text("All lines").performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(line, WAIT_MS)
        shot("84-help-with-the-words")
        val before = corrections.size
        text("That's right").performScrollTo().performClick()
        compose.waitUntil("it is kept", WAIT_MS) { corrections.size == before + 1 }
        text("Skip").performScrollTo().performClick()
        compose.waitUntilAtLeastOneExists(line, WAIT_MS)
        shot("85-the-next-line")
    }
}
