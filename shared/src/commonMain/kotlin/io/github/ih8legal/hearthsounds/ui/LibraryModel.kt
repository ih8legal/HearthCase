package io.github.ih8legal.hearthsounds.ui

import io.github.ih8legal.hearthsounds.cards.isBoss
import io.github.ih8legal.hearthsounds.data.ALL_CLASSES
import io.github.ih8legal.hearthsounds.data.Card
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.Correction
import io.github.ih8legal.hearthsounds.data.Filters
import io.github.ih8legal.hearthsounds.data.Line
import io.github.ih8legal.hearthsounds.data.Sort
import io.github.ih8legal.hearthsounds.data.matching
import io.github.ih8legal.hearthsounds.data.pages
import io.github.ih8legal.hearthsounds.data.saying
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow

sealed interface IndexState {
    data object Loading : IndexState
    data object Failed : IndexState
    data class Ready(val index: CardIndex) : IndexState
}

data class Choice(val setId: String, val query: String = "", val filters: Filters = Filters(), val sort: Sort = Sort.MANA_UP)

/** The cards for a [choice], which stays with them so the screen knows when they changed. */
data class Results(
    val choice: Choice,
    /** All cards together, then those of each class or place that the set has any for. The search and the filters don't change them. */
    val pages: List<String>,
    /** All that match, in the chosen order. */
    private val cards: List<Card>,
    /** What cards say that has the words of the search in it, or null as long as nobody has looked. */
    private val lines: List<Line>? = emptyList(),
) {
    /** A card with several classes is on the page of each of them. */
    fun cards(page: String): List<Card> = if (page == ALL_CLASSES) cards else cards.filter { page in it.pages }

    fun count(page: String): Int = cards(page).size

    /** Each sound once, even if several cards of the page have it. */
    fun lines(page: String): List<Line>? =
        lines?.filter { page == ALL_CLASSES || page in it.card.pages }?.distinctBy { it.sound.files }
}

/**
 * Looks for a [choice]. The cards are there right away, and what they say comes a moment later.
 *
 * @param mine what somebody has corrected on this device. Another correction counts from the next search on, so that no line
 * goes away while somebody still has it open.
 */
fun CardIndex.look(
    choice: Choice,
    mine: Map<String, Correction> = emptyMap(),
): Flow<Results> =
    flow {
        val cards = choice.sort.sort(matching(choice.setId, choice.query, choice.filters))
        // Most bosses have no mana, and would come last. But a place is known for its bosses.
        val stat = choice.sort.stat
        val (first, others) = cards.partition { it.isBoss && stat != null && stat.of(it) == null }
        val found = Results(choice, listOf(ALL_CLASSES) + pages(choice.setId), first + others)
        if (choice.query.isBlank()) {
            emit(found)
        } else {
            emit(found.copy(lines = null))
            emit(found.copy(lines = saying(choice.setId, choice.query, choice.filters, mine)))
        }
    }

/**
 * What happens when a whole card is opened in the library.
 *
 * @property slams if it slams down on its page
 * @property sounds if its entrance can be heard then
 */
data class Opening(val slams: Boolean, val sounds: Boolean)

interface LibraryModel {
    val index: StateFlow<IndexState>
    val choice: StateFlow<Choice?>
    val results: StateFlow<Results?>
    val page: StateFlow<String>
    val grid: StateFlow<Boolean>
    val details: StateFlow<Boolean?>
    val opening: StateFlow<Opening>
    fun chooseSet(id: String)
    fun choosePage(page: String)
    fun search(text: String)
    fun filter(filters: Filters)
    fun sort(sort: Sort)
    fun showGrid(grid: Boolean)
    fun showDetails(details: Boolean)
    fun openLike(opening: Opening)
}
