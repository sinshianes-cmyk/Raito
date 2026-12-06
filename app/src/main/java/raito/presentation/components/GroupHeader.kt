package raito.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import tachiyomi.presentation.core.components.ListGroupHeader

/** A list's group heading (Updates' day headings, the recents lanes): the small accent heading. */
@Composable
fun GroupHeader(text: String, modifier: Modifier = Modifier) {
    ListGroupHeader(text = text, modifier = modifier)
}
