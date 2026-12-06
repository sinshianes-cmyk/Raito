package eu.kanade.domain.ui.model

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR

/** How Drift lays the library out: its own display modes, independent of the Material grid/list ones. */
enum class DriftLibraryLayout(val titleRes: StringResource) {
    /** One title per screen, a full-bleed scene built from its cover. */
    POSTERS(MR.strings.drift_layout_posters),

    /** Covers in Drift glass cards, several per row. */
    GRID(MR.strings.drift_layout_grid),
}
