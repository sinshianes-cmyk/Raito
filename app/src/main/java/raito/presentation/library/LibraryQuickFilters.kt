package raito.presentation.library

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.icerock.moko.resources.StringResource
import mihon.app.di.appGraph
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.TriState
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.TonalFilterChip
import tachiyomi.presentation.core.components.material.ScreenHorizontalPadding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

/**
 * One-tap library filters under the toolbar: Unread, Started, Downloaded, Completed. Each chip flips
 * the same tri-state preference the Filter sheet edits, so the two always agree, and a chip only ever
 * sets "include" (the sheet's exclude state shows as an unselected chip and is cleared by a tap).
 */
@Composable
fun LibraryQuickFilters(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val libraryPreferences = remember { context.appGraph.libraryPreferences }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = ScreenHorizontalPadding, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        QuickFilterChip(MR.strings.action_filter_unread, libraryPreferences.filterUnread)
        QuickFilterChip(MR.strings.label_started, libraryPreferences.filterStarted)
        QuickFilterChip(MR.strings.label_downloaded, libraryPreferences.filterDownloaded)
        QuickFilterChip(MR.strings.completed, libraryPreferences.filterCompleted)
    }
}

@Composable
private fun QuickFilterChip(label: StringResource, preference: Preference<TriState>) {
    val state by preference.collectAsState()
    TonalFilterChip(
        selected = state == TriState.ENABLED_IS,
        onClick = {
            preference.set(if (state == TriState.ENABLED_IS) TriState.DISABLED else TriState.ENABLED_IS)
        },
        label = { Text(stringResource(label)) },
    )
}
