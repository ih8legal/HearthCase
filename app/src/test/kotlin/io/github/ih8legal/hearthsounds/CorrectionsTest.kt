package io.github.ih8legal.hearthsounds

import io.github.ih8legal.hearthsounds.data.ALL_CARDS
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.Correction
import io.github.ih8legal.hearthsounds.data.Corrections
import io.github.ih8legal.hearthsounds.data.Filters
import io.github.ih8legal.hearthsounds.data.GameFiles
import io.github.ih8legal.hearthsounds.data.HeardName
import io.github.ih8legal.hearthsounds.data.saying
import io.github.ih8legal.hearthsounds.data.words
import io.github.ih8legal.hearthsounds.ui.LibrarySettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CorrectionsTest {
    private val kept =
        object : LibrarySettings {
            val all = mutableMapOf<String, String>()

            override fun has(key: String) = key in all

            override fun boolean(
                key: String,
                fallback: Boolean,
            ) = fallback

            override fun string(key: String) = all[key]

            override fun putBoolean(
                key: String,
                value: Boolean,
            ) = Unit

            override fun putString(
                key: String,
                value: String,
            ) {
                all[key] = value
            }
        }

    private val rows = "0\tEntrance\tVO_Play\tHorns\n0\tPlay\tVO_Play\n0\tAttack\tVO_Attack\n0\tDeath\tVO_Death\n0\tMusic\tHorns\n0\tHello\tVO_Game\n0\tBoth\tVO_Play\tVO_Death"
    private val index =
        CardIndex(
            schema = 13,
            built = "",
            art = "",
            groups = emptyList(),
            sets = emptyList(),
            cards = listOf(Card("A", "Maiev", "S", listOf("ROGUE"), "MINION", "RARE", rows = rows)),
            game = GameFiles("1", emptyList(), emptyList(), emptyMap(), ""),
            wordRows = "VO_Game\tHello!",
            heardRows = "VO_Play\tThis is for Jared!\t\tJared>Jarod|Jarodus,+Maiev\nVO_Attack\t\t?\t\tKill Hall!\tKillhall",
        )

    private fun sound(label: String) = index.cards.single().sounds.first { it.label == label }

    @Test
    fun `what is known about a voice`() {
        val play = checkNotNull(index.heard("VO_Play"))
        assertEquals("This is for Jared!", play.words)
        assertEquals(listOf(HeardName("Jared", false, listOf("Jarod", "Jarodus")), HeardName("Maiev", true)), play.names)
        assertFalse(play.isChecked)
        val attack = checkNotNull(index.heard("VO_Attack"))
        assertEquals(listOf("Kill Hall!", "Killhall"), attack.guesses)
        assertNull("Nobody knows what it says", index.words(sound("Attack")))
        assertNull(index.heard("VO_Death"))
        val checked = index.copy(heardRows = "VO_Play\tThis is for Jarod!\t3\nVO_Death\t\towner")
        assertEquals(3, checked.heard("VO_Play")?.people)
        assertTrue(checked.heard("VO_Death")!!.isByHand)
        assertNull(checked.words(sound("Death")))
    }

    @Test
    fun `only single voices without a text from the game can be checked`() {
        assertEquals("VO_Play", index.toCheck(sound("Entrance")))
        for (label in listOf("Music", "Hello", "Both")) assertNull(label, index.toCheck(sound(label)))
        assertEquals(listOf("VO_Play", "VO_Attack", "VO_Death"), index.voices.map { it.file })
        assertEquals(listOf("VO_Play"), index.voices.first().alone.files)
    }

    @Test
    fun `a correction is there after a restart and counts until others have checked the words`() {
        Corrections(kept).say("VO_Play", "  This is\nfor Jarod! ")
        val corrections = Corrections(kept)
        assertEquals(mapOf("VO_Play" to Correction("This is for Jarod!")), corrections.mine.value)
        for (label in listOf("Entrance", "Play")) assertEquals("This is for Jarod!", index.words(sound(label), corrections.mine.value))
        val checked = index.copy(heardRows = "VO_Play\tThis is for Jarod Shadowsong!\t2")
        assertEquals("This is for Jarod Shadowsong!", checked.words(sound("Play"), corrections.mine.value))

        corrections.say("VO_Play", "")
        assertNull("Nobody speaks", index.words(sound("Play"), corrections.mine.value))
        corrections.takeBack("VO_Play")
        assertEquals("This is for Jared!", index.words(sound("Play"), Corrections(kept).mine.value))
    }

    @Test
    fun `the search finds what somebody has corrected`() {
        val corrections = Corrections(kept)
        corrections.say("VO_Play", "This is for Jarod!")

        fun found(query: String) = index.saying(ALL_CARDS, query, Filters(), corrections.mine.value).map { it.words }
        assertEquals(listOf("This is for Jarod!"), found("jarod"))
        assertEquals(emptyList<String>(), found("jared"))
        corrections.say("VO_Play", "")
        assertEquals(emptyList<String>(), found("this is"))
    }

    @Test
    fun `what another window took back stays away`() {
        val one = Corrections(kept)
        one.say("VO_Play", "One")
        val other = Corrections(kept)
        other.takeBack("VO_Play")
        one.say("VO_Attack", "Two")
        assertEquals(setOf("VO_Attack"), Corrections(kept).mine.value.keys)
    }

    @Test
    fun `another name takes the place of the unknown one`() {
        val name = HeardName("Jared", false, listOf("Jarod", "Jaraxxus", "Jar"))
        assertEquals("Jaraxxus and Jarod", name.replacedIn("Jaraxxus and Jared", "Jarod"))
        assertEquals("This is for Jaraxxus!", name.replacedIn("This is for Jarod!", "Jaraxxus"))
        assertEquals("This is for Jar!", name.replacedIn("This is for Jaraxxus!", "Jar"))
        assertEquals("This is for Jarod", name.replacedIn("This is for", "Jarod"))
        assertEquals("Drinks up!", HeardName("Drink", false, listOf("Drinks", "Drinker")).replacedIn("Drinker up!", "Drinks"))
    }

    @Test
    fun `nonsense in the store is no problem`() {
        kept.all[Corrections.KEY] = "{"
        assertEquals(emptyMap<String, Correction>(), Corrections(kept).mine.value)
    }
}
