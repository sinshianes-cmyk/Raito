package raito.presentation.author

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.kanade.domain.manga.model.toSManga
import eu.kanade.tachiyomi.source.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import raito.domain.author.TitleCandidate
import raito.domain.author.creditMentions
import raito.domain.author.dedupeByTitle
import raito.domain.source.SourceKey
import raito.novel.source.NovelSource
import raito.presentation.browse.catalogue.EntryBrowseRow
import raito.presentation.browse.globalsearch.BrowseSearchRow
import raito.presentation.browse.globalsearch.GlobalSearchProvider
import raito.presentation.browse.globalsearch.SearchSourceFilter
import raito.presentation.browse.item
import raito.presentation.browse.manga

/** One work found for an author, shown once however many sources list it. */
@Immutable
data class AuthorHit(
    val title: String,
    val cover: Any,
    /** The source whose page a tap opens: the first one that listed the work. */
    val key: SourceKey,
    val row: EntryBrowseRow,
    /** Every source that lists it, the opening one first. */
    val sourceNames: List<String>,
)

@Immutable
data class AuthorSearchState(
    val hits: List<AuthorHit> = emptyList(),
    val sourcesDone: Int = 0,
    val sourcesTotal: Int = 0,
    val finished: Boolean = false,
)

/**
 * Finds the titles one person is credited on. A source's own search is only a way to find candidates (most
 * match the name loosely or against the title), so each candidate is checked against its details and kept
 * only when the author or artist line really names this person. Works listed by several sources collapse
 * into one hit.
 */
class AuthorSearchModel : ViewModel() {

    private val _state = MutableStateFlow(AuthorSearchState())
    val state: StateFlow<AuthorSearchState> = _state.asStateFlow()

    private var job: Job? = null

    /** Starts once; a rotation or a return to the screen keeps the results already found. */
    fun start(name: String, providers: List<GlobalSearchProvider>, filter: SearchSourceFilter) {
        if (job != null) return
        job = viewModelScope.launch(Dispatchers.IO) { run(name, providers, filter) }
    }

    private suspend fun run(name: String, providers: List<GlobalSearchProvider>, filter: SearchSourceFilter) {
        val perSource = providers.flatMap { provider -> provider.sources(filter).map { provider to it } }
        _state.update { it.copy(sourcesTotal = perSource.size, finished = perSource.isEmpty()) }

        val found = ArrayList<TitleCandidate<Found>>()
        val lock = Any()
        val sourceSlots = Semaphore(SOURCES_AT_ONCE)
        val detailSlots = Semaphore(DETAILS_AT_ONCE)

        coroutineScope {
            perSource.map { (provider, row) ->
                async {
                    val verified = sourceSlots.withPermit {
                        withTimeoutOrNull(SOURCE_TIMEOUT_MS) { searchSource(provider, row, name, detailSlots) }.orEmpty()
                    }
                    synchronized(lock) {
                        verified.forEach { found += TitleCandidate(it.title, it) }
                        val hits = dedupeByTitle(found).map { group -> group.first().item.toHit(group.map { it.item.row.name }) }
                        _state.update { it.copy(hits = hits, sourcesDone = it.sourcesDone + 1) }
                    }
                }
            }.awaitAll()
        }
        _state.update { it.copy(finished = true) }
    }

    private class Found(val title: String, val entry: EntryBrowseRow, val row: BrowseSearchRow)

    private fun Found.toHit(sourceNames: List<String>) = AuthorHit(
        title = title,
        cover = entry.content.value.ui.cover,
        key = row.key,
        row = entry,
        sourceNames = sourceNames.distinct(),
    )

    private suspend fun searchSource(
        provider: GlobalSearchProvider,
        row: BrowseSearchRow,
        name: String,
        detailSlots: Semaphore,
    ): List<Found> {
        val candidates = try {
            provider.search(row, name).take(MAX_PER_SOURCE)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            return emptyList() // a broken source drops out of this search, not the others
        }
        return coroutineScope {
            candidates.map { entry ->
                async {
                    val matches = detailSlots.withPermit { credits(row, entry)?.let { (a, b) -> creditMentions(a, name) || creditMentions(b, name) } }
                    if (matches == true) Found(entry.content.value.ui.title, entry, row) else null
                }
            }.awaitAll().filterNotNull()
        }
    }

    /** The author and artist lines of a candidate, or null when its source would not say. */
    private suspend fun credits(row: BrowseSearchRow, entry: EntryBrowseRow): Pair<String?, String?>? = try {
        when (row.key) {
            is SourceKey.Manga -> {
                val manga = entry.manga
                if (!manga.author.isNullOrBlank() || !manga.artist.isNullOrBlank()) {
                    manga.author to manga.artist // the listing already carried them
                } else {
                    val source = row.source as Source
                    val update = source.getMangaUpdate(manga.toSManga(), emptyList(), fetchDetails = true, fetchChapters = false)
                    update.manga.author to update.manga.artist
                }
            }
            is SourceKey.Novel -> {
                val novel = (row.source as NovelSource).parseNovel(entry.item.path)
                novel.author to novel.artist
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Throwable) {
        null
    }

    private companion object {
        const val SOURCES_AT_ONCE = 5
        const val DETAILS_AT_ONCE = 4
        const val MAX_PER_SOURCE = 8
        const val SOURCE_TIMEOUT_MS = 60_000L
    }
}
