package raito.presentation.browse.extension

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.source.online.HttpSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import mihon.app.di.appGraph
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource

private const val TIMEOUT_MS = 60_000L

/** DropSauce's extension test: popular list, details, chapters and pages, per installed source. */
class ExtensionTestScreen : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val results = remember { mutableStateMapOf<Long, String>() }
        var running by remember { mutableStateOf(false) }
        val sources by produceState(emptyList<HttpSource>()) {
            value = context.appGraph.sourceManager.getOnlineSources().sortedBy { it.name.lowercase() }
        }

        fun run(targets: List<HttpSource>) {
            running = true
            scope.launch {
                try {
                    targets.forEach {
                        results[it.id] = "…"
                        results[it.id] = test(it)
                    }
                } finally {
                    running = false
                }
            }
        }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(MR.strings.pref_test_extensions),
                    navigateUp = navigator::pop,
                    scrollBehavior = it,
                )
            },
        ) { contentPadding ->
            LazyColumn(contentPadding = contentPadding) {
                item {
                    TextButton(enabled = !running, onClick = { run(sources) }) {
                        Text(stringResource(MR.strings.action_test_all))
                    }
                }
                items(sources, key = { it.id }) { source ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !running) { run(listOf(source)) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text("${source.name} (${source.lang})")
                        results[source.id]?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
    }

    private suspend fun test(source: HttpSource): String = withContext(Dispatchers.IO) {
        var step = "Popular"
        try {
            withTimeout(TIMEOUT_MS) {
                val manga = source.getPopularManga(1).mangas.firstOrNull() ?: error("empty list")
                step = "Details and chapters"
                val update = source.getMangaUpdate(manga, emptyList(), fetchDetails = true, fetchChapters = true)
                val chapter = update.chapters.firstOrNull() ?: error("no chapters")
                step = "Pages"
                val pages = source.getPageList(chapter)
                if (pages.isEmpty()) error("no pages")
                "✓ OK"
            }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            "✗ $step: timed out"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            "✗ $step: ${e.message}"
        }
    }
}
