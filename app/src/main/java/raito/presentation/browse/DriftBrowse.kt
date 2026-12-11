package raito.presentation.browse

import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import raito.presentation.theme.LocalDriftSurface

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlinx.coroutines.CoroutineStart
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.zIndex
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import eu.kanade.presentation.browse.components.SourceIcon
import raito.domain.source.SourceKey
import raito.novel.source.NovelSource
import raito.presentation.browse.components.NovelSourceIcon
import tachiyomi.domain.source.model.Source
import tachiyomi.source.local.isLocal
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Badge
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.components.TabContent
import mihon.icons.materialsymbols.rounded.MoreVert
import mihon.icons.materialsymbols.roundedfilled.Extension
import mihon.icons.materialsymbols.roundedfilled.ViewModule
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Add
import mihon.icons.materialsymbols.rounded.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import mihon.icons.materialsymbols.automirroredrounded.ArrowBack
import raito.presentation.drift.DriftRailWidth
import raito.presentation.drift.LocalDriftSide
import raito.presentation.drift.SIDE_SUGGESTIONS
import raito.presentation.drift.SIDE_EXTENSIONS
import raito.presentation.drift.driftSideSwipe
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import coil3.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import raito.domain.library.ContentType
import raito.domain.library.labelRes
import raito.domain.recommendation.RelatedMangaCandidate
import raito.domain.source.SourcesSortOrder
import raito.domain.suggestions.SuggestionsState
import raito.presentation.browse.source.BrowseSourceRow
import raito.presentation.drift.DriftPill
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.absoluteValue

/** One card of the live feed: a title, a cover, and the details screen a tap opens. */
class DriftFeedItem(
    val key: String,
    val title: String,
    val cover: Any?,
    val screen: () -> Screen,
    /** Whether the title is in the library now, asked when the card is drawn. */
    val isInLibrary: suspend () -> Boolean,
    /** The add flow's next step: done, a question the screen cannot ask here, or a failure. */
    val addToLibrary: suspend () -> AddStep<*>,
)

private val DriftBrowseBase = Color(0xFF0F0E16)

private fun sourceColors(name: String): Pair<Color, Color> {
    val hue = (name.hashCode().absoluteValue % 360).toFloat()
    return Color.hsv(hue, 0.62f, 0.95f) to Color.hsv((hue + 45f) % 360f, 0.78f, 0.6f)
}

/**
 * Drift's Browse: every source as a grid of tiles, three per row (tap opens it, long-press shows its
 * options). Suggestions live in their own rail page ([DriftSuggestionsPage]). The extensions, download queue
 * and source filter stay one tap away as pills at the top.
 */
@Composable
fun DriftBrowseContent(
    rows: List<BrowseSourceRow>,
    kind: ContentType,
    novelsEnabled: Boolean,
    onKind: (ContentType) -> Unit,
    updates: Int,
    onOpenSource: (BrowseSourceRow, Boolean) -> Unit,
    onSourceOptions: (BrowseSourceRow) -> Unit,
    onManage: () -> Unit,
    onDownloadQueue: () -> Unit,
    onFilter: () -> Unit,
    modifier: Modifier = Modifier,
    // RK: the same Explore settings the Material Browse honours: sort order, recent sources and grid columns
    sortOrder: SourcesSortOrder = SourcesSortOrder.ALPHABETIC,
    recentSources: List<String> = emptyList(),
    columns: Int = 3,
) {
    val perRow = columns.coerceIn(2, 5)
    // RK: the Local source is a source like any other (the Material grid lists it), so it is not left out here
    val sources = remember(rows, kind, sortOrder, recentSources) {
        rows.filter { it.key.contentType == kind && !it.isUsedLast }.let { unsorted ->
            when (sortOrder) {
                SourcesSortOrder.ALPHABETIC -> unsorted.sortedBy { it.name.lowercase() }
                SourcesSortOrder.LAST_USED -> unsorted.sortedBy {
                    recentSources.indexOf(it.key.serialize()).let { i -> if (i < 0) Int.MAX_VALUE else i }
                }
            }
        }
    }
    Box(modifier.fillMaxSize().driftBackdrop()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 0.dp, bottom = 120.dp),
        ) {
            item {
                Column(Modifier.statusBarsPadding().padding(top = 70.dp)) {
                    Text(
                        text = stringResource(MR.strings.browse),
                        style = MaterialTheme.typography.displayLarge,
                        color = Color.White,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 14.dp),
                    )
                    LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (novelsEnabled) {
                            item { DriftPill(stringResource(ContentType.MANGA.labelRes), kind == ContentType.MANGA) { onKind(ContentType.MANGA) } }
                            item { DriftPill(stringResource(ContentType.NOVELS.labelRes), kind == ContentType.NOVELS) { onKind(ContentType.NOVELS) } }
                        }
                        item { DriftPill(stringResource(MR.strings.label_download_queue), false, onDownloadQueue) }
                        item { DriftPill(stringResource(MR.strings.action_filter), false, onFilter) }
                    }
                }
            }
            itemsIndexed(sources.chunked(perRow), key = { _, chunk -> chunk.first().key.toString() }) { _, chunk ->
                Row(
                    Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (perRow > 3) 8.dp else 12.dp),
                ) {
                    chunk.forEach { row ->
                        SourceTile(
                            row,
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenSource(row, false) },
                            onLongClick = { onSourceOptions(row) },
                        )
                    }
                    repeat(perRow - chunk.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

internal fun Modifier.driftBackdrop(): Modifier {
    val (c1, c2) = Color(0xFF4F7BFF) to Color(0xFF9B3DFF)
    return this
        .background(DriftBrowseBase)
        .background(Brush.radialGradient(listOf(c1.copy(alpha = 0.45f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(900f, 0f), radius = 1100f))
        .background(Brush.radialGradient(listOf(c2.copy(alpha = 0.4f), Color.Transparent), center = androidx.compose.ui.geometry.Offset(0f, 2200f), radius = 1400f))
}

/** The suggestions feed (genre chips and a staggered two-column grid), shown in its own page from the rail. */
@Composable
fun DriftSuggestionsPage(
    suggestions: SuggestionsState,
    onSuggestion: (RelatedMangaCandidate) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var genre by rememberSaveable { mutableStateOf<String?>(null) }
    val genres = remember(suggestions.items) {
        suggestions.items
            .flatMap { it.manga.genre.orEmpty().split(",").map(String::trim).filter(String::isNotEmpty) }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(6).map { it.key }
    }
    val feed = remember(suggestions.items, genre) {
        suggestions.items.filter { c -> genre == null || c.manga.genre.orEmpty().split(",").map(String::trim).contains(genre) }
    }
    Box(modifier.fillMaxSize().driftBackdrop()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 120.dp)) {
            item {
                Row(
                    Modifier.statusBarsPadding().padding(start = 24.dp, end = 12.dp, top = 22.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DriftBackButton(onBack)
                    Text(
                        text = stringResource(MR.strings.drift_popular_on),
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (suggestions.loading) "…" else "${feed.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.clickable(onClick = onRefresh).padding(12.dp),
                    )
                }
            }
            if (genres.isNotEmpty()) {
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { DriftPill(stringResource(MR.strings.all), genre == null) { genre = null } }
                        itemsIndexed(genres) { _, g -> DriftPill(g, genre == g) { genre = if (genre == g) null else g } }
                    }
                }
            }
            item {
                StaggeredFeed(feed.size) { i, ratio ->
                    val cand = feed[i]
                    FeedCard(cand.manga.title, cand.coverData(), ratio, onClick = { onSuggestion(cand) })
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun SourceTile(row: BrowseSourceRow, modifier: Modifier, onClick: () -> Unit, onLongClick: () -> Unit) {
    val (a, b) = remember(row.name) { sourceColors(row.name) }
    val shape = raito.presentation.theme.driftShape(24)
    Column(
        modifier = modifier
            .aspectRatio(0.85f)
            .clip(shape)
            .background(Brush.linearGradient(listOf(a, b)))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.92f)),
            contentAlignment = Alignment.Center,
        ) {
            when (row.key) {
                is SourceKey.Manga -> SourceIcon(source = row.source as Source, modifier = Modifier.size(34.dp))
                is SourceKey.Novel -> NovelSourceIcon(iconUrl = (row.source as NovelSource).iconUrl, size = 34.dp)
            }
        }
        Column {
            Text(row.name, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(row.lang.uppercase(), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
        }
    }
}

/** Two staggered columns: every other title is taller, so the feed does not read as a grid. */
@Composable
private fun StaggeredFeed(count: Int, card: @Composable (index: Int, ratio: Float) -> Unit) {
    Row(Modifier.padding(horizontal = 24.dp, vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(0, 1).forEach { col ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                for (i in 0 until count) {
                    if (i % 2 == col) card(i, if ((i / 2) % 3 == 1) 3f / 5f else if ((i / 2) % 3 == 2) 1f / 1.15f else 3f / 4.1f)
                }
            }
        }
    }
}

@Composable
private fun FeedCard(title: String, cover: Any?, ratio: Float, onClick: () -> Unit, overlay: @Composable BoxScope.() -> Unit = {}) {
    val shape = raito.presentation.theme.driftShape(22)
    Column(Modifier.clickable(onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(ratio)
                .shadow(18.dp, shape, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(shape)
                .border(1.dp, Color.White.copy(alpha = 0.22f), shape),
        ) {
            AsyncImage(
                model = cover,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            overlay()
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, top = 8.dp),
        )
    }
}

/**
 * Drift's Browse shell: the sources grid with a tall glass pill on the right edge holding the Suggestions and
 * Extensions icons. Those two are screens of their own, drawn by the Drift home over the whole app
 * ([raito.presentation.drift.DriftSidePageHost]); this shell feeds them their content and starts the gestures.
 *
 * Tapping an icon grows its screen out of the icon; tapping back, swiping right or Android back shrinks it into the
 * icon again. Holding an icon and dragging left grows the same pop by following the finger (full at 70% of the
 * screen width; let go past half of that to open, before that it collapses back into the icon).
 */
@Composable
fun DriftBrowseShell(
    updates: Int,
    suggestionsEnabled: Boolean,
    modifier: Modifier = Modifier,
    suggestionsPage: @Composable (onBack: () -> Unit) -> Unit,
    browsePage: @Composable () -> Unit,
) {
    val side = LocalDriftSide.current
    if (side == null) {
        Box(modifier.fillMaxSize().background(DriftBrowseBase)) { browsePage() }
        return
    }
    val density = LocalDensity.current
    var boxTop by remember { mutableFloatStateOf(0f) }

    SideEffect {
        side.suggestionsEnabled = suggestionsEnabled
        side.content = { page, onBack ->
            if (page == SIDE_SUGGESTIONS) suggestionsPage(onBack) else BrowseManageScreen(onBack).Content()
        }
    }
    LaunchedEffect(suggestionsEnabled) { if (!suggestionsEnabled) side.onSuggestionsDisabled() }
    DisposableEffect(side) {
        onDispose {
            side.content = null
            side.reset()
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .background(DriftBrowseBase)
            .onGloballyPositioned { boxTop = it.positionInRoot().y }
            .driftSideSwipe(side) { pos, width ->
                // A touch that starts on an icon pulls that icon's own screen out.
                if (pos.x < width - with(density) { DriftRailWidth.toPx() }) {
                    null
                } else {
                    (0..1)
                        .filter { it == SIDE_EXTENSIONS || suggestionsEnabled }
                        .minByOrNull { (side.buttonCenters[it] - boxTop - pos.y).absoluteValue }
                        ?.takeIf { (side.buttonCenters[it] - boxTop - pos.y).absoluteValue <= with(density) { 28.dp.toPx() } }
                }
            },
    ) {
        browsePage()
        DriftBrowseRail(
            updates = updates,
            suggestionsEnabled = suggestionsEnabled,
            onCenter = { index, y -> side.buttonCenters[index] = y },
            onSelect = { page -> side.go(page) },
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

/** One tall glass pill on the right edge holding the Suggestions and Extensions icons. */
@Composable
private fun DriftBrowseRail(
    updates: Int,
    suggestionsEnabled: Boolean,
    onCenter: (Int, Float) -> Unit,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(DriftRailWidth)
            .clip(RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp))
            .background(Color(0xCC18171D))
            .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp))
            .padding(vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (suggestionsEnabled) {
            RailItem(MaterialSymbols.RoundedFilled.ViewModule, stringResource(MR.strings.drift_popular_on), 0, { onCenter(0, it) }) { onSelect(0) }
        }
        RailItem(MaterialSymbols.RoundedFilled.Extension, stringResource(MR.strings.label_extensions), updates, { onCenter(1, it) }) { onSelect(1) }
    }
}

@Composable
private fun RailItem(
    icon: ImageVector,
    label: String,
    badge: Int,
    onCenter: (Float) -> Unit,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .onGloballyPositioned { onCenter(it.positionInRoot().y + it.size.height / 2f) }
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(24.dp))
        if (badge > 0) Badge(Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp))
    }
}

@Composable
private fun DriftBackButton(onBack: () -> Unit) {
    Icon(
        MaterialSymbols.AutoMirroredRounded.ArrowBack,
        contentDescription = null,
        tint = Color.White,
        modifier = Modifier.padding(end = 4.dp).size(44.dp).clip(CircleShape).clickable(onClick = onBack).padding(10.dp),
    )
}
