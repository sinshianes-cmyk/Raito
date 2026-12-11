package raito.presentation.browse.source

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.flow.first
import mihon.app.di.appGraph
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

@Composable
fun MangaSourceOptions(sourceId: Long, onDone: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val graph = remember { context.appGraph }
    val slowed by graph.downloadPreferences.slowedSources.collectAsState()
    val baseUrl by produceState<String?>(null, sourceId) {
        value = (graph.sourceManager.get(sourceId) as? HttpSource)?.baseUrl
    }
    val extension by produceState<Extension.Loaded?>(null, sourceId) {
        value = graph.extensionManager.loadedExtensionsFlow.first()
            .find { extension -> extension.sources.any { it.id == sourceId } }
    }
    val id = sourceId.toString()

    Row(
        modifier = Modifier
            .clickable { graph.downloadPreferences.slowedSources.set(if (id in slowed) slowed - id else slowed + id) }
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(MR.strings.pref_download_slowdown), modifier = Modifier.weight(1f))
        Switch(checked = id in slowed, onCheckedChange = null)
    }

    @Composable
    fun Action(text: String, onClick: () -> Unit) {
        Text(text, modifier = Modifier.clickable(onClick = onClick).fillMaxWidth().padding(vertical = 16.dp))
    }

    val url = baseUrl?.toHttpUrlOrNull()
    if (url != null) {
        val replayHosts by graph.networkPreferences.replayChallengeHosts.collectAsState()
        val on = url.host in replayHosts
        Row(
            modifier = Modifier
                .clickable {
                    graph.networkPreferences.replayChallengeHosts.set(
                        if (on) replayHosts - url.host else replayHosts + url.host,
                    )
                }
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(MR.strings.pref_intercept_cloudflare))
                Text(
                    stringResource(MR.strings.pref_intercept_cloudflare_summary),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Switch(checked = on, onCheckedChange = null)
        }
        Action(stringResource(MR.strings.action_open_in_browser)) {
            uriHandler.openUri(url.toString())
            onDone()
        }
        Action(stringResource(MR.strings.pref_clear_cookies)) {
            graph.networkHelper.cookieJar.remove(url)
            context.toast(MR.strings.cookies_cleared)
            onDone()
        }
    }
    val installed = extension as? Extension.Installed
    if (installed != null) {
        Action(stringResource(MR.strings.ext_uninstall)) {
            graph.extensionManager.uninstallExtension(installed)
            onDone()
        }
    }
}
