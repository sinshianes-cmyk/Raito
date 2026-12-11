package eu.kanade.domain.ui.model

import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.MR

/**
 * DropSauce's four launcher choices. [STATIC] is the artwork and never switches; [DEFAULT], [THEMED] and
 * [MONO] follow the app's light, dark or black look, and [THEMED] the colour theme too.
 */
enum class AppIcon(val titleRes: StringResource) {
    STATIC(MR.strings.app_icon_static),
    DEFAULT(MR.strings.app_icon_default),
    THEMED(MR.strings.app_icon_theme),
    MONO(MR.strings.app_icon_mono),
}
