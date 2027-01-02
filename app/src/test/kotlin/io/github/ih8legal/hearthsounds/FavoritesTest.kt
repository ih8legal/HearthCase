package io.github.ih8legal.hearthsounds

import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardSound
import io.github.ih8legal.hearthsounds.data.Favorites
import io.github.ih8legal.hearthsounds.data.SavedSound
import io.github.ih8legal.hearthsounds.data.saved
import io.github.ih8legal.hearthsounds.ui.LibrarySettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FavoritesTest {
    private class Kept(
        var refuses: Boolean = false,
    ) : LibrarySettings {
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
            if (!refuses) all[key] = value
        }
    }

    private fun sound(name: String) = SavedSound("CARD", 0, name, listOf("$name.ogg"))

    private val a = sound("a")
    private val b = sound("b")
    private val c = sound("c")
    private val d = sound("d")

    private fun Favorites.sounds() = marked.value.sounds.joinToString("") { it.label }

    private fun Favorites.board(id: Int) =
        marked.value.boards
            .first { it.id == id }
            .sounds
            .joinToString("") { it.label }

    @Test
    fun `everything is there again after a restart`() {
        val kept = Kept()
        val first = Favorites(kept)
        listOf(a, b, c).forEach(first::toggle)
        val board = first.addBoard("  Laughs ")!!
        first.toggle(b, board)
        assertEquals(first.marked.value, Favorites(kept).marked.value)
        assertEquals("Laughs", Favorites(kept).marked.value.boards.single().name)
        assertEquals("b", Favorites(kept).board(board))
    }

    @Test
    fun `a sound that is no favorite leaves its boards`() {
        val favorites = Favorites(Kept())
        listOf(a, b).forEach(favorites::toggle)
        val board = favorites.addBoard("One")!!
        listOf(a, b).forEach { favorites.toggle(it, board) }
        favorites.toggle(a)
        assertEquals("b", favorites.sounds())
        assertEquals("b", favorites.board(board))
        favorites.removeBoard(board)
        assertEquals("b", favorites.sounds())
    }

    @Test
    fun `sounds move past those that are not shown`() {
        val favorites = Favorites(Kept())
        listOf(a, b, c, d).forEach(favorites::toggle)
        favorites.move(d, null, -1, listOf(a, b, c, d))
        assertEquals("abdc", favorites.sounds())
        // A search hides b and d.
        favorites.move(a, null, 1, listOf(a, c))
        assertEquals("bdca", favorites.sounds())
        favorites.move(a, null, -1, listOf(a, c))
        assertEquals("bdca", favorites.sounds())
        favorites.move(a, null, 1, listOf(c, a))
        assertEquals("bdca", favorites.sounds())
        favorites.move(a, null, -1, listOf(c, a))
        assertEquals("bdac", favorites.sounds())
    }

    @Test
    fun `a board has its own order`() {
        val favorites = Favorites(Kept())
        listOf(a, b, c).forEach(favorites::toggle)
        val board = favorites.addBoard("One")!!
        listOf(a, b, c).forEach { favorites.toggle(it, board) }
        favorites.move(c, board, -1, listOf(a, b, c))
        assertEquals("acb", favorites.board(board))
        assertEquals("abc", favorites.sounds())
    }

    @Test
    fun `a board needs a name, and numbers are not used twice at once`() {
        val favorites = Favorites(Kept())
        assertNull(favorites.addBoard("   "))
        val one = favorites.addBoard("One")!!
        val two = favorites.addBoard("x".repeat(99))!!
        assertEquals(listOf(1, 2), listOf(one, two))
        assertEquals(Favorites.LONGEST_NAME, favorites.marked.value.boards[1].name.length)
        favorites.renameBoard(one, " ")
        assertEquals("One", favorites.marked.value.boards[0].name)
        favorites.removeBoard(one)
        assertEquals(3, favorites.addBoard("Three"))
        favorites.removeBoard(3)
        assertEquals("Another window can still have the old one open", 4, favorites.addBoard("Four"))
    }

    @Test
    fun `two open windows do not take each other's favorites away`() {
        val kept = Kept()
        val left = Favorites(kept)
        val right = Favorites(kept)
        left.toggle(a)
        right.toggle(b)
        left.toggle(c)
        assertEquals("abc", left.sounds())
    }

    @Test
    fun `it works for a visit where nothing can be kept`() {
        val favorites = Favorites(Kept(refuses = true))
        listOf(a, b).forEach(favorites::toggle)
        assertEquals("ab", favorites.sounds())
        favorites.toggle(a)
        assertEquals("b", favorites.sounds())
    }

    @Test
    fun `nothing is lost when there is no more room to keep it`() {
        val kept = Kept()
        val favorites = Favorites(kept)
        favorites.toggle(a)
        kept.refuses = true
        listOf(b, c).forEach(favorites::toggle)
        assertEquals("abc", favorites.sounds())
        kept.refuses = false
        favorites.toggle(d)
        assertEquals("abcd", Favorites(kept).sounds())
    }

    @Test
    fun `a sound is found again in another group, by its name if there are two with its file`() {
        fun boss(group: Int) =
            Card("BOSS", "Boss", "NAXX", listOf("NEUTRAL"), "HERO", "FREE", rows = "$group\tStart against the same hero\thi\n$group\tStart of the game\thi")
        val favorites = Favorites(Kept())
        favorites.toggle(boss(3).let { it.saved(it.sounds[1]) })
        val moved = boss(1)
        assertEquals(listOf("Start of the game"), moved.sounds.filter { favorites.marked.value.saved(moved, it) != null }.map { it.label })
    }

    @Test
    fun `a sound is found again when the game renames it or its files`() {
        fun row(
            label: String,
            file: String,
        ) = CardSound(0, label, listOf(file))

        fun card(vararg rows: CardSound) = Card("CARD", "Card", "BE", listOf("MAGE"), "MINION", "RARE", 1, 1, 1, rows = rows.joinToString("\n") { "0\t${it.label}\t${it.files.single()}" })
        val favorites = Favorites(Kept())
        favorites.toggle(card(row("Attack", "x")).let { it.saved(it.sounds.single()) })

        fun found(card: Card) = card.sounds.filter { favorites.marked.value.saved(card, it) != null }.map { it.files.single() }
        assertEquals("There is another one now", listOf("x"), found(card(row("Attack 1", "new"), row("Attack 2", "x"))))
        assertEquals("Its file has another name", listOf("new"), found(card(row("Attack", "new"), row("Death", "y"))))
        assertEquals(emptyList<String>(), found(card(row("Death", "y"))))

        val twice = card(row("Entrance", "z"), row("Play", "z"))
        favorites.toggle(twice.saved(twice.sounds[1]))
        assertEquals("Only their names differ", listOf("Play"), twice.sounds.filter { favorites.marked.value.saved(twice, it) != null }.map { it.label })
    }

    @Test
    fun `what cannot be read is put aside and not lost`() {
        val kept = Kept()
        kept.all[Favorites.KEY] = "{broken"
        val favorites = Favorites(kept)
        favorites.toggle(a)
        assertEquals("a", favorites.sounds())
        assertEquals("{broken", kept.all["${Favorites.KEY}-unreadable"])
    }
}
