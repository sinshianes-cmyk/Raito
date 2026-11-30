package raito.presentation.library

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import mihon.app.di.appGraph
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A "jump back" pill for the single-list library. The spot the list was last left at (its first
 * visible row and offset) is stored per [scope]; when the list opens somewhere else, usually back at
 * the top after a restart, the pill offers a one-tap return. Any scroll by the person dismisses it.
 *
 * The row index alone is stored, not an entry id, because the single list is assembled from
 * categories and groups that can reorder, so a stale index only lands near the old spot. It is
 * clamped to the list, never beyond it.
 */
@Composable
fun BoxScope.LibraryCheckpointPill(
    gridState: LazyGridState,
    scope: String,
    enabled: Boolean,
    bottomPadding: Dp,
) {
    val context = LocalContext.current
    val checkpoint = remember(scope) { context.appGraph.uiPreferences.listCheckpointAt(scope) }
    var offered by remember(scope) { mutableStateOf<Pair<Int, Int>?>(null) }

    // Decide once the list has content: offer the stored spot only if the list is not already there.
    LaunchedEffect(scope, enabled) {
        offered = null
        if (!enabled) return@LaunchedEffect
        val saved = checkpoint.get().split(':').mapNotNull { it.toIntOrNull() }
        if (saved.size == 2 && saved[0] > MinRowsAway) {
            androidx.compose.runtime.snapshotFlow { gridState.layoutInfo.totalItemsCount }
                .collect { total ->
                    if (total > 0 && offered == null && gridState.firstVisibleItemIndex + MinRowsAway < saved[0]) {
                        offered = saved[0].coerceAtMost(total - 1) to saved[1]
                    }
                }
        }
    }

    // Any drag dismisses the offer, and the spot the person settles on becomes the new checkpoint.
    // Only a finished scroll writes: the first emission is the list at rest on open, and writing it
    // would overwrite the spot the pill is about to offer.
    LaunchedEffect(scope, enabled) {
        if (!enabled) return@LaunchedEffect
        var wasScrolling = false
        androidx.compose.runtime.snapshotFlow { gridState.isScrollInProgress }.collect { scrolling ->
            if (scrolling) {
                offered = null
            } else if (wasScrolling) {
                checkpoint.set("${gridState.firstVisibleItemIndex}:${gridState.firstVisibleItemScrollOffset}")
            }
            wasScrolling = scrolling
        }
    }
    val coroutineScope = rememberCoroutineScope()

    AnimatedVisibility(
        visible = enabled && offered != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { it / 2 },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = bottomPadding + 72.dp),
    ) {
        AssistChip(
            onClick = {
                offered?.let { (index, offset) ->
                    offered = null
                    coroutineScope.launch { gridState.scrollToItem(index, offset) }
                }
            },
            label = { Text(stringResource(MR.strings.list_checkpoint_jump)) },
        )
    }
}

private const val MinRowsAway = 3
