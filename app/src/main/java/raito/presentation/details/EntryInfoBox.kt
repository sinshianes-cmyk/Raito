package raito.presentation.details

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.presentation.manga.components.MangaCover
import eu.kanade.tachiyomi.util.system.copyToClipboard
import exh.debug.LocalCoverImagesHidden
import mihon.app.di.appGraph
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Person
import mihon.icons.materialsymbols.roundedfilled.Brush
import raito.data.coil.withCoverFallbacks
import raito.domain.author.authorNamesMatch
import raito.domain.author.splitAuthorNames
import raito.domain.novel.model.Novel
import raito.domain.novel.model.NovelCover
import raito.domain.novel.model.asNovelCover
import raito.presentation.author.LocalAuthorSearch
import raito.presentation.browse.components.MissingSourceIcon
import raito.presentation.components.entryStatusIcon
import raito.presentation.components.entryStatusRes
import raito.presentation.theme.Dimens
import tachiyomi.domain.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.clickableNoIndication
import tachiyomi.presentation.core.util.collectAsState
import tachiyomi.presentation.core.util.secondaryItemAlpha

/**
 * Content-agnostic header data for the shared [EntryInfoBox]. [coverModel] is a coil model (a `Manga`
 * or a [NovelCover]), so each content type feeds its own object. [coverFallbacks] are the other members'
 * models on a merged series' All view, empty otherwise; [cover] is what the header draws.
 */
data class EntryHeaderUi(
    val coverModel: Any,
    val title: String,
    val author: String?,
    val artist: String?,
    val status: Long,
    val sourceName: String,
    /** The viewed member's source; the download gate reads it too (EntryDetailsScreenState.Loaded). */
    val sourceState: EntrySourceState,
    /** The library query for the viewed source's entries; null where [sourceName] labels a merged group. */
    val sourceQuery: String?,
    val coverFallbacks: List<Any> = emptyList(),
) {
    val cover: Any = withCoverFallbacks(coverModel, coverFallbacks)
}

fun Manga.toEntryHeader(
    sourceName: String,
    sourceState: EntrySourceState,
    sourceQuery: String?,
    coverFallbacks: List<Manga>,
) = EntryHeaderUi(
    coverModel = this,
    title = title,
    author = author,
    artist = artist,
    status = status,
    sourceName = sourceName,
    sourceState = sourceState,
    sourceQuery = sourceQuery,
    coverFallbacks = coverFallbacks,
)

fun Novel.toEntryHeader(
    sourceName: String,
    sourceState: EntrySourceState,
    sourceQuery: String?,
    coverFallbacks: List<Novel>,
) = EntryHeaderUi(
    coverModel = asNovelCover(),
    title = title,
    author = author,
    artist = artist,
    status = status,
    sourceName = sourceName,
    sourceState = sourceState,
    sourceQuery = sourceQuery,
    coverFallbacks = coverFallbacks.map { it.asNovelCover() },
)

/**
 * Shared details header (blurred cover backdrop + cover + title / author / artist / status / source)
 * for manga and novels. Replaces MangaInfoBox + NovelInfoBox. Status codes match between the two
 * (see NovelStatusCode), so the status icon + label render from one switch. Tapping the title / author
 * / artist runs [onGlobalSearch] and tapping the source browses it; long-press offers library search,
 * global search and copy (Browse, library search and copy on the source).
 */
@Composable
fun EntryInfoBox(
    isTabletUi: Boolean,
    appBarPadding: Dp,
    header: EntryHeaderUi,
    onCoverClick: () -> Unit,
    onGlobalSearch: (query: String) -> Unit,
    librarySearch: (query: String) -> Unit,
    onBrowseSource: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        // DropSauce backdrop: the cover blown up and blurred, fading into the surface
        val surface = MaterialTheme.colorScheme.background
        // The backdrop is the cover image too, so hiding covers from the debug menu drops it.
        val context = LocalContext.current
        // previews and screenshot tests have no app graph, so they get the defaults
        val uiPreferences = remember { runCatching { context.appGraph.uiPreferences }.getOrNull() }
        val showBackdrop = uiPreferences?.detailsBackdrop?.collectAsState()?.value ?: true
        val blur = uiPreferences?.detailsBackdropBlur?.collectAsState()?.value ?: 2
        if (showBackdrop && !LocalCoverImagesHidden.current) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(header.cover)
                    // RK: perf: a small copy upscaled with smoothing stands in for a blur render effect,
                    // so the blur amount is how small the decoded copy is: none, light, default
                    .size(
                        when (blur) {
                            0 -> 400
                            1 -> 160
                            else -> 64
                        },
                        when (blur) {
                            0 -> 600
                            1 -> 240
                            else -> 96
                        },
                    )
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium,
                modifier = Modifier
                    .matchParentSize()
                    .drawWithContent {
                        drawContent()
                        // theme-surface wash: the backdrop takes the active theme's background, so
                        // light, dark and cover themes each read as their own
                        drawRect(
                            Brush.verticalGradient(
                                0f to surface.copy(alpha = 0.34f),
                                0.40f to surface.copy(alpha = 0.62f),
                                0.75f to surface.copy(alpha = 0.95f),
                                1f to surface,
                            ),
                        )
                    },
            )
        }

        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            val style = uiPreferences?.detailsStyle?.collectAsState()?.value
            if (!isTabletUi && style != eu.kanade.domain.ui.model.DetailsStyle.EXPRESSIVE) {
                EntryTitlesSmall(
                    appBarPadding = appBarPadding,
                    header = header,
                    onCoverClick = onCoverClick,
                    onGlobalSearch = onGlobalSearch,
                    librarySearch = librarySearch,
                    onBrowseSource = onBrowseSource,
                )
            } else {
                EntryTitlesLarge(
                    appBarPadding = appBarPadding,
                    header = header,
                    onCoverClick = onCoverClick,
                    onGlobalSearch = onGlobalSearch,
                    librarySearch = librarySearch,
                    onBrowseSource = onBrowseSource,
                )
            }
        }
    }
}

@Composable
private fun EntryTitlesLarge(
    appBarPadding: Dp,
    header: EntryHeaderUi,
    onCoverClick: () -> Unit,
    onGlobalSearch: (query: String) -> Unit,
    librarySearch: (query: String) -> Unit,
    onBrowseSource: (() -> Unit)?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = appBarPadding + 16.dp, end = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MangaCover.Book(
            modifier = Modifier
                .fillMaxWidth(0.65f)
                .entryCoverFrame(Dimens.coverShapeLarge()),
            data = header.cover,
            contentDescription = stringResource(MR.strings.manga_cover),
            shape = Dimens.coverShapeLarge(),
            onClick = onCoverClick,
        )
        Spacer(modifier = Modifier.height(16.dp))
        EntryContentInfo(
            header = header,
            onGlobalSearch = onGlobalSearch,
            librarySearch = librarySearch,
            onBrowseSource = onBrowseSource,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun EntryTitlesSmall(
    appBarPadding: Dp,
    header: EntryHeaderUi,
    onCoverClick: () -> Unit,
    onGlobalSearch: (query: String) -> Unit,
    librarySearch: (query: String) -> Unit,
    onBrowseSource: (() -> Unit)?,
) {
    // Hero: a framed cover beside the title block, with a hairline closing the header off from the
    // action row. Every colour, corner and type role is read from the active theme.
    val drift = raito.presentation.theme.LocalDrift.current // RK: Drift's own radii and a hairline ring instead of the glow
    val coverShape = if (drift) raito.presentation.theme.driftShape(28) else Dimens.CoverShapeXL
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, top = appBarPadding + 16.dp, end = 20.dp, bottom = 16.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            MangaCover.Book(
                modifier = Modifier
                    .width(128.dp)
                    .entryCoverFrame(coverShape),
                data = header.cover,
                contentDescription = stringResource(MR.strings.manga_cover),
                shape = coverShape,
                onClick = onCoverClick,
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(bottom = 2.dp),
                horizontalAlignment = Alignment.Start,
            ) {
                EntryContentInfo(
                    header = header,
                    onGlobalSearch = onGlobalSearch,
                    librarySearch = librarySearch,
                    onBrowseSource = onBrowseSource,
                    textAlign = TextAlign.Start,
                    horizontal = Alignment.Start,
                )
            }
        }
        if (!drift) Box(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        )
    }
}

/**
 * The cover's frame: a soft tonal lift with a faint ring (a glass rim under Drift).
 */
@Composable
private fun Modifier.entryCoverFrame(shape: androidx.compose.ui.graphics.Shape): Modifier {
    val scheme = MaterialTheme.colorScheme
    return if (raito.presentation.theme.LocalDrift.current) {
        this.border(1.dp, raito.presentation.theme.driftGlassRim(), shape) // RK: Drift's glass rim
    } else {
        this
            .shadow(14.dp, shape, ambientColor = scheme.primary.copy(alpha = 0.25f), spotColor = scheme.primary.copy(alpha = 0.25f))
            .border(1.dp, scheme.onSurface.copy(alpha = 0.08f), shape)
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.EntryContentInfo(
    header: EntryHeaderUi,
    onGlobalSearch: (query: String) -> Unit,
    librarySearch: (query: String) -> Unit,
    onBrowseSource: (() -> Unit)?,
    textAlign: TextAlign? = LocalTextStyle.current.textAlign,
    horizontal: Alignment.Horizontal = Alignment.CenterHorizontally,
) {
    val context = LocalContext.current
    val title = header.title
    val author = header.author
    val artist = header.artist

    // One menu for all four rows, as the tag chips do it: it anchors to this column rather
    // than to the row under the finger, which is the cost of not building four of them.
    // Deliberately remember, not rememberSaveable: an open menu should not survive a rotation
    // and reopen against a stale anchor.
    var showMenu by remember { mutableStateOf(false) }
    var menuTarget by remember { mutableStateOf("") }
    var menuIsSource by remember { mutableStateOf(false) }

    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
        // The source row searches the library by the source's key rather than its name, which two
        // sources can share, and offers no search where the name labels a merged group.
        if (menuIsSource) {
            if (onBrowseSource != null) {
                DropdownMenuItem(
                    text = { Text(text = stringResource(MR.strings.browse)) },
                    onClick = {
                        onBrowseSource()
                        showMenu = false
                    },
                )
            }
            header.sourceQuery?.let { query ->
                DropdownMenuItem(
                    text = { Text(text = stringResource(MR.strings.action_library_search)) },
                    onClick = {
                        librarySearch(query)
                        showMenu = false
                    },
                )
            }
        } else {
            DropdownMenuItem(
                text = { Text(text = stringResource(MR.strings.action_library_search)) },
                onClick = {
                    librarySearch(menuTarget)
                    showMenu = false
                },
            )
            DropdownMenuItem(
                text = { Text(text = stringResource(MR.strings.action_global_search)) },
                onClick = {
                    onGlobalSearch(menuTarget)
                    showMenu = false
                },
            )
        }
        DropdownMenuItem(
            text = { Text(text = stringResource(MR.strings.action_copy_to_clipboard)) },
            onClick = {
                context.copyToClipboard(menuTarget, menuTarget)
                showMenu = false
            },
        )
    }

    Text(
        text = title.ifBlank { stringResource(MR.strings.unknown_title) },
        style = if (raito.presentation.theme.LocalDrift.current) {
            MaterialTheme.typography.headlineLarge // RK: Drift sets the title in its display face
        } else {
            MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 28.sp,
                letterSpacing = (-0.2).sp,
            )
        },
        maxLines = 4,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.clickableNoIndication(
            onLongClick = {
                if (title.isNotBlank()) {
                    menuTarget = title
                    menuIsSource = false
                    showMenu = true
                }
            },
            onClick = { if (title.isNotBlank()) onGlobalSearch(title) },
        ),
        textAlign = textAlign,
    )

    Spacer(modifier = Modifier.height(6.dp))

    // RK: a credit line names several people ("A, B", "A / B"), so each is its own tap target that opens
    //     an author search for that one person rather than a title search for the whole line.
    val authorSearch = LocalAuthorSearch.current
    val searchPerson: (String) -> Unit = { name -> authorSearch?.invoke(name) ?: onGlobalSearch(name) }
    val authorNames = remember(author) { splitAuthorNames(author) }
    val artistNames = remember(artist, author) {
        splitAuthorNames(artist).filter { name -> authorNames.none { authorNamesMatch(it, name) } }
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(
            MaterialTheme.padding.extraSmall,
            horizontal,
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = MaterialSymbols.Rounded.Person,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
        )
        if (authorNames.isEmpty()) {
            Text(
                text = stringResource(MR.strings.unknown_author),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = textAlign,
            )
        } else {
            androidx.compose.foundation.layout.FlowRow(
                modifier = Modifier.weight(1f, fill = false),
                horizontalArrangement = Arrangement.spacedBy(6.dp, horizontal),
            ) {
                authorNames.forEachIndexed { index, name ->
                    Text(
                        text = if (index < authorNames.lastIndex) "$name," else name,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickableNoIndication(
                            onLongClick = {
                                menuTarget = name
                                menuIsSource = false
                                showMenu = true
                            },
                            onClick = { searchPerson(name) },
                        ),
                        textAlign = textAlign,
                    )
                }
            }
        }
    }

    if (artistNames.isNotEmpty()) {
        Row(
            modifier = Modifier.secondaryItemAlpha().padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(
                MaterialTheme.padding.extraSmall,
                horizontal,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = MaterialSymbols.RoundedFilled.Brush,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            androidx.compose.foundation.layout.FlowRow(
                modifier = Modifier.weight(1f, fill = false),
                horizontalArrangement = Arrangement.spacedBy(6.dp, horizontal),
            ) {
                artistNames.forEachIndexed { index, name ->
                    Text(
                        text = if (index < artistNames.lastIndex) "$name," else name,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickableNoIndication(
                            onLongClick = {
                                menuTarget = name
                                menuIsSource = false
                                showMenu = true
                            },
                            onClick = { searchPerson(name) },
                        ),
                        textAlign = textAlign,
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Status and source chips: a tonal pill (status in the secondary container, source on a low surface).
    val drift = raito.presentation.theme.LocalDrift.current // RK: Drift chips are outlined pills
    val scheme = MaterialTheme.colorScheme
    val chipText = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
    val chipShape = CircleShape
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, horizontal),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .clip(chipShape)
                .then(
                    if (drift) {
                        // RK: Drift glass pill, the status tinted with the accent
                        Modifier.background(scheme.primary.copy(alpha = 0.18f)).border(1.dp, scheme.primary.copy(alpha = 0.5f), chipShape)
                    } else {
                        Modifier.background(scheme.secondaryContainer)
                    },
                )
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = entryStatusIcon(header.status),
                contentDescription = null,
                tint = if (drift) scheme.primary else scheme.onSecondaryContainer,
                modifier = Modifier
                    .padding(end = 6.dp)
                    .size(16.dp),
            )
            Text(
                text = stringResource(entryStatusRes(header.status)),
                style = chipText,
                color = if (drift) scheme.primary else scheme.onSecondaryContainer,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
            )
        }
        Row(
            modifier = Modifier
                .clip(chipShape)
                .then(
                    if (drift) {
                        Modifier
                            .background(raito.presentation.theme.driftGlassContainer())
                            .border(1.dp, raito.presentation.theme.driftGlassRim(), chipShape)
                    } else {
                        Modifier.background(scheme.surfaceContainerHigh)
                    },
                )
                .clickableNoIndication(
                    onLongClick = {
                        menuTarget = header.sourceName
                        menuIsSource = true
                        showMenu = true
                    },
                    onClick = { onBrowseSource?.invoke() },
                )
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (header.sourceState == EntrySourceState.Missing) {
                MissingSourceIcon(
                    Modifier
                        .padding(end = 6.dp)
                        .size(16.dp),
                )
            }
            Text(
                text = header.sourceName,
                style = chipText,
                color = scheme.onSurfaceVariant,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
            )
        }
    }
}
