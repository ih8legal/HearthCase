package io.github.ih8legal.hearthsounds.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The file made by tools/build_index.py. Field names must match it. */
@Serializable
data class CardIndex(
    val schema: Int,
    val built: String,
    val art: String,
    val groups: List<String>,
    val sets: List<CardSet>,
    /** The newest first. */
    val cards: List<Card>,
    val game: GameFiles,
    /** The start of the SHA-1 of the file that says how to draw whole cards. */
    val frames: String = "",
    /** The same for the scenes on diamond cards. */
    val models: String = "",
    /** The files with what the game plays when a cheap, a dearer and an expensive minion land on the board. */
    val landings: List<String> = emptyList(),
    /** A line for each file in which something is said that the game has a text for: its name, a tab, and the text. */
    @SerialName("words") private val wordRows: String = "",
    /** The same for voices that the game has no text for. Computers and people wrote those down, see [Heard]. */
    @SerialName("heard") private val heardRows: String = "",
    /** Where players met the cards of the list with what nobody can collect. In the other list they have classes instead. */
    val places: List<Place> = emptyList(),
) {
    private val heard: Map<String, Heard> by lazy { heardRows.asWords().mapValues { Heard.of(it.value) } }
    private val written: Map<String, String> by lazy { wordRows.asWords() }
    private val words: Map<String, String> by lazy { heard.mapValues { it.value.words }.filterValues(String::isNotEmpty) + written }

    private fun String.asWords() = lines().filter { '\t' in it }.associate { it.substringBefore('\t') to it.substringAfter('\t') }

    /** What is said in a sound, or null if nobody has written that down. */
    fun words(sound: CardSound): String? = sound.files.mapNotNull(words::get).distinct().joinToString(" ").ifEmpty { null }

    /** The file with the voice in a sound, if people can check what it says: there is only one, and the game has no text for it. */
    fun toCheck(sound: CardSound): String? = sound.files.filter { VOICE in it.lowercase() }.distinct().singleOrNull()?.takeIf { it !in written }

    /** What is known about the words in a voice, or null if nobody has found any. */
    fun heard(file: String): Heard? = heard[file]

    /** Every voice that people can check, once. It takes a moment to go through all sounds, so this waits until somebody wants to help. */
    val voices: List<Voice> by lazy {
        cards
            .filter { !it.copy }
            .flatMap { card ->
                // "Play" says more about a voice than the entrance that it is a part of.
                card.readSounds().sortedBy { it.files.size }.mapNotNull { sound -> toCheck(sound)?.let { Voice(card, sound, it) } }
            }.distinctBy(Voice::file)
    }

    /**
     * Everything that is said by a card, the heroes first. Something that a hero says about a card is there for both of them.
     * It takes a moment to go through all sounds, so this waits until somebody looks for one.
     */
    val lines: List<Line> by lazy {
        if (words.isEmpty()) return@lazy emptyList()
        cards.sortedBy { it.type != "HERO" }.flatMap { card ->
            card.readSounds().mapNotNull { sound -> words(sound)?.let { Line(card, sound, it) } }.distinctBy(Line::words)
        }
    }

    private val byId: Map<String, Card> by lazy { cards.associateBy { it.id } }

    fun card(id: String): Card? = byId[id]

    fun place(id: String): Place? = places.find { it.id == id }

    fun set(id: String): CardSet? = sets.firstOrNull { it.id == id }

    fun artUrl(cardId: String): String = art.replace("{id}", cardId)
}

@Serializable
data class CardSet(
    val id: String,
    val name: String,
    val year: Int,
    val group: SetGroup,
    val count: Int,
    /** The start of the SHA-1 of the file that says how to draw the set's golden and signature art. */
    val art: String? = null,
)

/** An adventure or the like. */
@Serializable
data class Place(
    val id: String,
    val name: String,
    /** The same, where there is little room. */
    val short: String,
    val year: Int? = null,
    /** The card with the face that stands for it. */
    val face: String,
)

@Serializable
enum class SetGroup {
    @SerialName("standard")
    STANDARD,

    @SerialName("wild")
    WILD,

    @SerialName("heroes")
    HEROES,
}

@Serializable
data class Card(
    val id: String,
    val name: String,
    val set: String,
    val classes: List<String>,
    val type: String,
    val rarity: String,
    val cost: Int? = null,
    val attack: Int? = null,
    /** Of a weapon or location, this is its durability. */
    val health: Int? = null,
    val armor: Int? = null,
    /**
     * What the card does. It can have <b> and <i> in it, line breaks where the card has them, and spaces that keep words
     * together. If it starts with [x], the card has these lines and no others.
     */
    val text: String? = null,
    /** A minion's types, such as DRAGON, or a spell's school. */
    val kinds: List<String> = emptyList(),
    /** What a Death Knight's card needs, such as "2 Blood, 1 Frost". */
    val runes: String? = null,
    val flavor: String? = null,
    val artist: String? = null,
    /** The same card as another one in the index, but in a different set. Only its own set shows it. */
    val copy: Boolean = false,
    /** Its other versions, "golden", "signature" or "diamond". */
    val versions: List<String> = emptyList(),
    /** The name of the file that says how it comes into play, if it does that in its own way. */
    val scene: String? = null,
    /** The id of the [Place] where players met it, if nobody can collect it. */
    val place: String? = null,
    /** The id of the hero who has this weapon, if that is known. */
    val owner: String? = null,
    /** A line for each row on the card's page, with tabs in it. */
    @SerialName("sounds") private val rows: String = "",
    /**
     * A line for each file that waits before it starts, is turned down, or is over before its end: with seconds, volume,
     * and maybe how many seconds it lasts. One that is heard more than once has a line for each time. This is only for what
     * is heard together when the card is played.
     */
    @SerialName("starts") private val startRows: String = "",
) {
    /** The pages that it is on in the library. */
    val pages: List<String> get() = place?.let(::listOf) ?: classes

    /** The [text] without what is only there for its place on the card. */
    val plainText: String? by lazy { text?.removePrefix("[x]")?.replace(SPACES, " ")?.trim() }

    /** The name without marks, for searching and for the alphabet. */
    val searchName: String by lazy { searchKey(name) }

    /** Sorting out all 55,000 rows takes a moment, so each card's wait until someone opens it. */
    val sounds: List<CardSound> by lazy { readSounds() }

    /** The same, for somebody who only wants to have a quick look at them. */
    internal fun readSounds(): List<CardSound> =
        rows.lines().mapNotNull { row ->
            val parts = row.split('\t')
            val group = parts.first().toIntOrNull()
            when {
                group == null || parts.size < 3 -> null
                parts[1] in TOGETHER -> CardSound(group, parts[1], parts.drop(2), starts())
                else -> CardSound(group, parts[1], parts.drop(2))
            }
        }

    private fun starts(): Map<String, List<SoundStart>> =
        startRows
            .lines()
            .map { it.split('\t') }
            .filter { it.size >= 3 }
            .groupBy({ it.first() }) { row ->
                val (_, seconds, volume) = row
                val lasts = row.getOrNull(3)?.within(0f..LONGEST_SOUND)
                // The rest of the card has to work even if there is nonsense in here.
                SoundStart(seconds.within(0f..LONGEST_WAIT) ?: 0f, volume.within(0f..1f) ?: 1f, lasts)
            }

    private fun String.within(range: ClosedFloatingPointRange<Float>): Float? = toFloatOrNull()?.takeIf { it in range }

    /** What is heard when the card is played: its voice and its music together, or whichever of them it has. Spells have effects. */
    val entrance: CardSound? get() = ENTRANCES.firstNotNullOfOrNull { name -> sounds.find { it.group == 0 && it.label == name } }
}

/** The names of the rows with everything that is heard at once when a card is played: a minion or a spell. */
private val TOGETHER = listOf("Entrance", "Cast")

/** In seconds. The longest one in the game is 2.5. */
private const val LONGEST_WAIT = 10f
private const val LONGEST_SOUND = 60f

/** The names of the rows with it, the best one first. The game picks one of the numbered ones at random. */
private val ENTRANCES = TOGETHER + listOf("Play", "Play 1", "Music", "Music 1")

/** The names of all files with a voice have this in them. */
private const val VOICE = "vo_"

private val SPACES = Regex("[\\s\u00a0]+")

/** One row on a card's page. The files play together. */
data class CardSound(
    val group: Int,
    val label: String,
    val files: List<String>,
    /** For the files that don't start right away and as loud as they are. Some are heard more than once. */
    val starts: Map<String, List<SoundStart>> = emptyMap(),
)

/** Something that a card says, and in which of its sounds. */
class Line(
    val card: Card,
    val sound: CardSound,
    val words: String,
) {
    /** With a space before each word. */
    val searchWords: String = " ${searchKey(words.replace('-', ' '))}"
}

/** When one of several sounds starts, and how loud it is, from 0 to 1. */
data class SoundStart(
    val seconds: Float = 0f,
    val volume: Float = 1f,
    /** How many seconds of it there are, if that isn't all of it. */
    val lasts: Float? = null,
)
