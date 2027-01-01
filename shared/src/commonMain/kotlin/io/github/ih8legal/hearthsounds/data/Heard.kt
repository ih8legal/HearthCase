package io.github.ih8legal.hearthsounds.data

/**
 * What is known about the words in a voice that the game has no text for. tools/words.py writes this.
 *
 * @property words what is said, or nothing if that isn't known, or if nobody speaks
 * @property people how many people agree on these words
 * @property isByHand whether the owner of this project has checked them
 * @property guesses what the computers heard, if they don't agree
 */
class Heard(
    val words: String,
    val people: Int = 0,
    val isByHand: Boolean = false,
    val names: List<HeardName> = emptyList(),
    val guesses: List<String> = emptyList(),
) {
    /** Whether somebody has made sure of it. Before that, only computers have listened. */
    val isChecked: Boolean get() = isByHand || people > 0

    companion object {
        /** Reads what is behind the name of a sound in its line: words, state, names, and guesses. */
        internal fun of(row: String): Heard {
            val parts = row.split('\t')
            val state = parts.getOrNull(1).orEmpty()
            val names =
                parts.getOrNull(2).orEmpty().split(',').filter(String::isNotEmpty).map { name ->
                    if (name.startsWith('+')) {
                        HeardName(name.drop(1), isKnown = true)
                    } else {
                        HeardName(name.substringBefore('>'), isKnown = false, name.substringAfter('>', "").split('|').filter(String::isNotEmpty))
                    }
                }
            return Heard(parts.first(), state.toIntOrNull() ?: 0, isByHand = state == "owner", names, parts.drop(3))
        }
    }
}

/**
 * A name in such words.
 *
 * @property isKnown whether World of Warcraft or Hearthstone have it
 * @property alike names that sound like it, if they don't
 */
data class HeardName(
    val name: String,
    val isKnown: Boolean,
    val alike: List<String> = emptyList(),
) {
    /** Puts another name in the place of this one in a text, or of the one that was put there before. */
    fun replacedIn(
        text: String,
        other: String,
    ): String {
        val there =
            (listOf(name) + alike.sortedByDescending(String::length)).firstNotNullOfOrNull {
                Regex("\\b${Regex.escape(it)}\\b").find(text)?.range
            }
        return if (there == null) "$text $other".trim() else text.replaceRange(there, other)
    }
}

/** A voice whose words people can check, with the card and the sound that it is heard in. */
class Voice(
    val card: Card,
    val sound: CardSound,
    val file: String,
) {
    /** Without the music and the noise that can go with it. */
    val alone: CardSound get() = CardSound(sound.group, sound.label, listOf(file))
}
