package raito.presentation.drift

import android.content.Context
import android.content.Intent
import eu.kanade.tachiyomi.ui.reader.ReaderActivity
import mihon.app.di.appGraph
import raito.domain.entry.EntryId

/** One row of the details sheet's chapter list, whichever kind of entry it came from. */
internal class DriftChapter(
    val number: String,
    val title: String,
    val read: Boolean,
    /** Where reading picks up: the first chapter not yet read. */
    val resume: Boolean,
    /** Pages read of pages known, for a chapter left half way; null when unknown or not started. */
    val page: Pair<Int, Int>?,
    val intent: (Context) -> Intent,
)

private const val WINDOW_BEHIND = 3
private const val WINDOW_AHEAD = 2

private fun numberLabel(n: Double, fallback: Int): String = when {
    n < 0 -> fallback.toString()
    n % 1.0 == 0.0 -> n.toInt().toString()
    else -> n.toString()
}

/**
 * The chapters around where reading stands, newest first, as the demo's sheet shows them: a few already
 * read below the resume point and a couple released after it. Manga and novels share the shape; only
 * the source of the rows and the reader intent differ.
 */
internal suspend fun loadDriftChapters(context: Context, id: EntryId): List<DriftChapter> {
    val graph = context.appGraph
    // Reading order, oldest first: sources number their chapters newest first, so source order runs backwards.
    val rows: List<DriftChapter> = when (id) {
        is EntryId.Manga -> graph.getChaptersByMangaId.await(id.rawId).sortedByDescending { it.sourceOrder }
            .mapIndexed { i, c ->
                DriftChapter(
                    number = numberLabel(c.chapterNumber, i + 1),
                    title = c.name,
                    read = c.read,
                    resume = false,
                    page = if (!c.read && c.lastPageRead > 0 && c.pageCount > 0) (c.lastPageRead + 1) to c.pageCount else null,
                    intent = { ctx -> ReaderActivity.newIntent(ctx, id.rawId, c.id) },
                )
            }
        is EntryId.Novel -> graph.novelChapterRepository.getByNovelId(id.rawId).sortedByDescending { it.sourceOrder }
            .mapIndexed { i, c ->
                DriftChapter(
                    number = numberLabel(c.chapterNumber, i + 1),
                    title = c.name,
                    read = c.read,
                    resume = false,
                    page = null,
                    intent = { ctx -> ReaderActivity.newNovelIntent(ctx, id.rawId, c.id) },
                )
            }
    }
    if (rows.isEmpty()) return rows
    val resumeAt = rows.indexOfFirst { !it.read }.takeIf { it >= 0 } ?: rows.lastIndex
    val from = (resumeAt - WINDOW_BEHIND).coerceAtLeast(0)
    val to = (resumeAt + WINDOW_AHEAD).coerceAtMost(rows.lastIndex)
    return rows.subList(from, to + 1).mapIndexed { k, row ->
        DriftChapter(row.number, row.title, row.read, from + k == resumeAt && !row.read, row.page, row.intent)
    }.asReversed()
}
