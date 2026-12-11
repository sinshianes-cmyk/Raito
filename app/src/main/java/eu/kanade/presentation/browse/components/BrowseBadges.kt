package eu.kanade.presentation.browse.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.CollectionsBookmark
import tachiyomi.presentation.core.components.Badge

// RK: the "In library" half of DropSauce's "Badges in lists"
val LocalShowLibraryBadge = compositionLocalOf { true }

// RK: public so the net-new novel browse grid reuses the same in-library badge
@Composable
fun InLibraryBadge(enabled: Boolean) {
    if (enabled && LocalShowLibraryBadge.current) {
        Badge(
            imageVector = MaterialSymbols.Rounded.CollectionsBookmark,
        )
    }
}
