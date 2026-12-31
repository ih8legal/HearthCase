@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package io.github.ih8legal.hearthsounds.ui

import io.github.ih8legal.hearthsounds.data.ALL_CARDS
import io.github.ih8legal.hearthsounds.data.ALL_CLASSES
import io.github.ih8legal.hearthsounds.data.CardIndex
import io.github.ih8legal.hearthsounds.data.Filters
import io.github.ih8legal.hearthsounds.data.Sort
import io.github.ih8legal.hearthsounds.data.classes
import io.github.ih8legal.hearthsounds.data.matching
import io.github.ih8legal.hearthsounds.platform.CardIndexRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.await
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlin.js.JsAny
import kotlin.js.Promise

/** Lets the loading screen paint. One frame runs before the callback, so the page is on screen first. */
@JsFun("() => new Promise(resolve => requestAnimationFrame(() => requestAnimationFrame(() => resolve({ ok: true }))))")
private external fun afterNextPaint(): Promise<PaintTick>

private external interface PaintTick : JsAny {
    val ok: Boolean
}

private suspend fun letThePageDraw() {
    afterNextPaint().await()
}

@JsFun("(key) => { try { return sessionStorage.getItem(key); } catch (_) { return null; } }")
private external fun readSession(key: String): String?

@JsFun("(key, value) => { try { sessionStorage.setItem(key, value); } catch (_) {} }")
private external fun writeSession(key: String, value: String)

@OptIn(ExperimentalCoroutinesApi::class)
class BrowserLibraryModel(
    private val repository: CardIndexRepository,
    private val settings: LibrarySettings,
    private val scope: CoroutineScope,
) : LibraryModel {
    private val indexState = MutableStateFlow<IndexState>(IndexState.Loading)
    override val index: StateFlow<IndexState> = indexState.asStateFlow()

    private val choiceState = MutableStateFlow<Choice?>(null)
    override val choice: StateFlow<Choice?> = choiceState.asStateFlow()

    private val pageState = MutableStateFlow(readSession(KEY_PAGE) ?: ALL_CLASSES)
    override val page: StateFlow<String> = pageState.asStateFlow()

    private val gridState = MutableStateFlow(settings.boolean(KEY_GRID, true))
    override val grid: StateFlow<Boolean> = gridState.asStateFlow()

    private val detailsState = MutableStateFlow(if (settings.has(KEY_DETAILS)) settings.boolean(KEY_DETAILS, false) else null)
    override val details: StateFlow<Boolean?> = detailsState.asStateFlow()

    private val openingState = MutableStateFlow(settings.withTests(Opening(settings.boolean(KEY_SLAMS, true), settings.boolean(KEY_ENTRANCES, true))))
    override val opening: StateFlow<Opening> = openingState.asStateFlow()

    override val results: StateFlow<Results?> =
        combine(indexState, choiceState.filterNotNull()) { state, choice -> state to choice }
            .mapLatest { (state, choice) ->
                val index = (state as? IndexState.Ready)?.index ?: return@mapLatest null
                val classes = index.classes(choice.setId)
                Results(
                    choice,
                    listOf(ALL_CLASSES) + if (classes.size > 1) classes else emptyList(),
                    choice.sort.sort(index.matching(choice.setId, choice.query, choice.filters)),
                )
            }.flowOn(Dispatchers.Default)
            .stateIn(scope, SharingStarted.Eagerly, null)

    init {
        scope.launch {
            // The list is large. Draw the loading screen before reading it, or the page stays blank.
            letThePageDraw()
            repository.load().fold(
                onSuccess = { loaded ->
                    choiceState.value =
                        Choice(
                            loaded.setOrAll(readSession(KEY_SET)),
                            readSession(KEY_QUERY).orEmpty(),
                            readSession(KEY_FILTERS)?.let { runCatching { json.decodeFromString<Filters>(it) }.getOrNull() } ?: Filters(),
                            Sort.entries.find { it.name == settings.string(KEY_SORT) } ?: Sort.MANA_UP,
                        )
                    indexState.value = IndexState.Ready(loaded)
                    try {
                        repository.refresh(loaded)?.let(::replace)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // The bundled list remains usable when the published list is offline.
                    }
                },
                onFailure = { indexState.value = IndexState.Failed },
            )
        }
    }

    private fun replace(index: CardIndex) {
        choiceState.value = choiceState.value?.let { it.copy(setId = index.setOrAll(it.setId)) }
        indexState.value = IndexState.Ready(index)
    }

    private fun CardIndex.setOrAll(id: String?): String = id?.takeIf { set(it) != null } ?: ALL_CARDS

    override fun chooseSet(id: String) {
        writeSession(KEY_SET, id)
        choiceState.value = choiceState.value?.copy(setId = id)
    }

    override fun choosePage(page: String) {
        pageState.value = page
        writeSession(KEY_PAGE, page)
    }

    /** Puts a shared link back in one step. Typing still waits, so letters stay in order. */
    fun adopt(choice: Choice, page: String) {
        pendingSearch?.cancel()
        writeSession(KEY_SET, choice.setId)
        writeSession(KEY_QUERY, choice.query)
        writeSession(KEY_FILTERS, json.encodeToString(choice.filters))
        settings.putString(KEY_SORT, choice.sort.name)
        writeSession(KEY_PAGE, page)
        choiceState.value = choice
        pageState.value = page
    }

    /** Filtering every card blocks the only thread, and letters then land out of order. */
    private var pendingSearch: Job? = null

    override fun search(text: String) {
        writeSession(KEY_QUERY, text)
        pendingSearch?.cancel()
        pendingSearch =
            scope.launch {
                delay(300)
                val current = choiceState.value ?: return@launch
                choiceState.value = current.copy(query = text)
            }
    }

    override fun filter(filters: Filters) {
        writeSession(KEY_FILTERS, json.encodeToString(filters))
        choiceState.value = choiceState.value?.copy(filters = filters)
    }

    override fun sort(sort: Sort) {
        settings.putString(KEY_SORT, sort.name)
        choiceState.value = choiceState.value?.copy(sort = sort)
    }

    override fun showGrid(grid: Boolean) {
        settings.putBoolean(KEY_GRID, grid)
        gridState.value = grid
    }

    override fun showDetails(details: Boolean) {
        settings.putBoolean(KEY_DETAILS, details)
        detailsState.value = details
    }

    override fun openLike(opening: Opening) {
        settings.putBoolean(KEY_SLAMS, opening.slams)
        settings.putBoolean(KEY_ENTRANCES, opening.sounds)
        settings.keepTests(opening)
        openingState.value = opening
    }

    private companion object {
        const val KEY_DETAILS = "details"
        const val KEY_SLAMS = "slams"
        const val KEY_ENTRANCES = "entrances"
        const val KEY_SET = "hearthsounds.session.set"
        const val KEY_QUERY = "hearthsounds.session.query"
        const val KEY_FILTERS = "hearthsounds.session.filters"
        const val KEY_PAGE = "hearthsounds.session.page"
        const val KEY_GRID = "grid"
        const val KEY_SORT = "sort"
        val json = Json { ignoreUnknownKeys = true }
    }
}
