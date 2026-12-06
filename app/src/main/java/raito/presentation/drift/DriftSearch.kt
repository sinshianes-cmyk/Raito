package raito.presentation.drift

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import raito.domain.source.SourceKey
import raito.presentation.theme.driftShape
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Search
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The global search: one field over everything. It does not list results itself; it routes the same
 * query to the two places that can answer it, your library (the library's own filter, so a result
 * keeps every library behaviour) and every source (the existing global search).
 */
@Composable
internal fun DriftSearchOverlay(
    onClose: () -> Unit,
    onLibrary: (String) -> Unit,
    onSources: (String) -> Unit,
    onTitle: (String) -> Unit,
    onOpenSource: (SourceKey, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    // Everything the overlay can answer from: library titles and sources, read once when it opens.
    val index by produceState<DriftSearchIndex?>(null) { value = runCatching { loadDriftSearchIndex(context) }.getOrNull() }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val scheme = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background.copy(alpha = 0.96f))
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(scheme.surfaceContainerHigh)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(MaterialSymbols.Rounded.Search, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                Box(Modifier.weight(1f).padding(start = 10.dp)) {
                    if (query.isEmpty()) {
                        Text(
                            stringResource(MR.strings.drift_search_hint),
                            style = MaterialTheme.typography.bodyLarge,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                        cursorBrush = SolidColor(scheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { if (query.isNotBlank()) onSources(query.trim()) }),
                        modifier = Modifier.fillMaxWidth().focusRequester(focus),
                    )
                }
            }
            Text(
                text = stringResource(MR.strings.action_cancel),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onSurface,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose)
                    .padding(horizontal = 10.dp, vertical = 14.dp),
            )
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 22.dp)) {
            val text = query.trim()
            val idx = index
            if (text.isEmpty()) {
                if (idx != null) {
                    val tries = idx.suggestions()
                    if (tries.isNotEmpty()) {
                        SearchGroup(stringResource(MR.strings.drift_search_try), first = true)
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            tries.forEach { t ->
                                Text(
                                    text = t,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .clip(driftShape(20))
                                        .border(1.5.dp, scheme.outlineVariant, driftShape(20))
                                        .clickable { query = t }
                                        .padding(horizontal = 15.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                    val mine = idx.titles.take(3)
                    if (mine.isNotEmpty()) {
                        SearchGroup(stringResource(MR.strings.drift_search_in_your_library))
                        mine.forEach { t -> TitleRow(t, true) { onTitle(t.title) } }
                    }
                }
            } else {
                val titles = idx?.titlesFor(text).orEmpty().take(8)
                val sources = idx?.sourcesFor(text).orEmpty().take(6)
                if (titles.isNotEmpty()) {
                    SearchGroup(stringResource(MR.strings.drift_search_titles), first = true)
                    titles.forEach { t -> TitleRow(t, true) { onTitle(t.title) } }
                }
                if (sources.isNotEmpty()) {
                    SearchGroup(stringResource(MR.strings.drift_search_source_group), first = titles.isEmpty())
                    sources.forEach { src -> SourceRow(src) { onOpenSource(src.key, text) } }
                }
                SearchGroup(stringResource(MR.strings.drift_search_everywhere), first = titles.isEmpty() && sources.isEmpty())
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SearchRoute(stringResource(MR.strings.drift_search_library), text) { onLibrary(text) }
                    SearchRoute(stringResource(MR.strings.drift_search_sources), text) { onSources(text) }
                }
            }
        }
    }
}

@Composable
private fun SearchGroup(label: String, first: Boolean = false) {
    Text(
        text = label,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = if (first) 0.dp else 22.dp, bottom = 10.dp),
    )
}

/** The demo's result row: a coloured tile with the title's first letter, the name and genres, and a label on the right. */
@Composable
private fun ResultRow(glyph: String, name: String, detail: String, trailing: String, round: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val (a, b) = remember(name) { driftNameColors(name) }
    val tile = if (round) CircleShape else driftShape(15)
    Box(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(scheme.outlineVariant))
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier.size(46.dp).clip(tile).background(Brush.linearGradient(listOf(a, b))),
                contentAlignment = Alignment.Center,
            ) {
                Text(glyph, style = MaterialTheme.typography.titleLarge, color = Color.White)
            }
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (detail.isNotEmpty()) {
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Text(trailing, style = MaterialTheme.typography.labelMedium, color = scheme.primary)
        }
    }
}

@Composable
private fun TitleRow(hit: DriftTitleHit, inLibrary: Boolean, onClick: () -> Unit) {
    ResultRow(
        glyph = hit.title.firstOrNull()?.uppercaseChar()?.toString().orEmpty(),
        name = hit.title,
        detail = hit.genres.take(3).joinToString(", "),
        trailing = stringResource(if (inLibrary) MR.strings.drift_search_in_library else MR.strings.drift_search_browse),
        round = false,
        onClick = onClick,
    )
}

@Composable
private fun SourceRow(hit: DriftSourceHit, onClick: () -> Unit) {
    ResultRow(
        glyph = hit.name.firstOrNull()?.uppercaseChar()?.toString().orEmpty(),
        name = hit.name,
        detail = hit.lang.uppercase(),
        trailing = stringResource(MR.strings.drift_search_open),
        round = true,
        onClick = onClick,
    )
}

@Composable
private fun SearchRoute(label: String, query: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(scheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
            Text("“$query”", style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 1)
        }
        Icon(MaterialSymbols.Rounded.Search, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(22.dp))
    }
}
