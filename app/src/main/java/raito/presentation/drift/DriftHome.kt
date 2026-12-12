package raito.presentation.drift

import androidx.compose.runtime.collectAsState
import raito.theme.RemoteThemeStore
import tachiyomi.presentation.core.theme.themeDecor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import cafe.adriel.voyager.navigator.tab.TabNavigator
import eu.kanade.presentation.util.Tab
import kotlinx.coroutines.launch
import mihon.app.di.appGraph
import raito.presentation.theme.DriftTuning
import raito.presentation.theme.LocalDriftTuning
import raito.presentation.theme.driftShape
import tachiyomi.presentation.core.util.collectAsState
import kotlin.math.absoluteValue
import raito.presentation.browse.globalsearch.EntryGlobalSearchScreen
import raito.presentation.more.rememberOpenSettings
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.LocalFloatingBarOverlap
import tachiyomi.presentation.core.i18n.stringResource

/** What the island and the search overlay sit above the content as: the island plus its gap, so lists clear it. */
private val IslandClearance = 84.dp

/**
 * The Drift shell. The three screens are pages of one horizontal pager, so a swipe moves between them,
 * and the navigation bar is gone: a glass search pill and a settings button across the top, and a
 * floating island at the bottom that resumes reading and shows which screen you are on. The screens
 * keep their own state and dialogs; Drift changes how they are laid out, not what they can do.
 */
@Composable
fun DriftHome(
    tabs: List<Tab>,
    tabNavigator: TabNavigator,
    barVisible: Boolean,
    navScrollConnection: NestedScrollConnection,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val openSettings = rememberOpenSettings()
    val navigator = LocalNavigator.currentOrThrow
    var query by rememberSaveable { mutableStateOf("") }

    val currentIndex = tabs.indexOfFirst { it::class == tabNavigator.current::class }.coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = currentIndex) { tabs.size }
    // A dot, a launcher shortcut or the back press moves the tab navigator; the pager follows it...
    LaunchedEffect(currentIndex) {
        if (pagerState.currentPage != currentIndex) pagerState.animateScrollToPage(currentIndex)
    }
    // ...and a swipe that settles on another page moves the navigator, which is what every other part
    // of the app (badges, reselect, the back handler) reads.
    LaunchedEffect(pagerState, tabs) {
        snapshotFlow { pagerState.settledPage }.collect { page ->
            tabs.getOrNull(page)?.let { if (tabNavigator.current::class != it::class) tabNavigator.current = it }
        }
    }

    // The bar searches the screen it is on: publish the query for History and Browse, hand it to the library,
    // and start clean on every screen change.
    val currentName = tabs.getOrNull(currentIndex)?.let { it::class.simpleName }.orEmpty()
    LaunchedEffect(currentName) {
        query = ""
        DriftScreenSearch.target.value = currentName
    }
    LaunchedEffect(query, currentName) {
        DriftScreenSearch.query.value = query
        if (currentName == "LibraryTab") eu.kanade.tachiyomi.ui.library.LibraryTab.searchInline(query)
    }

    val resume by rememberDriftResume()
    val uiPreferences = remember { context.appGraph.uiPreferences }
    val roundness by remember { uiPreferences.driftRoundness }.collectAsState()
    val grain by remember { uiPreferences.driftGrain }.collectAsState()
    val glow by remember { uiPreferences.driftGlow }.collectAsState()
    val swipeTabs by remember { uiPreferences.driftSwipeTabs }.collectAsState()
    val tuning = remember(roundness, grain, glow) { DriftTuning(roundness / 100f, grain / 100f, glow / 100f) }

    val side = remember { DriftSideController(scope) { animationsDisabled(context.contentResolver) } }
    CompositionLocalProvider(LocalDriftTuning provides tuning, LocalDriftSide provides side) {
    Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // RK: perf: the pages used to be recorded into a layer every frame for a frosted-glass blur that
        // driftGlass no longer draws, which re-recorded the whole screen on every frame for nothing.
        CompositionLocalProvider(LocalFloatingBarOverlap provides if (barVisible) IslandClearance else 0.dp) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                // Selection owns the screen: no swiping away from a half-made selection.
                userScrollEnabled = swipeTabs && barVisible,
                key = { tabs[it].key },
            ) { page ->
                val tab = tabs[page]
                // The demo's screens fade as they slide: a page loses opacity the further it is from centre.
                val away = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = 1f - away * 0.7f }
                        .nestedScroll(navScrollConnection),
                ) {
                    CompositionLocalProvider(LocalDriftOverflowKey provides tab::class.simpleName) {
                        tabNavigator.saveableState(key = "driftPage", tab) { tab.Content() }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = barVisible,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
        ) {
            DriftTopBar(
                hint = stringResource(MR.strings.drift_search_hint),
                query = query,
                onQueryChange = { query = it },
                onGlobalSearch = { navigator.push(EntryGlobalSearchScreen(query.trim())) },
                onSettings = openSettings,
                overflow = DriftOverflow.actionsFor(tabs.getOrNull(currentIndex)?.let { it::class.simpleName }),
                modifier = Modifier.statusBarsPadding().padding(top = 10.dp),
            )
        }

        AnimatedVisibility(
            visible = barVisible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            DriftIsland(
                resume = resume,
                current = currentIndex,
                labels = tabs.map { it::class.simpleName.orEmpty() },
                icons = tabs.map { it.options.icon }, // RK: each screen's own icon
                onSelect = { i ->
                    haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                    tabs.getOrNull(i)?.let { tabNavigator.current = it }
                },
                onContinue = { resume?.let { context.startActivity(it.intent(context)) } },
                modifier = Modifier.navigationBarsPadding().padding(bottom = 14.dp),
            )
        }

        // RK: the film grain is drawn once for the whole app (MainActivity), so every Drift screen has it

        // Browse's Suggestions and Extensions: screens of their own over the bars and the island.
        DriftSidePageHost(side)
    }
    }
}

/** The island: resume on the left, one icon per screen on the right, an accent rim around both. */
@Composable
private fun DriftIsland(
    resume: DriftResume?,
    current: Int,
    labels: List<String>,
    icons: List<androidx.compose.ui.graphics.painter.Painter?>,
    onSelect: (Int) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val remote by RemoteThemeStore.active.collectAsState() // RK: the live theme's navBar settings
    val spec = remote?.navBar
    val shape = spec?.radius?.let { RoundedCornerShape(it) } ?: driftShape(30)
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier
            .width((158 + 46 * labels.size).dp)
            .height(maxOf(60, spec?.height ?: 60).dp)
            .themeDecor("navBar")
            .driftGlass(shape)
            .then(spec?.container?.let { Modifier.background(it, shape) } ?: Modifier)
            .then(
                (spec?.borderWidth ?: 1.5f).takeIf { it > 0f }
                    ?.let { Modifier.border(it.dp, spec?.border ?: primary.copy(alpha = 0.6f), shape) } ?: Modifier,
            )
            .padding(start = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clip(RoundedCornerShape(24.dp))
                .clickable(enabled = resume != null, onClick = onContinue),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProgressRing(progress = resume?.progress ?: 0f, letter = resume?.title?.firstOrNull()?.uppercaseChar()?.toString().orEmpty())
            Column(Modifier.padding(start = 10.dp)) {
                Text(
                    text = stringResource(MR.strings.drift_continue_reading),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.65f),
                    maxLines = 1,
                )
                Text(
                    text = resume?.title.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        DriftScreenIcons(icons = icons, current = current, onSelect = onSelect, labels = labels)
    }
}

@Composable
private fun ProgressRing(progress: Float, letter: String) {
    val primary = MaterialTheme.colorScheme.primary
    Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 4.dp.toPx()
            val inset = stroke / 2
            val arc = Size(size.width - stroke, size.height - stroke)
            drawArc(Color.White.copy(alpha = 0.16f), 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
            drawArc(primary, -90f, 360f * progress.coerceIn(0f, 1f), false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Box(Modifier.size(32.dp).clip(CircleShape).background(Color(0xFF18171D)), contentAlignment = Alignment.Center) {
            Text(letter, style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
    }
}
