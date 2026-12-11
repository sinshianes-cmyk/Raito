package raito.presentation.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.ui.library.LibraryItem
import mihon.app.di.appGraph
import raito.domain.entry.EntryId
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/** A chip that narrows the library to chosen extensions. Hidden with quick filters off, or with one source. */
@Composable
fun LibraryExtensionFilter(
    library: List<LibraryItem>,
    selected: List<Long>,
    onSelect: (List<Long>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val graph = remember { context.appGraph }
    val quickFilters by graph.uiPreferences.quickFilters.collectAsState()
    val sources by produceState(emptyList<Pair<Long, String>>(), library) {
        value = library.filter { it.entryId is EntryId.Manga }
            .map { it.libraryManga.manga.source }
            .distinct()
            .map { it to graph.sourceManager.getOrStub(it).name }
            .sortedBy { it.second.lowercase() }
    }
    if (selected.isEmpty() && (!quickFilters || sources.size < 2)) return

    var expanded by remember { mutableStateOf(false) }
    Box(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        FilterChip(
            selected = selected.isNotEmpty(),
            onClick = { expanded = true },
            label = {
                val names = sources.filter { it.first in selected }.joinToString { it.second }
                Text(names.ifEmpty { stringResource(MR.strings.label_extensions) }, maxLines = 1)
            },
        )
        DropdownMenu(expanded, onDismissRequest = { expanded = false }, modifier = Modifier.heightIn(max = 360.dp)) {
            sources.forEach { (id, name) ->
                DropdownMenuItem(
                    text = { Text(if (id in selected) "✓ $name" else name) },
                    onClick = { onSelect(if (id in selected) selected - id else selected + id) },
                )
            }
        }
    }
}
