package raito.presentation.drift

import tachiyomi.presentation.core.theme.themeDecor
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.layout.statusBars

import androidx.compose.foundation.layout.asPaddingValues

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import raito.domain.entry.signedKey
import raito.presentation.theme.LocalDriftTuning
import raito.presentation.theme.driftShape
import tachiyomi.domain.manga.model.MangaCover
import kotlin.math.sin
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.VerticalPager
import raito.presentation.components.LibraryUpdatePullRefresh
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import mihon.app.di.appGraph
import tachiyomi.presentation.core.util.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import eu.kanade.tachiyomi.ui.library.LibraryItem
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.FilterList
import raito.domain.entry.EntryId
import raito.domain.library.ContentType
import raito.domain.library.labelRes
import raito.presentation.library.CoverBadgeRow
import raito.presentation.library.LibraryBucket
import raito.presentation.library.LibraryCoverEndBadges
import raito.presentation.library.LibraryCoverStartBadges
import raito.presentation.library.libraryCoverModel
import raito.presentation.library.visualLabel
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The Drift library: one title per screen, top to bottom. Each is a full-bleed scene built from its
 * own cover (a blurred, slowly drifting glow, a ghost glyph, a tilted poster), so the library reads
 * as a stack of posters rather than a grid. Selection, long-press, categories and the settings sheet
 * all still work: they come from the same library engine, passed in.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DriftLibraryContent(
    buckets: List<LibraryBucket>,
    getItems: (LibraryBucket) -> List<LibraryItem>,
    selection: Set<EntryId>,
    contentType: ContentType,
    onContentType: (ContentType) -> Unit,
    onOpenSettings: () -> Unit,
    onClick: (LibraryBucket, LibraryItem) -> Unit,
    onLongClick: (LibraryBucket, LibraryItem) -> Unit,
    onContinue: ((LibraryItem) -> Unit)?,
    updating: Boolean,
    onRefresh: suspend () -> Boolean,
    incognito: Boolean,
    onToggleIncognito: () -> Unit,
    onCategories: () -> Unit,
    onDisplay: () -> Unit,
    onDownloadQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    // RK: the Settings switch that hides novels app-wide; with it off Drift shows no manga/novels filter either
    val libraryContext = androidx.compose.ui.platform.LocalContext.current
    val novelsEnabled by remember { libraryContext.appGraph.raitoSourcePreferences.novelsEnabled }.collectAsState()
    // RK: Drift's own display mode and the overlay switches it honours, read live so the settings sheet applies at once
    val layout by remember { libraryContext.appGraph.uiPreferences.driftLibraryLayout }.collectAsState()
    val showCountsOnPills by remember { libraryContext.appGraph.libraryPreferences.categoryNumberOfItems }.collectAsState()
    // RK: the same columns setting as the Material grid, per orientation; 0 is Auto
    val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
        android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val columnsPref = remember(isLandscape) {
        libraryContext.appGraph.libraryPreferences.let { if (isLandscape) it.landscapeColumns else it.portraitColumns }
    }
    val columnSetting by columnsPref.collectAsState()
    var bucketIndex by rememberSaveable { mutableIntStateOf(0) }
    val index = bucketIndex.coerceIn(0, (buckets.size - 1).coerceAtLeast(0))
    if (buckets.isEmpty()) return
    val bucket = buckets[index]
    val items = getItems(bucket)
    // The title whose details sheet is open: the poster lifts away and the sheet rises under it, as in the demo.
    var detailsKey by remember { mutableStateOf<String?>(null) }
    val detailsItem = detailsKey?.let { k -> items.firstOrNull { it.entryId.toString() == k } }
    // The floating bars hide while the sheet is open, and come back when it closes or the screen leaves.
    val sheetOpen = detailsItem != null
    LaunchedEffect(sheetOpen) { eu.kanade.tachiyomi.ui.home.HomeScreen.showBottomNav(!sheetOpen) }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch { eu.kanade.tachiyomi.ui.home.HomeScreen.showBottomNav(true) } }
    }
    // A title the search asked for: move to the category that holds it; the pager below scrolls and opens it.
    val request by DriftDetailsRequest.title.collectAsState()
    LaunchedEffect(request, buckets) {
        val wanted = request ?: return@LaunchedEffect
        val at = buckets.indexOfFirst { b -> getItems(b).any { it.libraryManga.manga.title == wanted } }
        if (at >= 0) bucketIndex = at
    }

    Box(modifier.fillMaxSize()) {
        if (layout == eu.kanade.domain.ui.model.DriftLibraryLayout.GRID) {
            androidx.compose.runtime.key(bucket.key, contentType) {
                LibraryUpdatePullRefresh(
                    updating = updating,
                    enabled = selection.isEmpty(),
                    onRefresh = onRefresh,
                    indicatorPadding = PaddingValues(top = 120.dp),
                ) {
                    DriftLibraryGrid(
                        items = items,
                        selection = selection,
                        columns = if (columnSetting > 0) columnSetting else if (isLandscape) 4 else 2,
                        onClick = { onClick(bucket, it) },
                        onLongClick = { onLongClick(bucket, it) },
                    )
                }
            }
        } else {
        // One pager per category, so each keeps its own place when you switch.
        androidx.compose.runtime.key(bucket.key, contentType) {
            val pagerState = rememberPagerState(initialPage = 0) { items.size }
            val phase = rememberDriftPhase()
            LaunchedEffect(request, items) {
                val wanted = request ?: return@LaunchedEffect
                val at = items.indexOfFirst { it.libraryManga.manga.title == wanted }
                if (at >= 0) {
                    pagerState.scrollToPage(at)
                    detailsKey = items[at].entryId.toString()
                    DriftDetailsRequest.title.value = null
                }
            }
            // Pull down on the first title to update the library, as the grid does; the spinner clears the top bar.
            LibraryUpdatePullRefresh(
                updating = updating,
                enabled = selection.isEmpty(),
                onRefresh = onRefresh,
                indicatorPadding = PaddingValues(top = 120.dp),
            ) {
            VerticalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
                key = { items[it].entryId.toString() },
            ) { page ->
                val item = items[page]
                val offset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                DriftScene(
                    item = item,
                    page = page,
                    offset = offset,
                    phase = phase,
                    selected = item.entryId in selection,
                    lifted = detailsItem?.entryId == item.entryId,
                    onDetails = { detailsKey = item.entryId.toString() },
                    onClick = { onClick(bucket, item) },
                    onLongClick = { onLongClick(bucket, item) },
                    onContinue = onContinue?.let { go -> { go(item) } },
                )
            }
            }
            if (detailsItem == null) DriftPips(
                count = items.size,
                current = pagerState.currentPage,
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 10.dp),
            )
        }
        }

        DriftDetailsSheet(
            item = detailsItem,
            onClose = { detailsKey = null },
            onResume = { target -> if (onContinue != null) onContinue(target) else onClick(bucket, target) },
            onOpen = { target -> detailsKey = null; onClick(bucket, target) },
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        // Under the global bar: the library's own switches, kept reachable now that its toolbar is gone.
        LazyRow(
            modifier = Modifier.statusBarsPadding().padding(top = 70.dp),
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Box(
                    Modifier.size(36.dp).driftGlass(CircleShape).clickable(onClick = onOpenSettings),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(MaterialSymbols.Rounded.FilterList, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
            item { DriftPill(text = stringResource(MR.strings.action_update_library), selected = updating) { scope.launch { onRefresh() } } }
            if (novelsEnabled) {
                item {
                    DriftPill(text = stringResource(ContentType.MANGA.labelRes), selected = contentType == ContentType.MANGA) {
                        onContentType(if (contentType == ContentType.MANGA) ContentType.ALL else ContentType.MANGA)
                    }
                }
                item {
                    DriftPill(text = stringResource(ContentType.NOVELS.labelRes), selected = contentType == ContentType.NOVELS) {
                        onContentType(if (contentType == ContentType.NOVELS) ContentType.ALL else ContentType.NOVELS)
                    }
                }
            }
            item { DriftPill(text = stringResource(MR.strings.action_display), selected = false, onClick = onDisplay) }
            item { DriftPill(text = stringResource(MR.strings.categories), selected = false, onClick = onCategories) }
            item { DriftPill(text = stringResource(MR.strings.label_download_queue), selected = false, onClick = onDownloadQueue) }
            item { DriftPill(text = stringResource(MR.strings.pref_incognito_mode), selected = incognito, onClick = onToggleIncognito) }
            if (buckets.size > 1) {
                itemsIndexed(buckets, key = { _, b -> b.key }) { i, b ->
                    val label = if (showCountsOnPills) "${b.visualLabel} ${getItems(b).size}" else b.visualLabel
                    DriftPill(text = label, selected = i == index) { bucketIndex = i }
                }
            }
        }
    }
}

/**
 * Drift's grid layout: the same scene as the poster stack, one per cell, two to a row. Each cell keeps the cover's own
 * colours, the soft drifting glow, the outlined ghost glyph and the tilted glossy poster, with the title and progress below.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DriftLibraryGrid(
    items: List<LibraryItem>,
    selection: Set<EntryId>,
    columns: Int,
    onClick: (LibraryItem) -> Unit,
    onLongClick: (LibraryItem) -> Unit,
) {
    val top = androidx.compose.foundation.layout.WindowInsets.statusBars
        .asPaddingValues().calculateTopPadding() + 120.dp
    // RK: perf: the grid holds still. Every visible card animating its glow and tilting its shadowed poster 60 times
    // a second was the heaviest thing on the library; the single-poster pager keeps the moving glow.
    val phase = remember { androidx.compose.runtime.mutableFloatStateOf(0.5f) }
    androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(columns.coerceAtLeast(1)),
        // RK: the scheme's own ground, so the light Drift palettes are not painted dark
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = top, bottom = 120.dp),
        horizontalArrangement = Arrangement.spacedBy(if (columns > 3) 8.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (columns > 3) 8.dp else 12.dp),
    ) {
        itemsIndexed(items, key = { _, it -> it.entryId.toString() }) { index, item ->
            DriftGridCard(
                item = item,
                index = index,
                phase = phase,
                selected = item.entryId in selection,
                compact = columns >= 3,
                onClick = { onClick(item) },
                onLongClick = { onLongClick(item) },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DriftGridCard(
    item: LibraryItem,
    index: Int,
    phase: State<Float>,
    selected: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val cover = libraryCoverModel(item)
    val tuning = LocalDriftTuning.current
    val scheme = MaterialTheme.colorScheme
    val seed = remember(item.entryId) { MangaCover.vibrantCoverColorMap[item.entryId.signedKey()]?.let { Color(it) } }
    val c1 = seed ?: Color(0xFF6A4DFF)
    val c2 = remember(c1) { shiftHue(c1, 55f) }
    val ground = remember(c1) { lerp(c1, Color.Black, 0.82f) }
    val manga = item.libraryManga
    val title = manga.manga.title
    val cardShape = driftShape(28)
    val posterShape = driftShape(20)
    val glowContext = androidx.compose.ui.platform.LocalContext.current
    val glowRequest = remember(cover) {
        coil3.request.ImageRequest.Builder(glowContext).data(cover).size(64, 96).build()
    }

    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(0.6f)
            .clip(cardShape)
            .background(ground)
            .drawBehind {
                drawRect(Brush.radialGradient(listOf(c1, Color.Transparent), center = Offset(size.width * 0.85f, 0f), radius = size.width * 1.3f))
                drawRect(Brush.radialGradient(listOf(c2, Color.Transparent), center = Offset(0f, size.height), radius = size.width * 1.4f))
            }
            .then(if (selected) Modifier.border(4.dp, scheme.primary, cardShape) else Modifier.border(1.dp, Color.White.copy(alpha = 0.18f), cardShape))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        AsyncImage(
            model = glowRequest,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.7f
                    scaleY = 1.7f
                    translationX = (phase.value - 0.5f) * 40.dp.toPx()
                    translationY = (0.5f - phase.value) * 28.dp.toPx()
                    rotationZ = (phase.value - 0.5f) * 14f
                }
                .alpha(tuning.glow),
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x66000000), Color(0x33000000), Color(0xCC000000)))))
        Text(
            text = title.firstOrNull()?.uppercaseChar()?.toString().orEmpty(),
            style = TextStyle(
                fontSize = 190.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White.copy(alpha = 0.27f),
                drawStyle = Stroke(width = 3f),
            ),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.align(Alignment.TopStart).offset(x = (-12).dp, y = 8.dp),
        )
        Column(Modifier.fillMaxSize().padding(if (compact) 8.dp else 12.dp)) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                AsyncImage(
                    model = cover,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxHeight(0.96f)
                        .aspectRatio(3f / 4.2f)
                        .graphicsLayer {
                            rotationZ = if (index % 2 == 0) -4f else 3f
                            cameraDistance = 14f * density
                            rotationX = (phase.value - 0.5f) * 5f
                            rotationY = (0.5f - phase.value) * 6f
                        }
                        .shadow(16.dp, posterShape, ambientColor = Color.Black, spotColor = Color.Black)
                        .themeDecor("card") // RK
                        .clip(posterShape)
                        .drawWithContent {
                            drawContent()
                            drawRect(Brush.radialGradient(listOf(Color(0x55FFFFFF), Color.Transparent), center = Offset(size.width * 0.2f, 0f), radius = size.width * 0.9f))
                        }
                        .border(1.dp, Color.White.copy(alpha = 0.25f), posterShape),
                )
            }
            Text(
                text = title,
                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleMedium,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = if (compact) 6.dp else 10.dp),
            )
            if (!compact) {
                Text(
                    text = stringResource(MR.strings.drift_page_of, manga.readCount.toInt(), manga.totalChapters.toInt()),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        // RK: the same badges, in the same order, as the Material grid: downloads, unread, progress at the start;
        // language / local and source icons at the end. Each follows its own Display switch.
        CoverBadgeRow(
            modifier = Modifier.padding(6.dp).fillMaxWidth().align(Alignment.TopStart),
            badgesStart = { LibraryCoverStartBadges(item) },
            badgesEnd = { LibraryCoverEndBadges(item) },
        )
    }
}

@Composable
internal fun DriftPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = driftShape(18)
    val scheme = MaterialTheme.colorScheme
    // RK: the accent marks what is active, as everywhere else in Drift; a white pill vanished on the light palettes
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) scheme.onPrimary else Color.White,
        maxLines = 1,
        modifier = Modifier
            .then(if (selected) Modifier.clip(shape).background(scheme.primary) else Modifier.driftGlass(shape))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun DriftPips(count: Int, current: Int, modifier: Modifier = Modifier) {
    if (count < 2) return
    val first = (current - 3).coerceAtLeast(0)
    val last = (current + 3).coerceAtMost(count - 1)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        for (i in first..last) {
            Box(
                Modifier
                    .width(4.dp)
                    .height(if (i == current) 22.dp else 4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (i == current) 1f else 0.4f)),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DriftScene(
    item: LibraryItem,
    page: Int,
    offset: Float,
    phase: State<Float>,
    selected: Boolean,
    lifted: Boolean,
    onDetails: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onContinue: (() -> Unit)?,
) {
    val cover = libraryCoverModel(item)
    val tuning = LocalDriftTuning.current
    // The scene's own colours, found from the cover the way the demo gives each title three: a bright
    // one top right, its hue-shifted neighbour bottom left, and a deep one for the ground.
    val seed = remember(item.entryId) { MangaCover.vibrantCoverColorMap[item.entryId.signedKey()]?.let { Color(it) } }
    val c1 = seed ?: Color(0xFF6A4DFF)
    val c2 = remember(c1) { shiftHue(c1, 55f) }
    val ground = remember(c1) { lerp(c1, Color.Black, 0.82f) }
    val lift by animateFloatAsState(if (lifted) 1f else 0f, tween(550), label = "sceneLift")
    val manga = item.libraryManga
    val title = manga.manga.title
    val scheme = MaterialTheme.colorScheme
    val posterShape = driftShape(28)

    Box(
        Modifier
            .fillMaxSize()
            // The glow below is scaled and rotated past the page; without this clip the next page's glow bleeds over this one.
            .clipToBounds()
            .background(ground)
            .drawBehind {
                drawRect(Brush.radialGradient(listOf(c1, Color.Transparent), center = Offset(size.width * 0.85f, 0f), radius = size.width * 1.3f))
                drawRect(Brush.radialGradient(listOf(c2, Color.Transparent), center = Offset(0f, size.height), radius = size.width * 1.4f))
            },
    ) {
        // The glow: the cover itself, soft past recognition, drifting on a slow loop.
        // RK: perf: a 64x96 copy scaled up with smooth filtering is as soft as a 48dp blur but costs nothing; the
        // blur it replaces re-ran a render effect over a screen-and-a-half sized layer every frame, per visible scene.
        val glowContext = androidx.compose.ui.platform.LocalContext.current
        val glowRequest = remember(cover) {
            coil3.request.ImageRequest.Builder(glowContext).data(cover).size(64, 96).build()
        }
        AsyncImage(
            model = glowRequest,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = 1.7f
                    scaleY = 1.7f
                    translationX = (phase.value - 0.5f) * 90.dp.toPx()
                    translationY = (0.5f - phase.value) * 60.dp.toPx()
                    rotationZ = (phase.value - 0.5f) * 14f
                }
                .alpha(tuning.glow),
        )
        // Darkens where the blur is unavailable too, so white type always reads.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x66000000), Color(0x33000000), Color(0xCC000000)))))

        // The ghost glyph, outlined, sliding against the poster as you scroll.
        Text(
            text = title.firstOrNull()?.uppercaseChar()?.toString().orEmpty(),
            style = TextStyle(
                fontSize = 440.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White.copy(alpha = 0.27f),
                drawStyle = Stroke(width = 4f),
            ),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .align(Alignment.TopStart)
                .offset(x = (-30).dp, y = 70.dp)
                .graphicsLayer {
                    translationX = offset * -120.dp.toPx()
                    translationY = offset * 50.dp.toPx()
                    rotationZ = offset * 8f
                },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // With the sheet open the whole stack slides up and shrinks, leaving the poster above it.
                    translationY = -0.34f * size.height * lift
                    scaleX = 1f - 0.2f * lift
                    scaleY = 1f - 0.2f * lift
                }
                .navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 100.dp, top = 120.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                AsyncImage(
                    model = cover,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxHeight(0.92f)
                        .aspectRatio(3f / 4.2f)
                        .graphicsLayer {
                            translationY = offset * 60.dp.toPx()
                            rotationZ = if (page % 2 == 0) -5f else 4f
                            cameraDistance = 14f * density
                            rotationX = (phase.value - 0.5f) * 6f
                            rotationY = (0.5f - phase.value) * 8f
                        }
                        .shadow(30.dp, posterShape, ambientColor = Color.Black, spotColor = Color.Black)
                        .themeDecor("card") // RK
                        .clip(posterShape)
                        .drawWithContent {
                            drawContent()
                            // The poster's gloss: a soft white wash from the top left corner.
                            drawRect(Brush.radialGradient(listOf(Color(0x55FFFFFF), Color.Transparent), center = Offset(size.width * 0.2f, 0f), radius = size.width * 0.9f))
                        }
                        .then(if (selected) Modifier.border(4.dp, scheme.primary, posterShape) else Modifier.border(1.dp, Color.White.copy(alpha = 0.25f), posterShape))
                        .combinedClickable(onClick = onClick, onLongClick = onLongClick),
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.displayMedium,
                color = Color.White,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 18.dp),
            )
            Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(MR.strings.drift_page_of, manga.readCount.toInt(), manga.totalChapters.toInt()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.9f),
                )
            }
            // RK: the Material grid's badges, each behind its own Display switch (unread, downloads, progress, language, source)
            CoverBadgeRow(
                modifier = Modifier.padding(top = 10.dp).fillMaxWidth(),
                badgesStart = { LibraryCoverStartBadges(item) },
                badgesEnd = { LibraryCoverEndBadges(item) },
                spread = false,
            )
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // RK: the "Show continue reading button" switch, and nothing to resume when everything is read, as in the grid
                if (onContinue != null && item.unreadCount > 0) {
                    Text(
                        text = stringResource(MR.strings.action_resume),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp),
                        color = Color(0xFF16151A),
                        modifier = Modifier
                            .clip(driftShape(30))
                            .background(Color.White)
                            .clickable(onClick = onContinue)
                            .padding(horizontal = 26.dp, vertical = 14.dp),
                    )
                }
                Text(
                    text = stringResource(MR.strings.drift_details),
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp),
                    color = Color.White,
                    modifier = Modifier
                        .clip(driftShape(30))
                        .background(Color.White.copy(alpha = 0.16f))
                        .clickable(onClick = onDetails)
                        .padding(horizontal = 22.dp, vertical = 14.dp),
                )
            }
        }
    }
}

private fun shiftHue(c: Color, degrees: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(c.toArgb(), hsv)
    hsv[0] = (hsv[0] + degrees) % 360f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/**
 * The details sheet from the demo: it rises over the lower two thirds while the poster lifts away, and
 * holds the title, its genres, a ribbon of read against unread chapters, the synopsis and the two ways
 * on. Tapping the scrim or going back closes it.
 */
@Composable
private fun DriftDetailsSheet(
    item: LibraryItem?,
    onClose: () -> Unit,
    onResume: (LibraryItem) -> Unit,
    onOpen: (LibraryItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.activity.compose.BackHandler(enabled = item != null, onBack = onClose)
    // Keep the last title while the sheet slides out, so it does not go blank mid-motion.
    var shown by remember { mutableStateOf<LibraryItem?>(null) }
    if (item != null) shown = item
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize()) {
        AnimatedVisibility(visible = item != null, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, onClick = onClose))
        }
        AnimatedVisibility(
            visible = item != null,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(550)) { it },
            exit = slideOutVertically(tween(400)) { it },
        ) {
            val current = shown ?: return@AnimatedVisibility
            val manga = current.libraryManga
            val top = driftShape(34)
            val context = androidx.compose.ui.platform.LocalContext.current
            val chapters by produceState(emptyList<DriftChapter>(), current.entryId) {
                value = runCatching { loadDriftChapters(context, current.entryId) }.getOrDefault(emptyList())
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.66f)
                    .clip(top.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize))
                    .background(scheme.surface)
                    .clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) {},
            ) {
                Box(Modifier.fillMaxWidth().height(30.dp).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                    Box(Modifier.width(42.dp).height(5.dp).clip(CircleShape).background(scheme.outlineVariant))
                }
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
                ) {
                    Text(manga.manga.title, style = MaterialTheme.typography.headlineMedium, color = scheme.onSurface)
                    val genres = manga.manga.genre.orEmpty().filter { it.isNotBlank() }.take(4)
                    if (genres.isNotEmpty()) {
                        Row(Modifier.padding(top = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            genres.forEach { g ->
                                Text(
                                    g,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .border(1.5.dp, scheme.outlineVariant, RoundedCornerShape(20.dp))
                                        .padding(horizontal = 12.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                    DriftRibbon(read = manga.readCount.toInt(), total = manga.totalChapters.toInt(), modifier = Modifier.padding(top = 18.dp, bottom = 6.dp))
                    Text(
                        stringResource(MR.strings.drift_page_of, manga.readCount.toInt(), manga.totalChapters.toInt()),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                    manga.manga.description?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 8, overflow = TextOverflow.Ellipsis)
                    }
                    Column(Modifier.padding(top = 14.dp)) {
                        chapters.forEach { ch -> DriftChapterRow(ch) { context.startActivity(ch.intent(context)) } }
                    }
                }
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(MR.strings.action_resume),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp),
                        color = scheme.onPrimary,
                        modifier = Modifier.clip(driftShape(30)).background(scheme.primary).clickable { onResume(current) }.padding(horizontal = 26.dp, vertical = 14.dp),
                    )
                    Text(
                        text = stringResource(MR.strings.drift_open_details),
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp),
                        color = scheme.onSurface,
                        modifier = Modifier.clip(driftShape(30)).border(1.5.dp, scheme.outlineVariant, driftShape(30)).clickable { onOpen(current) }.padding(horizontal = 22.dp, vertical = 14.dp),
                    )
                }
            }
        }
    }
}

/** Up to 44 bars, one per chapter: the accent for what is unread, the ink for what is read, heights on a gentle wave. */
@Composable
private fun DriftRibbon(read: Int, total: Int, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val ink = MaterialTheme.colorScheme.onSurface
    val count = total.coerceIn(1, 44)
    Canvas(modifier.fillMaxWidth().height(46.dp)) {
        val gap = 2.dp.toPx()
        val w = (size.width - gap * (count - 1)) / count
        for (k in 0 until count) {
            val h = size.height * (30f + (sin(k * 1.7f) + 1f) * 35f) / 100f
            val isRead = total > 0 && k.toFloat() / count < read.toFloat() / total
            drawRoundRect(
                color = if (isRead) ink.copy(alpha = 0.85f) else accent,
                topLeft = Offset(k * (w + gap), size.height - h),
                size = Size(w, h),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
        }
    }
}

/**
 * A chapter in the sheet: its number big and light on the left, the name and where it stands in the
 * middle, and a label on the right. Read chapters fade; the one to resume carries the accent and a line
 * under it.
 */
@Composable
private fun DriftChapterRow(chapter: DriftChapter, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val fade = if (chapter.read) 0.4f else 1f
    Box(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(scheme.outlineVariant))
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = chapter.number,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = if (chapter.resume) FontWeight.Bold else FontWeight.Light),
                color = (if (chapter.resume) scheme.primary else scheme.onSurfaceVariant).copy(alpha = fade),
                maxLines = 1,
                modifier = Modifier.width(46.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = chapter.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface.copy(alpha = fade),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        chapter.read -> stringResource(MR.strings.drift_chapter_read)
                        chapter.page != null -> stringResource(MR.strings.drift_chapter_page, chapter.page.first, chapter.page.second)
                        chapter.resume -> stringResource(MR.strings.drift_chapter_up_next)
                        else -> stringResource(MR.strings.drift_chapter_new)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            if (!chapter.read) {
                Text(
                    text = stringResource(if (chapter.resume) MR.strings.action_resume else MR.strings.drift_chapter_new),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.primary,
                )
            }
        }
        if (chapter.resume) {
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(0.57f).height(2.dp).background(scheme.primary))
        }
    }
}
