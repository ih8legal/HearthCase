package io.github.ih8legal.hearthsounds

import io.github.ih8legal.hearthsounds.data.ALL_CARDS
import io.github.ih8legal.hearthsounds.data.ALL_CLASSES
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardSound
import io.github.ih8legal.hearthsounds.data.Line
import io.github.ih8legal.hearthsounds.ui.Choice
import io.github.ih8legal.hearthsounds.ui.Results
import org.junit.Assert.assertEquals
import org.junit.Test

class ResultsTest {
    @Test
    fun `a line that a hero and a card share is on the pages of both`() {
        fun line(
            card: String,
            classId: String,
        ) = Line(Card(card, card, "BE", listOf(classId), "MINION", "RARE"), CardSound(1, "Play", listOf("clip")), "Hello")
        val results = Results(Choice(ALL_CARDS, "hello"), listOf(ALL_CLASSES, "MAGE", "NEUTRAL"), emptyList(), listOf(line("Jaina", "MAGE"), line("Yeti", "NEUTRAL")))

        fun names(page: String) = results.lines(page)?.map { it.card.name }
        assertEquals("only once among all", listOf("Jaina"), names(ALL_CLASSES))
        assertEquals(listOf("Jaina"), names("MAGE"))
        assertEquals(listOf("Yeti"), names("NEUTRAL"))
    }
}
