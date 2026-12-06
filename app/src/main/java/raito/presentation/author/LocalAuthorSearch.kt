package raito.presentation.author

import androidx.compose.runtime.compositionLocalOf

/**
 * What a tap on one author or artist name does on a details page: opens an author search for that person.
 * Provided by the manga and novel screens around their shared details body; where nothing provides it
 * (a preview, a test) the name falls back to the plain global search it always opened.
 */
val LocalAuthorSearch = compositionLocalOf<((String) -> Unit)?> { null }
