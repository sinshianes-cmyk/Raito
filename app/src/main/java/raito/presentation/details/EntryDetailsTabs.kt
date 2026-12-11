package raito.presentation.details

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import eu.kanade.tachiyomi.ui.reader.loader.ChapterLoader
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import mihon.app.di.appGraph
import raito.domain.entry.EntryId
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

enum class DetailsTab { CHAPTERS, PAGES, BOOKMARKS }

private const val PAGE_COLUMNS = 3

/** The pages of one chapter, loaded through the reader's own loader so downloads and the cache apply. */
class ChapterPages(
    val mangaId: Long,
    val chapterId: Long,
    val chapter: ReaderChapter,
) {
    /** One page at a time: the online loader drops queued pages far from the last one asked for. */
    val lock = Mutex()
}

sealed interface PagesState {
    data object Loading : PagesState
    data class Failed(val message: String) : PagesState
    data class Ready(val pages: ChapterPages, val items: List<ReaderPage>) : PagesState
}

/** DropSauce's details tabs: which one is open, and the Pages tab's content. */
class EntryDetailsTabsState(
    val enabled: Boolean,
    val selected: DetailsTab,
    val available: List<DetailsTab>,
    val pages: PagesState,
    val select: (DetailsTab) -> Unit,
)

@Composable
fun rememberEntryDetailsTabs(state: EntryDetailsScreenState.Loaded): EntryDetailsTabsState {
    val context = LocalContext.current
    val preferences = remember { runCatching { context.appGraph.uiPreferences }.getOrNull() }
    val enabled = preferences?.pagesTab?.collectAsState()?.value ?: false
    // a novel chapter is text, so there are no page images to show
    val available = if (state.entryId is EntryId.Manga) {
        DetailsTab.entries
    } else {
        listOf(DetailsTab.CHAPTERS, DetailsTab.BOOKMARKS)
    }
    var index by rememberSaveable {
        val default = preferences?.detailsTab?.get() ?: 0
        mutableIntStateOf(if (default == -1) preferences?.detailsLastTab?.get() ?: 0 else default)
    }
    val selected = DetailsTab.entries.getOrNull(index)?.takeIf { enabled && it in available } ?: DetailsTab.CHAPTERS

    val chapterId = state.resumeChapterId
        ?: state.chapters.items.filterIsInstance<EntryChapterListItem.Chapter>().lastOrNull()?.id
    var pages by remember { mutableStateOf<PagesState>(PagesState.Loading) }
    if (selected == DetailsTab.PAGES && chapterId != null) {
        LaunchedEffect(chapterId) {
            pages = PagesState.Loading
            pages = loadPages(context, chapterId)
        }
        DisposableEffect(chapterId) {
            onDispose {
                (pages as? PagesState.Ready)?.pages?.chapter?.pageLoader?.recycle()
                pages = PagesState.Loading
            }
        }
    }

    return EntryDetailsTabsState(enabled, selected, available, pages) {
        index = it.ordinal
        preferences?.detailsLastTab?.set(it.ordinal)
    }
}

private suspend fun loadPages(context: Context, chapterId: Long): PagesState = try {
    withContext(Dispatchers.IO) {
        val graph = context.appGraph
        val chapter = graph.getChapter.await(chapterId) ?: error("Chapter not found")
        // the chapter's own manga, so a merged series reads from the member that has it
        val manga = graph.getManga.await(chapter.mangaId) ?: error("Entry not found")
        val loader = ChapterLoader(
            context,
            graph.downloadManager,
            graph.downloadProvider,
            graph.chapterCache,
            graph.appScope,
            { false },
            graph.readerPreferences,
            manga,
            graph.sourceManager.getOrStub(manga.source),
        )
        val readerChapter = ReaderChapter(chapter)
        loader.loadChapter(readerChapter)
        PagesState.Ready(ChapterPages(manga.id, chapterId, readerChapter), readerChapter.pages.orEmpty())
    }
} catch (e: CancellationException) {
    throw e
} catch (e: Throwable) {
    PagesState.Failed(e.message.orEmpty())
}

fun LazyListScope.entryTabRowItem(tabs: EntryDetailsTabsState) {
    if (!tabs.enabled) return
    item(key = "rk-details-tabs") {
        PrimaryTabRow(selectedTabIndex = tabs.available.indexOf(tabs.selected)) {
            tabs.available.forEach { tab ->
                Tab(
                    selected = tab == tabs.selected,
                    onClick = { tabs.select(tab) },
                    text = {
                        Text(
                            stringResource(
                                when (tab) {
                                    DetailsTab.CHAPTERS -> MR.strings.chapters
                                    DetailsTab.PAGES -> MR.strings.details_tab_pages
                                    DetailsTab.BOOKMARKS -> MR.strings.label_bookmarks
                                },
                            ),
                        )
                    },
                )
            }
        }
    }
}

fun LazyListScope.entryPageItems(state: PagesState) {
    when (state) {
        PagesState.Loading -> item(key = "rk-pages-loading") {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is PagesState.Failed -> item(key = "rk-pages-failed") {
            Text(state.message, modifier = Modifier.padding(16.dp))
        }
        is PagesState.Ready -> {
            val rows = state.items.chunked(PAGE_COLUMNS)
            items(rows.size, key = { "rk-pages-${state.pages.chapterId}-$it" }) { row ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rows[row].forEach { PageThumbnail(state.pages, it, Modifier.weight(1f)) }
                    repeat(PAGE_COLUMNS - rows[row].size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun PageThumbnail(pages: ChapterPages, page: ReaderPage, modifier: Modifier) {
    val context = LocalContext.current
    val bytes by produceState<ByteArray?>(null, page) {
        value = withContext(Dispatchers.IO) {
            pages.lock.withLock {
                try {
                    // the local loaders have their pages ready at once; the online one queues them
                    if (page.status != Page.State.Ready) {
                        // loadPage may go on to preload the rest, so wait for this page only
                        coroutineScope {
                            val load = launch { pages.chapter.pageLoader?.loadPage(page) }
                            page.statusFlow.first { it == Page.State.Ready || it is Page.State.Error }
                            load.cancel()
                        }
                    }
                    page.stream?.invoke()?.use { it.readBytes() }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    null
                }
            }
        }
    }
    Box(
        modifier = modifier
            .aspectRatio(2f / 3f)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable {
                context.startActivity(
                    ReaderActivity.newIntent(context, pages.mangaId, pages.chapterId, page.index),
                )
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        AsyncImage(
            model = bytes,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Text("${page.number}", style = MaterialTheme.typography.labelSmall)
    }
}
