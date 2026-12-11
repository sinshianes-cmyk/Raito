package raito.presentation.browse.extension

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.extension.model.Extension
import kotlinx.coroutines.flow.combine
import mihon.app.di.appGraph
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** Store extensions that serve a source the library uses but that is not installed. */
@Composable
fun RecommendedExtensions(onInstall: (Extension.Available) -> Unit) {
    val context = LocalContext.current
    val graph = remember { context.appGraph }
    val recommended by produceState(emptyList<Extension.Available>()) {
        val library = graph.getFavorites.await().map { it.source }.toSet()
        combine(
            graph.extensionManager.availableExtensionsFlow,
            graph.extensionManager.loadedExtensionsFlow,
        ) { available, loaded ->
            val installed = loaded.flatMap { extension -> extension.sources.map { it.id } }.toSet()
            val missing = library - installed
            available.filter { extension -> extension.sources.any { it.id in missing } }
                .distinctBy { it.pkgName }
        }.collect { value = it }
    }
    if (recommended.isEmpty()) return

    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(stringResource(MR.strings.ext_recommended_for_library), style = MaterialTheme.typography.titleSmall)
        recommended.forEach { extension ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(extension.name, modifier = Modifier.weight(1f))
                TextButton(onClick = { onInstall(extension) }) { Text(stringResource(MR.strings.ext_install)) }
            }
        }
    }
}
