package raito.presentation.updates

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import eu.kanade.tachiyomi.data.download.model.Download
import eu.kanade.tachiyomi.ui.updates.toBooleanOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.plus
import raito.domain.category.RecentsCategoryFilter
import raito.domain.category.RecentsSurface
import raito.domain.category.recentsCategoryFilterFlow
import raito.domain.download.downloadStateOf
import raito.domain.entry.overlayCustomInfo
import raito.domain.entry.withCustomInfo
import raito.domain.novel.NovelRepository
import raito.domain.novel.interactor.GetCustomNovelInfo
import raito.domain.novel.model.NovelUpdateWithRelations
import raito.domain.recents.RECENTS_FEED_LIMIT
import raito.domain.recents.recentsFeedCutoff
import raito.domain.source.RaitoSourcePreferences
import raito.novel.download.NovelDownload
import raito.novel.download.NovelDownloadCache
import raito.novel.download.NovelDownloadManager
import raito.novel.download.toDownloadState
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.util.lang.SubscriberGate
import tachiyomi.core.common.util.lang.pausedWhileUnsubscribed
import tachiyomi.domain.manga.model.applyFilter
import tachiyomi.domain.updates.service.UpdatesPreferences
import kotlin.time.Duration.Companion.seconds

/**
 * Drives the light-novel side of the Updates tab, the novel twin of
 * [eu.kanade.tachiyomi.ui.updates.UpdatesViewModel], pinned by RecentsFeedSurfaceTest. Subscribes to
 * the recent-novel-updates feed (chapters fetched after the novel was added) and the download queue,
 * exposing a flat list the shared recents screen groups by date. The chapter verbs live in
 * [raito.presentation.recents.NovelRecentsChapterActions], which every recents surface builds. Novels
 * rely on the manga tab's unread-count badge reset, so there is nothing to reset here.
 */
@AssistedInject
class NovelUpdatesViewModel(
    // Whose category selection this feed reads: the tab building it, Updates or the combined one.
    @Assisted private val surface: RecentsSurface,
    private val novelRepo: NovelRepository,
    private val downloadManagerProvider: () -> NovelDownloadManager,
    private val novelDownloadCache: NovelDownloadCache,
    private val sourcePreferences: RaitoSourcePreferences,
    private val updatesPreferences: UpdatesPreferences,
    // Per-entry custom title/cover overrides, overlaid on the displayed rows (display-only).
    private val getCustomNovelInfo: GetCustomNovelInfo,
) : ViewModel() {

    private val subscriberGate = SubscriberGate()

    /** Assisted, so a bare metroViewModel() cannot build this; the surface is the tab's. */
    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    interface Factory : ManualViewModelAssistedFactory {
        fun create(surface: RecentsSurface): NovelUpdatesViewModel
    }

    // Reuse Mihon's shared updates filter prefs so one toggle filters both manga and novels.
    // Everything the database can answer rides this flow, so a change re-runs the query.
    private fun feedFlow(): Flow<List<NovelUpdateWithRelations>> = combine(
        updatesPreferences.filterUnread.changes(),
        updatesPreferences.filterStarted.changes(),
        updatesPreferences.filterBookmarked.changes(),
        sourcePreferences.recentsCategoryFilterFlow(surface),
        sourcePreferences.novelsEnabled.changes(), // RK: off hides every novel row
    ) { unread, started, bookmarked, categories, enabled -> SqlFilters(unread, started, bookmarked, categories, enabled) }
        .distinctUntilChanged()
        .flatMapLatest { f ->
            if (!f.novelsEnabled) return@flatMapLatest kotlinx.coroutines.flow.flowOf(emptyList<NovelUpdateWithRelations>())
            novelRepo.getFilteredNovelUpdatesAsFlow(
                // Recomputed per subscription, like its manga twin.
                after = recentsFeedCutoff(),
                limit = RECENTS_FEED_LIMIT,
                unread = f.unread.toBooleanOrNull(),
                started = f.started.toBooleanOrNull(),
                bookmarked = f.bookmarked.toBooleanOrNull(),
                includedCategories = f.categories.include,
                excludedCategories = f.categories.exclude,
            )
        }

    /**
     * Null until the first query answers, read by the recents updated lane as `loaded`. Novels need no
     * download-override map like the manga twin: progress is not a novel capability, so the queue state
     * rides this combine and a queue change re-derives the rows outright.
     */
    private val updateItems: StateFlow<List<NovelUpdatesItem>?> = combine(
        feedFlow(),
        // Wrapped so the manager is built on first collection, not when this property initializes.
        flow { emitAll(downloadManagerProvider().queueState) }.pausedWhileUnsubscribed(),
        // Downloaded stays a Kotlin filter: download state is on disk, not in the database.
        updatesPreferences.filterDownloaded.changes(),
        getCustomNovelInfo.subscribeAll(),
        // Re-emit when a download/delete changes the disk index so the row icon refreshes.
        novelDownloadCache.changes.pausedWhileUnsubscribed(),
    ) { updates, queue, filterDownloaded, customInfo, _ ->
        val queueById = queue.associate { it.chapterId to it.state.toDownloadState() }
        updates
            .map { update ->
                NovelUpdatesItem(
                    update = update,
                    downloadState = downloadStateOf(queueById[update.chapterId]) {
                        novelDownloadCache.isChapterDownloaded(
                            update.source,
                            update.novelTitle,
                            update.chapterName,
                            update.chapterUrl,
                        )
                    },
                )
            }
            .filter { applyFilter(filterDownloaded) { it.downloadState == Download.State.DOWNLOADED } }
            // Display-only custom-info overlay, applied last and keyed by the real novel id.
            // Filters and download detection ran on the raw values above.
            .overlayCustomInfo(customInfo.associateBy { it.novelId }, { it.update.novelId }) {
                copy(update = update.withCustomInfo(it))
            }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope + subscriberGate, SharingStarted.Eagerly, null)

    val state: StateFlow<State> = updateItems
        .map { State(isLoading = it == null, items = it.orEmpty()) }
        .stateIn(viewModelScope + subscriberGate, subscriberGate.whileSubscribed(5.seconds), State())

    /** Everything the feed query answers. Scanlator-exclusion is manga-only, so it has no twin here. */
    private data class SqlFilters(
        val unread: TriState,
        val started: TriState,
        val bookmarked: TriState,
        val categories: RecentsCategoryFilter,
        val novelsEnabled: Boolean,
    )

    @Immutable
    data class State(
        val isLoading: Boolean = true,
        val items: List<NovelUpdatesItem> = emptyList(),
    )
}

@Immutable
data class NovelUpdatesItem(
    val update: NovelUpdateWithRelations,
    val downloadState: Download.State,
)
