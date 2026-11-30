package raito.presentation.reader

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.components.AdaptiveSheet
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import tachiyomi.presentation.core.components.ExpressiveLoadingIndicator

/**
 * The reader's page thumbnails grid, ported from DropSauce's pages sheet (fragment_pages and
 * item_page_thumb): a grid of cover-shaped tiles with the page number under each, the open page
 * outlined, and a tap that jumps there. A page that has not downloaded yet shows its number alone.
 */
@Composable
fun ReaderPagesDialog(
    onDismissRequest: () -> Unit,
    pages: List<ReaderPage>,
    currentIndex: Int?,
    onClickPage: (Int) -> Unit,
) {
    AdaptiveSheet(onDismissRequest = onDismissRequest) {
        if (pages.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                ExpressiveLoadingIndicator()
            }
            return@AdaptiveSheet
        }
        val gridState = rememberLazyGridState((currentIndex ?: 0).coerceIn(0, pages.lastIndex))
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(96.dp),
            modifier = Modifier.heightIn(min = 200.dp, max = 560.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(items = pages, key = { index, _ -> "reader-page-$index" }) { index, page ->
                PageTile(page = page, number = index + 1, selected = index == currentIndex, onClick = { onClickPage(index) })
            }
        }
    }
}

@Composable
private fun PageTile(page: ReaderPage, number: Int, selected: Boolean, onClick: () -> Unit) {
    val thumbnail by produceState<ImageBitmap?>(initialValue = null, page) {
        value = withContext(Dispatchers.IO) { runCatching { page.thumbnail(THUMBNAIL_WIDTH) }.getOrNull() }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
            modifier = Modifier.fillMaxWidth().aspectRatio(13f / 18f),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                val bitmap = thumbnail
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(text = "$number", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        Text(
            text = "$number",
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Decodes the page's stream down to roughly [targetWidth] pixels, or null while the page has no stream. */
private fun ReaderPage.thumbnail(targetWidth: Int): ImageBitmap? {
    val open = stream ?: return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open().use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= targetWidth) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return open().use { BitmapFactory.decodeStream(it, null, options) }?.asImageBitmap()
}

private const val THUMBNAIL_WIDTH = 240
