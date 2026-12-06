package raito.presentation.recents

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.FilterList
import mihon.icons.materialsymbols.roundedfilled.PlayArrow
import kotlin.math.roundToInt
import tachiyomi.presentation.core.util.selectedBackground

/**
 * Drift's Recents card: the cover tilted and lifted off a soft glow of itself, the title and chapter,
 * a row of ticks for how far through the series you are, and one round resume button. The whole card
 * is the target; the button is the picture of what it does.
 */
@Composable
fun DriftHistoryCard(
    cover: Any?,
    title: String,
    chapterLine: String?,
    chapterName: String?,
    timeLine: String,
    progress: RowProgress?,
    progressLine: String?,
    read: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onClickCover: (() -> Unit)? = null, // RK: the cover opens the title's details, the rest of the card the reader
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val shape = raito.presentation.theme.driftShape(28)
    val fraction = when (progress) {
        is RowProgress.Partial -> progress.fraction
        RowProgress.Done -> 1f
        null -> null
    }
    val percentText = when (progress) {
        is RowProgress.Partial -> "${progress.percent}%"
        RowProgress.Done -> "100%"
        null -> progressLine
    }
    Box(
        modifier = modifier
            .padding(horizontal = 20.dp, vertical = 7.dp)
            .fillMaxWidth()
            .clip(shape)
            // The demo's card ground: the accent's tint fading into the surface from the left.
            .background(Brush.linearGradient(listOf(androidx.compose.ui.graphics.lerp(scheme.surface, scheme.primary, 0.14f), scheme.surface), start = Offset.Zero, end = Offset(900f, 300f)))
            .border(1.dp, scheme.outlineVariant, shape)
            .selectedBackground(selected)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        // The glow: the cover, blurred, in a corner. Falls back to a plain card where blur is unavailable.
        // RK: perf: a 48x72 copy upscaled with smoothing is as soft as the 28dp blur it replaces, without a render effect per row.
        val glowContext = androidx.compose.ui.platform.LocalContext.current
        val glowRequest = remember(cover) { coil3.request.ImageRequest.Builder(glowContext).data(cover).size(48, 72).build() }
        AsyncImage(
            model = glowRequest,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            filterQuality = androidx.compose.ui.graphics.FilterQuality.Medium,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(150.dp)
                .graphicsLayer { translationX = 40.dp.toPx(); translationY = (-40).dp.toPx(); alpha = 0.32f }
                .clip(CircleShape),
        )
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AsyncImage(
                model = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 64.dp, height = 90.dp)
                    .graphicsLayer { rotationZ = -5f }
                    .shadow(16.dp, raito.presentation.theme.driftShape(15), ambientColor = Color.Black, spotColor = Color.Black)
                    .clip(raito.presentation.theme.driftShape(15))
                    .border(1.dp, Color.White.copy(alpha = 0.3f), raito.presentation.theme.driftShape(15))
                    .then(if (onClickCover != null) Modifier.clickable(onClick = onClickCover) else Modifier),
            )
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurface.copy(alpha = if (read) 0.6f else 1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!read) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(scheme.primary))
                    }
                }
                val line = listOfNotNull(chapterLine, chapterName).joinToString(", ")
                if (line.isNotEmpty()) {
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                if (fraction != null) DriftTicks(fraction, Modifier.padding(top = 12.dp, bottom = 6.dp))
                Text(
                    text = listOfNotNull(percentText, timeLine).joinToString(", "),
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = if (fraction == null) 8.dp else 0.dp),
                )
            }
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .shadow(10.dp, CircleShape, ambientColor = scheme.primary, spotColor = scheme.primary)
                    .clip(CircleShape)
                    .background(scheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(MaterialSymbols.RoundedFilled.PlayArrow, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(22.dp))
            }
        }
    }
}

/** Twenty-four thin ticks across the card: dark for what is read, the accent for where reading is now. */
@Composable
private fun DriftTicks(fraction: Float, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val track = MaterialTheme.colorScheme.outlineVariant
    val accent = MaterialTheme.colorScheme.primary
    val count = 24
    val filled = (fraction * count).roundToInt().coerceIn(0, count)
    Canvas(modifier.fillMaxWidth().height(18.dp)) {
        val gap = 2.dp.toPx()
        val w = (size.width - gap * (count - 1)) / count
        for (i in 0 until count) {
            val isNow = i == filled - 1 && filled in 1 until count
            val h = if (isNow) size.height else size.height * 0.56f
            val color = when {
                isNow -> accent
                i < filled -> ink.copy(alpha = 0.8f)
                else -> track
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(i * (w + gap), (size.height - h) / 2f),
                size = Size(w, h),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
        }
    }
}

/**
 * The top of Drift's Recents: the screen's name and the two switches the
 * toolbar and tab row used to carry (the mode, and manga / novels) as pills.
 */
@Composable
fun DriftRecentsHeader(
    title: String,
    modes: List<String>,
    modeIndex: Int,
    onMode: (Int) -> Unit,
    types: List<String>,
    typeIndex: Int,
    onType: (Int) -> Unit,
    onFilter: () -> Unit,
    actions: List<Pair<String, () -> Unit>> = emptyList(),
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.statusBarsPadding().padding(top = 70.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.displayLarge,
            color = scheme.onSurface,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 14.dp),
        )
        LazyRow(
            modifier = Modifier.padding(bottom = 6.dp),
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).border(1.5.dp, scheme.outlineVariant, CircleShape).combinedClickable(onClick = onFilter),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(MaterialSymbols.Rounded.FilterList, contentDescription = null, tint = scheme.onSurface, modifier = Modifier.size(20.dp))
                }
            }
            if (modes.size > 1) {
                itemsIndexed(modes) { i, label -> LightPill(label, i == modeIndex) { onMode(i) } }
            }
            itemsIndexed(types) { i, label -> LightPill(label, i == typeIndex) { onType(i) } }
            // What the toolbar carried: update, upcoming, the download queue.
            itemsIndexed(actions) { _, (label, run) -> LightPill(label, false, run) }
        }
    }
}

@Composable
private fun LightPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = raito.presentation.theme.driftShape(18)
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) scheme.surface else scheme.onSurface,
        maxLines = 1,
        modifier = Modifier
            .clip(shape)
            .then(if (selected) Modifier.background(scheme.onSurface) else Modifier.border(1.5.dp, scheme.outlineVariant, shape))
            .combinedClickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}
