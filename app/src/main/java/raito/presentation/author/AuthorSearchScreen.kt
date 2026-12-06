package raito.presentation.author

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.browse.source.globalsearch.GlobalSearchViewModel
import mihon.app.di.appGraph
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import raito.domain.library.ContentType
import raito.presentation.browse.detailsScreen
import raito.presentation.browse.globalsearch.MangaGlobalSearchProvider
import raito.presentation.browse.globalsearch.NovelGlobalSearchProvider
import raito.presentation.browse.globalsearch.SearchSourceFilter
import raito.presentation.novel.globalsearch.NovelGlobalSearchViewModel
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import androidx.compose.ui.platform.LocalContext

/**
 * The search a tap on one author or artist name opens: the titles that person is credited on across the
 * sources, for the content type of the page it came from. The name is one person (the details header
 * already splits "A, B" into two taps), and a source's hit counts only when its details name them.
 */
class AuthorSearchScreen(
    private val name: String,
    private val contentType: ContentType,
) : Screen() {

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current

        val mangaModel = assistedMetroViewModel<GlobalSearchViewModel, GlobalSearchViewModel.Factory> {
            create(initialExtensionFilter = null)
        }
        val novelModel = metroViewModel<NovelGlobalSearchViewModel>()
        val model = viewModel<AuthorSearchModel>()
        val state by model.state.collectAsStateWithLifecycle()

        val provider = remember(mangaModel, novelModel, contentType) {
            if (contentType == ContentType.NOVELS) NovelGlobalSearchProvider(novelModel) else MangaGlobalSearchProvider(mangaModel)
        }
        LaunchedEffect(name) {
            val filter = context.appGraph.raitoSourcePreferences.globalSearchSourceFilter.get()
            model.start(name, listOf(provider), filter)
        }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(MR.strings.author_search_title, name),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = navigator::pop) {
                            Icon(MaterialSymbols.AutoMirroredRounded.ArrowBack, contentDescription = null)
                        }
                    },
                )
            },
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                if (!state.finished) {
                    Text(
                        text = stringResource(MR.strings.author_search_searching, state.sourcesDone, state.sourcesTotal),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                    LinearProgressIndicator(
                        progress = { if (state.sourcesTotal == 0) 0f else state.sourcesDone / state.sourcesTotal.toFloat() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (state.finished && state.hits.isEmpty()) {
                    Text(
                        text = stringResource(MR.strings.author_search_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                }
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(state.hits, key = { "${it.key}:${it.row.key}" }) { hit ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { navigator.push(hit.row.detailsScreen(hit.key)) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(
                                model = hit.cover,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 56.dp, height = 80.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = hit.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = hit.sourceNames.joinToString(", "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
