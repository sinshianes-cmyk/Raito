package eu.kanade.domain.ui.model

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR

/** Which launcher icon the app shows; [THEME] follows the colour theme picked in Appearance. */
enum class AppIcon(val titleRes: StringResource) {
    DEFAULT(MR.strings.app_icon_default),
    MONO_DARK(MR.strings.app_icon_mono_dark),
    MONO_LIGHT(MR.strings.app_icon_mono_light),
    THEME(MR.strings.app_icon_theme),
}
