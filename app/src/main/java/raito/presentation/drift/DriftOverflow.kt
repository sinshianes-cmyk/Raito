package raito.presentation.drift

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.staticCompositionLocalOf
import eu.kanade.presentation.components.AppBar
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.Label
import mihon.icons.materialsymbols.automirroredrounded.Sort
import mihon.icons.materialsymbols.automirroredroundedfilled.ViewList
import mihon.icons.materialsymbols.rounded.DeleteSweep
import mihon.icons.materialsymbols.rounded.Download
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.rounded.QueryStats
import mihon.icons.materialsymbols.rounded.Refresh
import mihon.icons.materialsymbols.roundedfilled.Extension
import mihon.icons.materialsymbols.roundedfilled.VisibilityOff
import raito.presentation.theme.LocalDrift
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Drift's top bar is one shell for every screen, so a screen's "more" menu (the three dots Material 3
 * puts in its own toolbar) is handed to the shell here. Each screen registers its overflow actions under
 * the key of the tab it lives on; the shell shows the active tab's list behind a button next to settings,
 * drawn by the same menu code the Material 3 toolbars use, so the content and behaviour match.
 */
object DriftOverflow {
    private val latest = HashMap<String, List<AppBar.OverflowAction>>()

    // Only the shape of a list (titles and checked state) is observable, so a screen re-registering
    // the same actions with fresh lambdas on every recomposition does not recompose the shell.
    private val shape = mutableStateMapOf<String, List<Pair<String, Boolean?>>>()

    internal fun set(key: String, actions: List<AppBar.OverflowAction>) {
        latest[key] = actions
        val sig = actions.map { it.title to it.checked }
        if (shape[key] != sig) shape[key] = sig
    }

    internal fun remove(key: String) {
        latest.remove(key)
        shape.remove(key)
    }

    /** The actions to show for [key]; each click goes to the screen's newest lambda. */
    @Composable
    fun actionsFor(key: String?): List<AppBar.OverflowAction> {
        if (key == null) return emptyList()
        if (shape[key] == null) return emptyList()
        return latest[key].orEmpty().mapIndexed { i, a ->
            a.copy(onClick = { latest[key]?.getOrNull(i)?.onClick?.invoke() })
        }
    }
}

/** The tab key the shell gives each page, so a screen registers its overflow for the right tab. */
val LocalDriftOverflowKey = staticCompositionLocalOf<String?> { null }

/** Registers [actions] as the overflow of the Drift tab this screen is on; a no-op outside Drift. */
@Composable
fun RegisterDriftOverflow(actions: List<AppBar.OverflowAction>) {
    if (!LocalDrift.current) return
    val key = LocalDriftOverflowKey.current ?: return
    SideEffect { DriftOverflow.set(key, actions) }
    DisposableEffect(key) { onDispose { DriftOverflow.remove(key) } }
}

/** Library's menu, in the order the Material 3 toolbar shows it. */
@Composable
fun driftLibraryOverflow(
    incognito: Boolean,
    onToggleIncognito: () -> Unit,
    onSort: () -> Unit,
    onDisplay: () -> Unit,
    onCategories: () -> Unit,
    onDownloadQueue: () -> Unit,
): List<AppBar.OverflowAction> = listOf(
    AppBar.OverflowAction(
        title = stringResource(MR.strings.pref_incognito_mode),
        icon = MaterialSymbols.RoundedFilled.VisibilityOff,
        checked = incognito,
        onClick = onToggleIncognito,
    ),
    AppBar.OverflowAction(
        title = stringResource(MR.strings.action_sorting_order),
        icon = MaterialSymbols.AutoMirroredRounded.Sort,
        hasSubmenu = true,
        onClick = onSort,
    ),
    AppBar.OverflowAction(
        title = stringResource(MR.strings.action_display_options),
        icon = MaterialSymbols.AutoMirroredRoundedFilled.ViewList,
        onClick = onDisplay,
    ),
    AppBar.OverflowAction(
        title = stringResource(MR.strings.action_manage_categories),
        icon = MaterialSymbols.AutoMirroredRounded.Label,
        onClick = onCategories,
    ),
    AppBar.OverflowAction(
        title = stringResource(MR.strings.label_download_queue),
        icon = MaterialSymbols.Rounded.Download,
        onClick = onDownloadQueue,
    ),
)

/** Updates / History's menu: incognito, upcoming, update library, clear history, queue and statistics. */
@Composable
fun driftRecentsOverflow(
    incognito: Boolean,
    onToggleIncognito: () -> Unit,
    showsCalendar: Boolean,
    onCalendar: () -> Unit,
    showsRefresh: Boolean,
    onRefresh: () -> Unit,
    showsClearHistory: Boolean,
    onClearHistory: () -> Unit,
    onDownloadQueue: () -> Unit,
    onStats: () -> Unit,
): List<AppBar.OverflowAction> = buildList {
    add(
        AppBar.OverflowAction(
            title = stringResource(MR.strings.pref_incognito_mode),
            icon = MaterialSymbols.RoundedFilled.VisibilityOff,
            checked = incognito,
            onClick = onToggleIncognito,
        ),
    )
    if (showsCalendar) add(AppBar.OverflowAction(title = stringResource(MR.strings.action_view_upcoming), onClick = onCalendar))
    if (showsRefresh) {
        add(AppBar.OverflowAction(title = stringResource(MR.strings.action_update_library), icon = MaterialSymbols.Rounded.Refresh, onClick = onRefresh))
    }
    if (showsClearHistory) {
        add(AppBar.OverflowAction(title = stringResource(MR.strings.pref_clear_history), icon = MaterialSymbols.Rounded.DeleteSweep, onClick = onClearHistory))
    }
    add(AppBar.OverflowAction(title = stringResource(MR.strings.label_download_queue), icon = MaterialSymbols.Rounded.Download, onClick = onDownloadQueue))
    add(AppBar.OverflowAction(title = stringResource(MR.strings.label_stats), icon = MaterialSymbols.Rounded.QueryStats, onClick = onStats))
}

/** Browse's menu: filter sources, the download queue and extensions. Drift's Browse is one tile grid, so no display modes. */
@Composable
fun driftBrowseOverflow(
    onFilter: () -> Unit,
    onDownloadQueue: () -> Unit,
    onManage: () -> Unit,
): List<AppBar.OverflowAction> = listOf(
    AppBar.OverflowAction(
        title = stringResource(MR.strings.explore_menu_filter_sources),
        icon = MaterialSymbols.Rounded.FilterList,
        onClick = onFilter,
    ),
    AppBar.OverflowAction(
        title = stringResource(MR.strings.label_download_queue),
        icon = MaterialSymbols.Rounded.Download,
        onClick = onDownloadQueue,
    ),
    AppBar.OverflowAction(
        title = stringResource(MR.strings.explore_menu_manage_extensions),
        icon = MaterialSymbols.RoundedFilled.Extension,
        onClick = onManage,
    ),
)
