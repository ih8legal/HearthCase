package io.github.ih8legal.hearthsounds.data

import kotlinx.serialization.Serializable

const val ALL_CARDS = "ALL"
const val ALL_CLASSES = "ALL"

/** The last mana filter covers this cost and everything above it. */
const val TOP_COST = 10

@Serializable
data class Filters(
    val costs: Set<Int> = emptySet(),
    val types: Set<String> = emptySet(),
    val rarities: Set<String> = emptySet(),
) {
    val isEmpty: Boolean get() = costs.isEmpty() && types.isEmpty() && rarities.isEmpty()

    fun matches(card: Card): Boolean =
        (costs.isEmpty() || card.cost?.coerceAtMost(TOP_COST) in costs) &&
            (types.isEmpty() || card.type in types) &&
            (rarities.isEmpty() || card.rarity in rarities)
}

/** A number on a card. */
enum class Stat(
    val of: (Card) -> Int?,
) {
    MANA(Card::cost),
    ATTACK(Card::attack),
    HEALTH(Card::health),
}

/** The orders that Blizzard's own card library has. */
enum class Sort(
    val stat: Stat? = null,
    private val down: Boolean = false,
) {
    MANA_UP(Stat.MANA),
    MANA_DOWN(Stat.MANA, down = true),
    NAME_UP,
    NAME_DOWN(down = true),
    ATTACK_UP(Stat.ATTACK),
    ATTACK_DOWN(Stat.ATTACK, down = true),
    HEALTH_UP(Stat.HEALTH),
    HEALTH_DOWN(Stat.HEALTH, down = true),
    NEWEST,
    ;

    /** Cards without the number come last both ways. Cards with the same number go by mana, then by name. */
    fun sort(cards: List<Card>): List<Card> {
        val byName = compareBy(Card::searchName)
        return when {
            this == NEWEST -> cards // The index already has them in this order.
            stat == null -> cards.sortedWith(if (down) byName.reversed() else byName)
            else ->
                cards.sortedWith(
                    compareBy<Card> { stat.of(it) == null }
                        .thenBy { (stat.of(it) ?: 0) * if (down) -1 else 1 }
                        .thenBy { it.cost ?: Int.MAX_VALUE }
                        .then(byName),
                )
        }
    }
}

/** Lower case with accents, apostrophes and other marks removed, so "ghuun" finds "G'huun". */
fun searchKey(text: String): String =
    normalizeNfd(text)
        .lowercase()
        .filter { it.isLetterOrDigit() || it == ' ' }
        .trim()

/**
 * Where the words of a search are in a text. The search doesn't care about apostrophes and accents, so "guldan" is in
 * "Gul'dan" and "deja" in "Déjà".
 */
fun foundIn(
    text: String,
    query: String,
): List<IntRange> {
    // The text without them, and where in the real one each letter comes from.
    val plain = StringBuilder(" ")
    val from = mutableListOf(-1)
    text.forEachIndexed { i, letter ->
        val isInAWord = letter in "'’" || letter.category == CharCategory.NON_SPACING_MARK
        for (one in searchKey(letter.toString()).ifEmpty { if (isInAWord) "" else " " }) {
            plain.append(one)
            from += i
        }
    }
    return searchKey(query.replace('-', ' ')).split(' ').filter(String::isNotEmpty).flatMap { word ->
        generateSequence(plain.indexOf(" $word")) { plain.indexOf(" $word", it + 1) }
            .takeWhile { it >= 0 }
            .map { from[it + 1]..from[it + word.length] }
    }
}

private fun Card.isIn(setId: String) = if (setId == ALL_CARDS) !copy else set == setId

private val classOrder = Names.classes.keys.withIndex().associate { (i, id) -> id to i }

private fun <T> Iterable<T>.inClassOrder(id: (T) -> String) = sortedBy { classOrder[id(it)] ?: Int.MAX_VALUE }

/** The classes that a set has cards for. */
fun CardIndex.classes(setId: String): List<String> =
    cards.filter { it.isIn(setId) }.flatMap(Card::classes).distinct().inClassOrder { it }

/** The list that a card is in: this one, or [npcs] with what nobody can collect. */
fun Card.home(
    index: CardIndex,
    npcs: CardIndex?,
): CardIndex = npcs?.takeIf { place != null } ?: index

/**
 * Cards of this list and of [npcs] in one order. Neither says when a card came out, so the newest ones go by the year of their
 * set or place, and each list's own order counts within that.
 */
fun CardIndex.sorted(
    cards: Collection<Card>,
    npcs: CardIndex?,
    sort: Sort,
): List<Card> {
    val chosen = cards.toSet()
    val all = (this.cards + npcs?.cards.orEmpty()).filter(chosen::contains)
    if (sort != Sort.NEWEST || all.none { it.place != null }) return sort.sort(all)
    return all.sortedByDescending { card -> card.place?.let { npcs?.place(it) }?.year ?: set(card.set)?.year ?: 0 }
}

/** The pages after the one with all cards: the classes of a set, or the places where players met what nobody can collect. */
fun CardIndex.pages(setId: String): List<String> =
    if (places.isEmpty()) {
        // A set with one class has nothing to separate.
        classes(setId).takeIf { it.size > 1 }.orEmpty()
    } else {
        places.map(Place::id)
    }

/** How many cards a set has for a page. */
fun CardIndex.count(
    setId: String,
    page: String,
): Int = cards.count { it.isIn(setId) && (page == ALL_CLASSES || page in it.pages) }

/** If each word of the search is in the card's name or in [also]. */
fun Card.matches(
    query: String,
    also: String = "",
): Boolean {
    val name = "$searchName ${searchKey(also)}"
    return searchKey(query).split(' ').all(name::contains)
}

/** Nobody looks for a line with less than this, and too many have it. */
const val SHORTEST_LINE_SEARCH = 3

/**
 * What the cards of a set say with all words of the search in it, or how those begin. A sound that is on the pages of a hero
 * and a card is there for both of them.
 *
 * @param mine what somebody has corrected on this device
 */
fun CardIndex.saying(
    setId: String,
    query: String,
    filters: Filters,
    mine: Map<String, Correction> = emptyMap(),
): List<Line> {
    val words = searchKey(query.replace('-', ' ')).split(' ').filter(String::isNotEmpty)
    if (words.sumOf(String::length) < SHORTEST_LINE_SEARCH) return emptyList()
    return lines(mine).filter { line -> words.all { " $it" in line.searchWords } && line.card.isIn(setId) && filters.matches(line.card) }
}

/** What all cards say, with what somebody has corrected. */
private fun CardIndex.lines(mine: Map<String, Correction>): List<Line> {
    if (mine.isEmpty()) return lines
    val corrected = voices.filter { it.file in mine }.mapNotNull { voice -> words(voice.sound, mine)?.let { Line(voice.card, voice.sound, it) } }
    return lines.filter { line -> line.sound.files.none(mine::containsKey) } + corrected
}

/** The cards of a set that match, each once. */
fun CardIndex.matching(
    setId: String,
    query: String,
    filters: Filters,
): List<Card> {
    val words = searchKey(query).split(' ').filter(String::isNotEmpty)
    return cards.filter { card ->
        card.isIn(setId) && filters.matches(card) && words.all(card.searchName::contains)
    }
}
