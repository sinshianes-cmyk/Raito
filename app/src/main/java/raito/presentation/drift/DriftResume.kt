package raito.presentation.drift

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import mihon.app.di.appGraph
import kotlin.time.Instant

/** The series read last, as the island shows it: a title, where reading stopped, how far through it is. */
internal class DriftResume(
    val title: String,
    val chapterLabel: String,
    val progress: Float,
    val intent: (Context) -> Intent,
)

/**
 * The newest read across manga and novels, the same history the Continue button reads, so it follows
 * incognito the way that does. Null until something has been read.
 */
@Composable
internal fun rememberDriftResume(): State<DriftResume?> {
    val context = LocalContext.current
    val graph = remember { context.appGraph }
    return produceState<DriftResume?>(initialValue = null) {
        val mangaFlow = graph.getHistory.subscribe("")
        val novelFlow = if (graph.raitoSourcePreferences.novelsEnabled.get()) {
            graph.getNovelHistory.subscribe("")
        } else {
            flowOf(emptyList())
        }
        combine(mangaFlow, novelFlow) { manga, novels ->
            val m = manga.firstOrNull()?.let { h ->
                (h.readAt ?: Instant.fromEpochMilliseconds(0)) to DriftResume(
                    title = h.title,
                    chapterLabel = h.chapterName.ifBlank { h.chapterNumber.toString() },
                    progress = if (h.chapterCount > 0) h.chaptersRead.toFloat() / h.chapterCount else 0f,
                    intent = { c -> ReaderActivity.newIntent(c, h.mangaId, h.chapterId) },
                )
            }
            val n = novels.firstOrNull()?.let { h ->
                (h.readAt ?: Instant.fromEpochMilliseconds(0)) to DriftResume(
                    title = h.title,
                    chapterLabel = h.chapterName.ifBlank { h.chapterNumber.toString() },
                    progress = if (h.chapterCount > 0) h.chaptersRead.toFloat() / h.chapterCount else 0f,
                    intent = { c -> ReaderActivity.newNovelIntent(c, h.novelId, h.chapterId) },
                )
            }
            listOfNotNull(m, n).maxByOrNull { it.first }?.second
        }.collect { value = it }
    }
}
