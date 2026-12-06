package eu.kanade.presentation.library.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import eu.kanade.presentation.category.components.CategoryDeleteDialog
import eu.kanade.presentation.category.components.CategoryRenameDialog
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import mihon.app.di.appGraph
import mihon.icons.materialsymbols.MaterialSymbols
import mihon.icons.materialsymbols.rounded.Delete
import mihon.icons.materialsymbols.rounded.Edit
import mihon.icons.materialsymbols.roundedfilled.VisibilityOff
import tachiyomi.domain.category.model.Category
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import eu.kanade.presentation.components.DropdownMenu
import raito.presentation.library.LibraryBucket // RK
import raito.presentation.library.visualLabel // RK
import tachiyomi.presentation.core.components.material.TabText

@Composable
internal fun LibraryTabs(
    // RK: a tab is one section of the assembled library, which is a category or a dynamic group
    buckets: List<LibraryBucket>,
    pagerState: PagerState,
    getItemCountForCategory: (LibraryBucket) -> Int?,
    onTabItemClick: (Int) -> Unit,
) {
    val currentPageIndex = pagerState.currentPage.coerceAtMost(buckets.lastIndex)
    PrimaryScrollableTabRow(
        selectedTabIndex = currentPageIndex,
        edgePadding = 16.dp,
        containerColor = Color.Transparent, // RK: DropSauce's tabs sit on the screen
        divider = {},
        indicator = {}, // RK: the selected tab is a tonal pill instead of an underline
    ) {
        buckets.forEachIndexed { index, bucket ->
            // RK
            val selected = currentPageIndex == index
            val pill by animateColorAsState(
                if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                label = "libraryTabPill",
            )
            // RK --> DropSauce's tab popup: long-press a real category for Edit, Hide and Delete
            val category = bucket.realCategory?.takeUnless(Category::isSystemCategory)
            var menuOpen by remember { mutableStateOf(false) }
            Box {
                Tab(
                    modifier = Modifier
                        .padding(horizontal = 2.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(pill)
                        .then(
                            if (category != null) {
                                Modifier.combinedClickable(onClick = { onTabItemClick(index) }, onLongClick = { menuOpen = true })
                            } else {
                                Modifier
                            },
                        ),
                    selected = selected,
                    onClick = { onTabItemClick(index) },
                    text = {
                        TabText(
                            text = bucket.visualLabel, // RK
                            badgeCount = getItemCountForCategory(bucket),
                        )
                    },
                    selectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (category != null) {
                    LibraryTabMenu(
                        category = category,
                        otherNames = buckets.mapNotNull { it.realCategory?.name }.filter { it != category.name },
                        expanded = menuOpen, onDismiss = { menuOpen = false })
                }
            }
            // RK <--
        }
    }
}

// RK --> the popup DropSauce shows on a favourites tab (popup_fav_tab.xml): edit, delete, hide
@Composable
private fun LibraryTabMenu(category: Category, otherNames: List<String>, expanded: Boolean, onDismiss: () -> Unit) {
    val actions = LocalContext.current.appGraph.categoryActions
    val scope = rememberCoroutineScope()
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, offset = DpOffset(0.dp, 0.dp)) {
        DropdownMenuItem(
            text = { Text(stringResource(MR.strings.action_edit)) },
            leadingIcon = { Icon(MaterialSymbols.Rounded.Edit, contentDescription = null) },
            onClick = { onDismiss(); renaming = true },
        )
        DropdownMenuItem(
            text = { Text(stringResource(MR.strings.action_delete)) },
            leadingIcon = { Icon(MaterialSymbols.Rounded.Delete, contentDescription = null) },
            onClick = { onDismiss(); deleting = true },
        )
        DropdownMenuItem(
            text = { Text(stringResource(MR.strings.action_hide)) },
            leadingIcon = { Icon(MaterialSymbols.RoundedFilled.VisibilityOff, contentDescription = null) },
            onClick = {
                onDismiss()
                scope.launch { actions.toggleHidden(category) }
            },
        )
    }
    if (renaming) {
        CategoryRenameDialog(
            onDismissRequest = { renaming = false },
            onRename = { name -> scope.launch { actions.rename(category, name) } },
            categories = otherNames,
            category = category.name,
        )
    }
    if (deleting) {
        CategoryDeleteDialog(
            onDismissRequest = { deleting = false },
            onDelete = { scope.launch { actions.delete(category) } },
            category = category.name,
        )
    }
}
// RK <--
