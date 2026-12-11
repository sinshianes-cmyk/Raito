package raito.presentation.migrate.flow

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import kotlinx.coroutines.flow.first
import mihon.app.di.appGraph
import raito.domain.library.ContentType
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource

private data class FromSource(val id: Long, val name: String, val ids: List<Long>, val recommended: Boolean)

/**
 * DropSauce's first migration step: pick every source to move away from. The targets, their order and the
 * matching are the app's own migration flow.
 */
class MigrateExtensionsScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        var selected by rememberSaveable { mutableStateOf(emptyList<Long>()) }
        var review by rememberSaveable { mutableStateOf(true) }
        val sources by produceState(emptyList<FromSource>()) {
            val graph = context.appGraph
            val installed = graph.extensionManager.loadedExtensionsFlow.first()
                .flatMap { extension -> extension.sources.map { it.id } }
                .toSet()
            val listed = graph.extensionManager.availableExtensionsFlow.first()
                .flatMap { extension -> extension.sources.map { it.id } }
                .toSet()
            value = graph.getFavorites.await()
                .groupBy { it.source }
                .map { (id, manga) ->
                    FromSource(
                        id = id,
                        name = graph.sourceManager.getOrStub(id).name,
                        ids = manga.map { it.id },
                        // neither installed nor in any store; 0 is the local source
                        recommended = id != 0L && id !in installed && id !in listed,
                    )
                }
                .sortedWith(compareByDescending<FromSource> { it.recommended }.thenBy { it.name.lowercase() })
        }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.pref_migrate_extensions),
                    navigateUp = navigator::pop,
                    scrollBehavior = it,
                )
            },
            bottomBar = {
                Button(
                    enabled = selected.isNotEmpty(),
                    onClick = {
                        val ids = sources.filter { it.id in selected }.flatMap { it.ids }
                        navigator.push(EntryMigrationConfigScreen(ContentType.MANGA, ids, autoAccept = !review))
                    },
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                ) {
                    Text(stringResource(MR.strings.migrationConfigScreen_continueButtonText))
                }
            },
        ) { contentPadding ->
            LazyColumn(contentPadding = contentPadding) {
                item {
                    Row(
                        Modifier.clickable { review = !review }.fillMaxWidth().padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(MR.strings.migrate_review_matches), Modifier.weight(1f))
                        Switch(checked = review, onCheckedChange = null)
                    }
                }
                items(sources, key = { it.id }) { source ->
                    val checked = source.id in selected
                    Row(
                        Modifier
                            .clickable { selected = if (checked) selected - source.id else selected + source.id }
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null)
                        Text("${source.name} (${source.ids.size})", Modifier.weight(1f).padding(start = 12.dp))
                        if (source.recommended) {
                            Text(
                                stringResource(MR.strings.migrate_recommended),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}
