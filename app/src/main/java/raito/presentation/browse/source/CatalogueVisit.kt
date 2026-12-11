package raito.presentation.browse.source

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import eu.kanade.presentation.components.AlertDialog
import kotlinx.coroutines.flow.first
import mihon.app.di.appGraph
import raito.domain.source.NsfwIncognito
import raito.domain.source.SourceKey
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/** What opening a source does besides listing it: remembers the visit, and asks about NSFW incognito once. */
@Composable
fun CatalogueVisit(key: SourceKey) {
    val context = LocalContext.current
    val graph = remember { context.appGraph }
    val preferences = remember { graph.raitoSourcePreferences }
    var ask by remember { mutableStateOf(false) }

    LaunchedEffect(key) {
        val serialized = key.serialize()
        val older = preferences.recentSources.get().lines().filter { it.isNotBlank() && it != serialized }
        preferences.recentSources.set((listOf(serialized) + older).joinToString("\n"))
        if (key is SourceKey.Manga && preferences.nsfwIncognito.get() == NsfwIncognito.ASK) {
            ask = graph.getIncognitoState.isNsfw(key.id).first()
        }
    }

    if (ask) {
        // as in DropSauce, the answer becomes the setting
        fun answer(value: NsfwIncognito) {
            preferences.nsfwIncognito.set(value)
            ask = false
        }
        AlertDialog(
            onDismissRequest = { ask = false },
            title = { Text(stringResource(MR.strings.pref_incognito_nsfw)) },
            text = { Text(stringResource(MR.strings.incognito_nsfw_question)) },
            confirmButton = {
                TextButton(onClick = { answer(NsfwIncognito.ENABLED) }) {
                    Text(stringResource(MR.strings.action_enable))
                }
            },
            dismissButton = {
                TextButton(onClick = { answer(NsfwIncognito.DISABLED) }) {
                    Text(stringResource(MR.strings.action_disable))
                }
            },
        )
    }
}
