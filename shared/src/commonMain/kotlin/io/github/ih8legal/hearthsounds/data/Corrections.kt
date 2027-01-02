package io.github.ih8legal.hearthsounds.data

import io.github.ih8legal.hearthsounds.ui.LibrarySettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** What somebody says is said in a voice. This is what is kept, so what is in here can't just get another name. */
@Serializable
data class Correction(
    /** Nothing if nobody speaks. */
    val words: String,
    /** Whether the others can know about it. Nothing collects them yet, so for now all of them wait here. */
    val isSent: Boolean = false,
)

/** What somebody has said about the words in the sounds, with the names of their files. Every change is kept right away. */
class Corrections(
    private val store: LibrarySettings,
) {
    private val state = MutableStateFlow(read() ?: emptyMap())
    val mine: StateFlow<Map<String, Correction>> = state.asStateFlow()

    /** Says what is heard in a file. That can also be what was there before, if it is right, or nothing. */
    fun say(
        file: String,
        words: String,
    ) = change { it + (file to Correction(words.tidy())) }

    fun takeBack(file: String) = change { it - file }

    /** Whether the last change could be kept. A private window keeps nothing. */
    private var isKept = true

    /** Starts from what is kept, because the website can be open twice. */
    private fun change(what: (Map<String, Correction>) -> Map<String, Correction>) {
        val new = what((if (isKept) read() else null) ?: state.value)
        state.value = new
        val text = json.encodeToString(Kept.serializer(), Kept(new))
        store.putString(KEY, text)
        isKept = store.string(KEY) == text
    }

    private fun read(): Map<String, Correction>? {
        val text = store.string(KEY) ?: return null
        return try {
            json.decodeFromString(Kept.serializer(), text).all
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    @Serializable
    private data class Kept(
        val all: Map<String, Correction> = emptyMap(),
    )

    companion object {
        const val KEY = "corrections"

        /** The longest line in the game has less than this. */
        const val LONGEST = 300
        private val json = Json { ignoreUnknownKeys = true }
        private val SPACES = Regex("\\s+")

        private fun String.tidy() = replace(SPACES, " ").trim().take(LONGEST)
    }
}

/** What is said in a sound. What somebody has corrected counts for them until others have checked it. */
fun CardIndex.words(
    sound: CardSound,
    mine: Map<String, Correction>,
): String? {
    val file = toCheck(sound) ?: return words(sound)
    val own = mine[file]?.takeIf { heard(file)?.isChecked != true } ?: return words(sound)
    return own.words.ifEmpty { null }
}
