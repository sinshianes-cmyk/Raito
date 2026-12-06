package eu.kanade.presentation.components

import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import mihon.icons.materialsymbols.rounded.Close
import mihon.icons.materialsymbols.rounded.Search
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import dev.icerock.moko.resources.StringResource
import kotlinx.coroutines.launch
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.components.material.TabText
import raito.presentation.theme.LocalDriftSurface
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun TabbedScreen(
    titleRes: StringResource,
    tabs: List<TabContent>,
    state: PagerState = rememberPagerState { tabs.size },
    searchQuery: String? = null,
    onChangeSearchQuery: (String?) -> Unit = {},
    navigateUp: (() -> Unit)? = null, // RK: back arrow for screens pushed on the stack
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        topBar = {
            val tab = tabs[state.currentPage]
            val searchEnabled = tab.searchEnabled

            // RK --> a tab with its own selection mode supplies the bar for it, and it is read off
            //        the tab on screen, so a live selection cannot leave its toolbar over a sibling.
            val actionMode = tab.actionModeToolbar
            if (actionMode != null) {
                actionMode()
            } else {
                // RK <--
                if (LocalDriftSurface.current) {
                    // RK --> Drift: Browse's top bar language: glass circle buttons and the big display heading
                    var searching by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
                    val glass = Modifier
                        .size(48.dp)
                        .clip(androidx.compose.foundation.shape.CircleShape)
                        .background(androidx.compose.ui.graphics.Color(0xCC18171D))
                        .border(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.18f), androidx.compose.foundation.shape.CircleShape)
                    Row(
                        Modifier.statusBarsPadding().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                    ) {
                        if (navigateUp != null) {
                            Box(glass.clickable(onClick = navigateUp), contentAlignment = Alignment.Center) {
                                androidx.compose.material3.Icon(
                                    MaterialSymbols.AutoMirroredRounded.ArrowBack,
                                    contentDescription = null,
                                    tint = androidx.compose.ui.graphics.Color.White,
                                )
                            }
                        }
                        if (searching && searchEnabled) {
                            val focus = androidx.compose.ui.focus.FocusRequester()
                            LaunchedEffect(Unit) { focus.requestFocus() }
                            androidx.compose.foundation.text.BasicTextField(
                                value = searchQuery.orEmpty(),
                                onValueChange = { onChangeSearchQuery(it) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = androidx.compose.ui.graphics.Color.White),
                                cursorBrush = androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.White),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(androidx.compose.ui.graphics.Color(0xCC18171D))
                                    .border(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.18f), androidx.compose.foundation.shape.CircleShape)
                                    .padding(horizontal = 20.dp, vertical = 13.dp)
                                    .focusRequester(focus),
                            )
                            Box(
                                glass.clickable { searching = false; onChangeSearchQuery(null) },
                                contentAlignment = Alignment.Center,
                            ) {
                                androidx.compose.material3.Icon(
                                    MaterialSymbols.Rounded.Close,
                                    contentDescription = null,
                                    tint = androidx.compose.ui.graphics.Color.White,
                                )
                            }
                        } else {
                            androidx.compose.material3.Text(
                                text = stringResource(titleRes),
                                style = MaterialTheme.typography.displaySmall,
                                color = androidx.compose.ui.graphics.Color.White,
                                modifier = Modifier.weight(1f).padding(start = 6.dp),
                            )
                            if (searchEnabled) {
                                Box(glass.clickable { searching = true; onChangeSearchQuery("") }, contentAlignment = Alignment.Center) {
                                    androidx.compose.material3.Icon(
                                        MaterialSymbols.Rounded.Search,
                                        contentDescription = null,
                                        tint = androidx.compose.ui.graphics.Color.White,
                                    )
                                }
                            }
                            if (tab.actions.isNotEmpty()) {
                                Box(
                                    Modifier
                                        .height(48.dp)
                                        .clip(androidx.compose.foundation.shape.CircleShape)
                                        .background(androidx.compose.ui.graphics.Color(0xCC18171D))
                                        .border(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.18f), androidx.compose.foundation.shape.CircleShape)
                                        .padding(horizontal = 4.dp),
                                    contentAlignment = Alignment.Center,
                                ) { Row { AppBarActions(tab.actions) } }
                            }
                        }
                    }
                    // RK <--
                } else {
                SearchToolbar(
                    titleContent = { AppBarTitle(stringResource(titleRes)) },
                    navigateUp = navigateUp, // RK
                    searchEnabled = searchEnabled,
                    searchQuery = if (searchEnabled) searchQuery else null,
                    onChangeSearchQuery = onChangeSearchQuery,
                    actions = { AppBarActions(tab.actions) },
                )
                }
                // RK -->
            }
            // RK <--
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { contentPadding ->
        Column(
            modifier = Modifier.padding(
                top = contentPadding.calculateTopPadding(),
                start = contentPadding.calculateStartPadding(LocalLayoutDirection.current),
                end = contentPadding.calculateEndPadding(LocalLayoutDirection.current),
            ),
        ) {
            if (LocalDriftSurface.current) {
                // RK --> Drift: glass pills, the selected one filled white, like Browse's own pill rows
                androidx.compose.foundation.lazy.LazyRow(
                    modifier = Modifier.zIndex(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
                ) {
                    tabs.forEachIndexed { index, tab ->
                        item {
                            val label = stringResource(tab.titleRes)
                            raito.presentation.drift.DriftPill(
                                text = if (tab.badgeNumber != null && tab.badgeNumber > 0) "$label  ${tab.badgeNumber}" else label,
                                selected = state.currentPage == index,
                                onClick = { scope.launch { state.animateScrollToPage(index) } },
                            )
                        }
                    }
                }
                // RK <--
            } else
            // RK --> DropSauce kind rail: tabs sit in a tonal rounded tray, primary-coloured when selected
            PrimaryTabRow(
                selectedTabIndex = state.currentPage,
                modifier = Modifier
                    .zIndex(1f)
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(12.dp)),
                containerColor = androidx.compose.ui.graphics.Color.Transparent, // RK: no grey tray
                divider = {},
            ) {
                // RK <--
                tabs.forEachIndexed { index, tab ->
                    Tab(
                        selected = state.currentPage == index,
                        onClick = { scope.launch { state.animateScrollToPage(index) } },
                        text = { TabText(text = stringResource(tab.titleRes), badgeCount = tab.badgeNumber) },
                        selectedContentColor = MaterialTheme.colorScheme.primary, // RK
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant, // RK
                    )
                }
            }

            HorizontalPager(
                modifier = Modifier.fillMaxSize(),
                state = state,
                verticalAlignment = Alignment.Top,
            ) { page ->
                tabs[page].content(
                    PaddingValues(bottom = contentPadding.calculateBottomPadding()),
                    snackbarHostState,
                )
            }
        }
    }
}

data class TabContent(
    val titleRes: StringResource,
    val badgeNumber: Int? = null,
    val searchEnabled: Boolean = false,
    val actions: List<AppBar.AppBarAction> = listOf(),
    // RK: non-null replaces the shared toolbar while this tab is showing, for a tab that has a
    //     selection mode of its own. A slot rather than the state, so the host stays generic.
    val actionModeToolbar: (@Composable () -> Unit)? = null,
    val content: @Composable (contentPadding: PaddingValues, snackbarHostState: SnackbarHostState) -> Unit,
)
