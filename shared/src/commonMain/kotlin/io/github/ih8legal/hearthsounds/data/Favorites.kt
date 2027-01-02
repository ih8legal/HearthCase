package io.github.ih8legal.hearthsounds.data

import io.github.ih8legal.hearthsounds.ui.LibrarySettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** A sound that somebody wants to find again. Its files say which one it is, and its name helps if the game renames them. */
@Serializable
data class SavedSound(
    val card: String,
    val group: Int,
    val label: String,
    val files: List<String>,
)

/** Some of the favorite sounds, under a name of the person's own. */
@Serializable
data class SoundBoard(
    val id: Int,
    val name: String,
    val sounds: List<SavedSound> = emptyList(),
)

/** Everything that somebody has marked. This is what is kept, so what is in here can't just get another name. */
@Serializable
data class Marked(
    /** The ids of the cards, the newest one last. */
    val cards: List<String> = emptyList(),
    /** In the order of the page. A new one comes last, so that the others stay where they were. */
    val sounds: List<SavedSound> = emptyList(),
    val boards: List<SoundBoard> = emptyList(),
    /** How many boards there ever were. No number is used twice, because a board can be open in another window. */
    val boardsMade: Int = 0,
)

fun Card.saved(sound: CardSound) = SavedSound(id, sound.group, sound.label, sound.files)

/** A sound that is still in the game, with its card. */
class FavoriteSound(
    val saved: SavedSound,
    val card: Card,
    val sound: CardSound,
)

/** Those that the list or the [others] still have. The others stay marked, because a card can come back. */
fun CardIndex.find(
    sounds: List<SavedSound>,
    others: CardIndex? = null,
): List<FavoriteSound> =
    sounds.mapNotNull { saved ->
        val card = card(saved.card) ?: others?.card(saved.card) ?: return@mapNotNull null
        card.sound(saved)?.let { FavoriteSound(saved, card, it) }
    }

/**
 * Its files come first, even if they are in another group now. The names of several of a kind have numbers, and those change when the game gets another one. Its name
 * only decides between sounds with the same files.
 */
private fun Card.sound(saved: SavedSound): CardSound? {
    val same = sounds.filter { it.group == saved.group }
    val found = same.filter { it.files == saved.files }.ifEmpty { sounds.filter { it.files == saved.files } }
    return found.find { it.label == saved.label } ?: found.firstOrNull() ?: same.find { it.label == saved.label }
}

/** What was kept for a sound, or null if it isn't a favorite. The game may have changed its name or files since. */
fun Marked.saved(
    card: Card,
    sound: CardSound,
): SavedSound? = sounds.find { it.card == card.id && card.sound(it) == sound }

/** Whether something in it is missing from the [index]. That may be there with what nobody can collect. */
fun Marked.hasOthersThan(index: CardIndex): Boolean = cards.any { index.card(it) == null } || sounds.any { index.card(it.card) == null }

/** The cards and sounds that somebody has marked with a heart, and the boards they made. Every change is kept right away. */
class Favorites(
    private val store: LibrarySettings,
) {
    private val state = MutableStateFlow(read() ?: Marked())
    val marked: StateFlow<Marked> = state.asStateFlow()

    fun toggle(card: Card) = change { it.copy(cards = if (card.id in it.cards) it.cards - card.id else it.cards + card.id) }

    /** A sound that isn't a favorite any more isn't on any board either. */
    fun toggle(sound: SavedSound) =
        change { marked ->
            if (sound in marked.sounds) {
                marked.copy(sounds = marked.sounds - sound, boards = marked.boards.map { it.copy(sounds = it.sounds - sound) })
            } else {
                marked.copy(sounds = marked.sounds + sound)
            }
        }

    /** @return the number of the new board, or null if it has no name */
    fun addBoard(name: String): Int? {
        val clean = name.clean() ?: return null
        change { marked ->
            val id = marked.boardsMade + 1
            marked.copy(boards = marked.boards + SoundBoard(id, clean), boardsMade = id)
        }
        return state.value.boards
            .last()
            .id
    }

    fun renameBoard(
        id: Int,
        name: String,
    ) {
        val clean = name.clean() ?: return
        changeBoard(id) { it.copy(name = clean) }
    }

    /** Its sounds stay favorites. */
    fun removeBoard(id: Int) = change { marked -> marked.copy(boards = marked.boards.filter { it.id != id }) }

    fun toggle(
        sound: SavedSound,
        board: Int,
    ) = changeBoard(board) { it.copy(sounds = if (sound in it.sounds) it.sounds - sound else it.sounds + sound) }

    /**
     * Changes places with the sound before or after it.
     *
     * @param board where it is, or null for the page with all of them
     * @param shown the sounds that can be seen there. It moves past the others as well.
     */
    fun move(
        sound: SavedSound,
        board: Int?,
        by: Int,
        shown: List<SavedSound>,
    ) {
        val other = shown.getOrNull(shown.indexOf(sound).takeIf { it >= 0 }?.plus(by) ?: return) ?: return

        fun List<SavedSound>.moved(): List<SavedSound> {
            val to = indexOf(other)
            return if (sound in this && to >= 0) (this - sound).toMutableList().also { it.add(to, sound) } else this
        }
        if (board == null) change { it.copy(sounds = it.sounds.moved()) } else changeBoard(board) { it.copy(sounds = it.sounds.moved()) }
    }

    private fun changeBoard(
        id: Int,
        what: (SoundBoard) -> SoundBoard,
    ) = change { marked -> marked.copy(boards = marked.boards.map { if (it.id == id) what(it) else it }) }

    /** Whether the last change could be kept. A private window keeps nothing, and a browser's store can be full. */
    private var isKept = true

    /** Starts from what is kept, because the website can be open twice. */
    private fun change(what: (Marked) -> Marked) {
        val old = (if (isKept) read() else null) ?: state.value
        val new = what(old)
        state.value = new
        if (new == old) return
        val text = json.encodeToString(Marked.serializer(), new)
        store.putString(KEY, text)
        isKept = store.string(KEY) == text
    }

    private fun read(): Marked? {
        val text = store.string(KEY) ?: return null
        return try {
            json.decodeFromString(Marked.serializer(), text)
        } catch (e: SerializationException) {
            unreadable(text)
        } catch (e: IllegalArgumentException) {
            unreadable(text)
        }
    }

    /** Nothing that somebody has collected is thrown away, even if this version can't read it. */
    private fun unreadable(text: String): Marked {
        store.putString("$KEY-unreadable", text)
        return Marked()
    }

    private fun String.clean() = trim().take(LONGEST_NAME).trim().ifEmpty { null }

    companion object {
        const val KEY = "favorites"
        const val LONGEST_NAME = 30
        private val json = Json { ignoreUnknownKeys = true }
    }
}
