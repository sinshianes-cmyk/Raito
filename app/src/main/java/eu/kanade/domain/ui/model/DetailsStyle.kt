package eu.kanade.domain.ui.model

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR

/** DropSauce's two details headers: the cover beside the title, or large and centred above it. */
enum class DetailsStyle(val titleRes: StringResource) {
    COMPACT(MR.strings.details_style_compact),
    EXPRESSIVE(MR.strings.details_style_expressive),
}
