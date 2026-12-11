package raito.presentation.browse

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.zacsweers.metrox.viewmodel.metroViewModel
import eu.kanade.presentation.components.TabbedScreen
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.ui.browse.extension.ExtensionsViewModel
import raito.presentation.browse.extension.raitoExtensionsTab
import raito.presentation.browse.feed.raitoFeedTab
import raito.presentation.browse.migrate.raitoMigrateSourceTab
import raito.presentation.theme.LocalDriftSurface
import tachiyomi.i18n.MR

/** Extensions, Migrate and the opt-in Feed, pushed from the Explore page's Manage link. */
class BrowseManageScreen(
    // RK: set when Drift shows this screen as the Extensions side screen, where back closes that layer, not the stack.
    private val onBack: (() -> Unit)? = null,
    private val initialPage: Int = 0,
) : Screen() {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val browseViewModel = metroViewModel<RaitoBrowseViewModel>()
        val searchQuery by browseViewModel.searchQuery.collectAsStateWithLifecycle()
        val extensionsViewModel = metroViewModel<ExtensionsViewModel>()
        val showFeed by browseViewModel.showFeedTab.collectAsStateWithLifecycle()
        val feedTab = if (showFeed) raitoFeedTab() else null

        val tabs = listOfNotNull(
            raitoExtensionsTab(extensionsViewModel, browseViewModel),
            raitoMigrateSourceTab(browseViewModel),
            feedTab,
        )
        val up: () -> Unit = onBack ?: { navigator.pop(); Unit } // RK: typed, so the lambda's Boolean result is dropped
        val screen: @Composable () -> Unit = {
            TabbedScreen(
                titleRes = MR.strings.label_extensions,
                tabs = tabs,
                state = rememberPagerState(initialPage.coerceIn(0, tabs.lastIndex)) { tabs.size },
                searchQuery = searchQuery,
                onChangeSearchQuery = browseViewModel::search,
                navigateUp = up,
            )
        }
        // RK --> Drift: the same screen over the Drift backdrop, with the toolbar and surfaces left clear
        if (raito.presentation.theme.LocalDrift.current) {
            val scheme = MaterialTheme.colorScheme
            val clear = Color.Transparent
            MaterialTheme(
                colorScheme = scheme.copy(
                    background = clear,
                    surface = clear,
                    surfaceContainer = clear,
                    surfaceContainerLow = clear,
                    surfaceContainerHigh = clear,
                    onBackground = Color.White,
                    onSurface = Color.White,
                    onSurfaceVariant = Color.White.copy(alpha = 0.7f),
                ),
                typography = MaterialTheme.typography,
                shapes = MaterialTheme.shapes,
            ) {
                CompositionLocalProvider(
                    LocalDriftSurface provides true,
                    LocalContentColor provides Color.White,
                ) {
                    Box(Modifier.fillMaxSize().driftBackdrop()) { screen() }
                }
            }
        } else {
            screen()
        }
        // RK <--
    }
}
