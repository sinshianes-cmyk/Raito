package raito.presentation.drift

import android.content.Context
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.first
import mihon.app.di.appGraph
import raito.domain.source.SourceKey
import kotlin.math.absoluteValue

/**
 * A title the search overlay asked the shelf to open: the library finds it, scrolls to it and raises
 * its details sheet, then clears the request. A flow rather than a callback because the shelf may not
 * be composed yet (the library tab is still being switched to) when the tap lands.
 */
internal object DriftDetailsRequest {
    val title = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
}

/**
 * What Drift's top bar is searching and which screen it searches: each screen (History, Browse) reads this
 * and filters itself, so results keep that screen's own look, covers included.
 */
internal object DriftScreenSearch {
    val query = kotlinx.coroutines.flow.MutableStateFlow("")
    val target = kotlinx.coroutines.flow.MutableStateFlow("")
}

/** A title in the library, as the search overlay lists it. */
internal class DriftTitleHit(val title: String, val genres: List<String>)

/** A source the search can open straight away. */
internal class DriftSourceHit(val name: String, val lang: String, val key: SourceKey)

/** What the overlay searches over: every library title, manga and novels together, and every source. */
internal class DriftSearchIndex(val titles: List<DriftTitleHit>, val sources: List<DriftSourceHit>) {

    /** A title matches on its name or any of its genres. */
    fun titlesFor(query: String): List<DriftTitleHit> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return titles.filter { t -> t.title.lowercase().contains(q) || t.genres.any { it.lowercase().contains(q) } }
    }

    fun sourcesFor(query: String): List<DriftSourceHit> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return sources.filter { it.name.lowercase().contains(q) }
    }

    /** One title, the two most common genres and one source: what the empty search offers to try. */
    fun suggestions(): List<String> {
        val topGenres = titles.flatMap { it.genres }.groupingBy { it }.eachCount().entries
            .sortedByDescending { it.value }.take(2).map { it.key }
        return listOfNotNull(titles.firstOrNull()?.title) + topGenres + listOfNotNull(sources.firstOrNull()?.name)
    }
}

internal suspend fun loadDriftSearchIndex(context: Context): DriftSearchIndex {
    val graph = context.appGraph
    val novelsOn = graph.raitoSourcePreferences.novelsEnabled.get()
    val mangaTitles = graph.getLibraryManga.await().map { DriftTitleHit(it.manga.title, it.manga.genre.orEmpty()) }
    val novelTitles = if (novelsOn) {
        graph.novelRepository.getLibraryNovelAsFlow().first().map { DriftTitleHit(it.novel.title, it.novel.genre.orEmpty()) }
    } else {
        emptyList()
    }
    val mangaSources = graph.sourceManager.getOnlineSources().map { DriftSourceHit(it.name, it.lang, SourceKey.Manga(it.id)) }
    val novelSources = if (novelsOn) {
        graph.novelSourceManager.sources.first().map { DriftSourceHit(it.name, it.lang, SourceKey.Novel(it.id)) }
    } else {
        emptyList()
    }
    return DriftSearchIndex(
        titles = (mangaTitles + novelTitles).sortedBy { it.title.lowercase() },
        sources = (mangaSources + novelSources).sortedBy { it.name.lowercase() },
    )
}

/** Two colours from a name, so a title or source has the same tile every time it is listed. */
internal fun driftNameColors(name: String): Pair<Color, Color> {
    val hue = (name.hashCode().absoluteValue % 360).toFloat()
    return Color.hsv(hue, 0.62f, 0.95f) to Color.hsv((hue + 45f) % 360f, 0.78f, 0.6f)
}
