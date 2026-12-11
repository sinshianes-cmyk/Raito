package raito.presentation.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.ui.model.SearchSuggestionType
import eu.kanade.tachiyomi.ui.library.LibraryItem
import kotlinx.coroutines.flow.first
import mihon.app.di.appGraph
import raito.domain.source.SourceKey
import raito.presentation.browse.catalogue.EntryCatalogueScreen
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

private const val MAX_PER_GROUP = 6
private const val MAX_RECENT = 20

/**
 * DropSauce's search suggestions under the library search field. [library] is the unfiltered library,
 * so a suggestion is not limited to what the current text already matches.
 */
@Composable
fun LibrarySearchSuggestions(
    query: String,
    library: List<LibraryItem>,
    onQuery: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val navigator = LocalNavigator.currentOrThrow
    val graph = remember { context.appGraph }
    val types by graph.uiPreferences.searchSuggestions.collectAsState()
    val recent by graph.uiPreferences.recentSearches.collectAsState()
    var picked by remember { mutableStateOf<String?>(null) }

    // the last thing typed is remembered when the search closes
    val lastQuery = remember { mutableStateOf("") }
    if (query.isNotBlank()) lastQuery.value = query.trim()
    val latest by rememberUpdatedState(lastQuery.value)
    DisposableEffect(Unit) {
        onDispose {
            if (latest.isNotEmpty()) {
                val old = graph.uiPreferences.recentSearches.get().lines().filter { it.isNotBlank() && it != latest }
                graph.uiPreferences.recentSearches.set((listOf(latest) + old).take(MAX_RECENT).joinToString("\n"))
            }
        }
    }
    if (query == picked) return

    val history by produceState(emptyList<String>()) {
        value = graph.historyRepository.getHistory("").first().map { it.title }.distinct()
    }
    val sources by produceState(emptyList<Pair<Long, String>>()) {
        value = graph.sourceManager.getOnlineSources().map { it.id to it.name }
    }
    val lastUsed = remember { graph.raitoSourcePreferences.lastUsedSource.get() }

    fun matching(values: Iterable<String>) = values.asSequence()
        .filter { it.isNotBlank() && it.contains(query, ignoreCase = true) }
        .distinct()
        .take(MAX_PER_GROUP)
        .toList()

    val pick: (String) -> Unit = {
        picked = it
        onQuery(it)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 280.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        SearchSuggestionType.entries.filter { it.name in types }.forEach { type ->
            val values: List<Pair<String, () -> Unit>> = when (type) {
                SearchSuggestionType.GENRES -> matching(
                    library.flatMap { it.libraryManga.manga.genre.orEmpty() }
                        .groupingBy { it }.eachCount()
                        .entries.sortedByDescending { it.value }.map { it.key },
                ).map { it to { pick(it) } }
                SearchSuggestionType.QUERIES_RECENT -> matching(recent.lines()).map { it to { pick(it) } }
                // titles read lately, which need not be in the library
                SearchSuggestionType.QUERIES_SUGGEST -> matching(history).map { it to { pick(it) } }
                SearchSuggestionType.MANGA -> if (query.isEmpty()) {
                    emptyList()
                } else {
                    matching(library.map { it.libraryManga.manga.title }).map { it to { pick(it) } }
                }
                SearchSuggestionType.SOURCES -> if (query.isEmpty()) {
                    emptyList()
                } else {
                    sources.filter { it.second.contains(query, ignoreCase = true) }.take(MAX_PER_GROUP)
                        .map { (id, name) -> name to { navigator.push(EntryCatalogueScreen(SourceKey.Manga(id))) } }
                }
                SearchSuggestionType.RECENT_SOURCES -> if (query.isNotEmpty() || lastUsed == null) {
                    emptyList()
                } else {
                    val name = when (lastUsed) {
                        is SourceKey.Manga -> sources.firstOrNull { it.first == lastUsed.id }?.second
                        is SourceKey.Novel -> lastUsed.rawId
                    }
                    listOfNotNull(name?.let { it to { navigator.push(EntryCatalogueScreen(lastUsed)) } })
                }
                SearchSuggestionType.AUTHORS -> if (query.isEmpty()) {
                    emptyList()
                } else {
                    matching(library.mapNotNull { it.libraryManga.manga.author }).map { it to { pick(it) } }
                }
            }
            if (values.isNotEmpty()) SuggestionGroup(stringResource(type.titleRes), values)
        }
    }
}

@Composable
private fun SuggestionGroup(title: String, values: List<Pair<String, () -> Unit>>) {
    Text(title, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        values.forEach { (label, onClick) ->
            AssistChip(onClick = onClick, label = { Text(label, maxLines = 1) })
        }
    }
}
