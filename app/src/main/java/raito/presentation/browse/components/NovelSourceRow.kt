package raito.presentation.browse.components

import androidx.compose.foundation.background
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.graphics.Color
import raito.presentation.theme.LocalDriftSurface
import raito.presentation.theme.driftShape

import tachiyomi.presentation.core.components.material.ScreenHorizontalPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import eu.kanade.presentation.browse.components.BaseBrowseItem
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.automirroredrounded.ChromeReaderMode
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.theme.header

/**
 * One row for a light-novel source, drawn as Mihon's [eu.kanade.presentation.browse.components.BaseSourceItem]
 * draws a manga one (icon, name and detail, trailing action) but typed on the LN side (plain fields, not
 * Mihon's `Source`). The Extensions tab's plugin rows are drawn as apk extension rows instead.
 */
@Composable
fun NovelSourceRow(
    name: String,
    iconUrl: String?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClickItem: () -> Unit = {},
    onLongClickItem: () -> Unit = {},
    /** Content-type badge, beside the name, drawn by a shared list that holds both types. */
    badge: @Composable () -> Unit = {},
    action: @Composable RowScope.() -> Unit = {},
) {
    BaseBrowseItem(
        modifier = modifier,
        onClickItem = onClickItem,
        onLongClickItem = onLongClickItem,
        icon = { NovelSourceIcon(iconUrl, size = 48.dp) },
        action = action,
        content = { SourceRowContent(name, subtitle, badge) },
    )
}

/**
 * Section header for the Sources and Extensions lists (Last used, Pinned, Updates, Not loaded,
 * Installed and each language). Matches Mihon's extension/source header styling.
 */
@Composable
fun BrowseSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {},
) {
    val drift = LocalDriftSurface.current
    Row(
        modifier = modifier.padding(
            start = if (drift) 24.dp else ScreenHorizontalPadding + 4.dp,
            end = if (drift) 20.dp else ScreenHorizontalPadding,
            top = if (drift) 18.dp else 8.dp,
        ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
    ) {
        Text(
            text = title,
            modifier = Modifier
                .padding(vertical = 12.dp)
                .weight(1f),
            // Drift: a display heading like the page's own, not Mihon's small caption
            style = if (drift) MaterialTheme.typography.titleLarge else MaterialTheme.typography.header,
            color = if (drift) Color.White else Color.Unspecified,
        )
        action()
    }
}

/** A novel extension's icon is full-bleed too, as a web image or a novel app's own, so its row insets it. */
val NovelIconInset = 4.dp

/**
 * A placeholder when the URL is absent; the [MissingSourceIcon] when the source is [missing].
 *
 * The [NovelIconInset] is what keeps a novel row lined up with a manga one. Both icons occupy the
 * same [size] box, but a manga source icon is an Android app icon carrying its own transparent margin,
 * while a novel icon is a full-bleed web image that would otherwise fill the box edge to edge and
 * read as noticeably larger next to it.
 */
@Composable
fun NovelSourceIcon(iconUrl: String?, size: Dp = 40.dp, missing: Boolean = false) {
    if (missing) {
        MissingSourceIcon(Modifier.size(size))
        return
    }
    val drift = LocalDriftSurface.current
    // Drift sits every icon on the same pale tile the Browse source tiles use
    val modifier = Modifier
        .size(size)
        .then(
            if (drift) {
                Modifier.clip(driftShape(14)).background(Color.White.copy(alpha = 0.92f)).padding(6.dp)
            } else {
                Modifier.padding(NovelIconInset)
            },
        )
        .clip(RoundedCornerShape(10.dp))
    // A failed load shows the placeholder too, rather than an empty box.
    var failed by remember(iconUrl) { mutableStateOf(false) }
    if (iconUrl.isNullOrEmpty() || failed) {
        Icon(
            imageVector = MaterialSymbols.AutoMirroredRounded.ChromeReaderMode,
            contentDescription = null,
            tint = if (drift) Color(0xFF16151A) else LocalContentColor.current,
            modifier = modifier,
        )
    } else {
        AsyncImage(
            model = iconUrl,
            contentDescription = null,
            onError = { failed = true },
            modifier = modifier,
        )
    }
}
