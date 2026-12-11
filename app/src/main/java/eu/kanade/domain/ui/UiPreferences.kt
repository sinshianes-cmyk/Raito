package eu.kanade.domain.ui

import android.text.format.DateFormat
import com.materialkolor.PaletteStyle
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.ui.model.AppDisplaySize
import eu.kanade.domain.ui.model.AppIcon
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.domain.ui.model.TabletUiMode
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.domain.ui.model.TimeFormat
import eu.kanade.tachiyomi.util.system.DeviceUtil
import eu.kanade.tachiyomi.util.system.isDynamicColorAvailable
import logcat.LogPriority
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum
import tachiyomi.core.common.util.system.logcat
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.FormatStyle
import java.util.Locale

@Inject
@SingleIn(AppScope::class)
class UiPreferences(
    private val preferenceStore: PreferenceStore, // RK: listCheckpointAt reads it after construction
) {

    val appDisplaySize: Preference<AppDisplaySize> = preferenceStore.getEnum("pref_app_display_size", AppDisplaySize.MEDIUM) // RK

    // RK --> DropSauce's UI scale (percent) and details backdrop. 100% is Raito's former Medium size, and the
    // default follows whatever size was picked before so nothing jumps on update.
    val uiScale: Preference<Int> = preferenceStore.getInt(
        "pref_app_ui_scale",
        when (appDisplaySize.get()) {
            AppDisplaySize.SMALL -> 90
            AppDisplaySize.MEDIUM -> 100
            AppDisplaySize.LARGE -> 110
        },
    )
    val detailsBackdrop: Preference<Boolean> = preferenceStore.getBoolean("pref_details_backdrop", true)
    val detailsBackdropBlur: Preference<Int> = preferenceStore.getInt("pref_details_backdrop_blur", 2)
    val browseLibraryBadge: Preference<Boolean> = preferenceStore.getBoolean("pref_browse_library_badge", true)
    // RK <--

    // RK --> DropSauce's details tabs, details style and search suggestions
    val pagesTab: Preference<Boolean> = preferenceStore.getBoolean("pref_pages_tab", true)
    /** -1 is "last used". */
    val detailsTab: Preference<Int> = preferenceStore.getInt("pref_details_tab", -1)
    val detailsLastTab: Preference<Int> = preferenceStore.getInt("pref_details_last_tab", 0)
    val detailsStyle: Preference<eu.kanade.domain.ui.model.DetailsStyle> =
        preferenceStore.getEnum("pref_details_style", eu.kanade.domain.ui.model.DetailsStyle.COMPACT)
    val searchSuggestions: Preference<Set<String>> = preferenceStore.getStringSet(
        "pref_search_suggestions",
        eu.kanade.domain.ui.model.SearchSuggestionType.entries.map { it.name }.toSet(),
    )
    /** Newest first, one per line. App state: what was typed on this device. */
    val recentSearches: Preference<String> =
        preferenceStore.getString(Preference.appStateKey("recent_library_searches"), "")
    // RK <--

    val themeMode: Preference<ThemeMode> = preferenceStore.getEnum("pref_theme_mode_key", ThemeMode.SYSTEM)

    val appTheme: Preference<AppTheme> = preferenceStore.getEnum(
        "pref_app_theme",
        AppTheme.DS_TOTORO, // RK: DropSauce's default palette
    )

    // RK: which launcher icon to show; see AppIconManager
    val appIcon: Preference<AppIcon> = preferenceStore.getEnum(
        "pref_app_icon_v2",
        // carried over from the four icons offered before
        when (preferenceStore.getString("pref_app_icon", "").get()) {
            "MONO_DARK", "MONO_LIGHT" -> AppIcon.MONO
            "THEME" -> AppIcon.THEMED
            else -> AppIcon.STATIC
        },
    )

    val themeDarkAmoled: Preference<Boolean> = preferenceStore.getBoolean("pref_theme_dark_amoled_key", false)

    val relativeTime: Preference<Boolean> = preferenceStore.getBoolean("relative_time_v2", true)

    val dateFormat: Preference<String> = preferenceStore.getString("app_date_format", "")

    val timeFormat: Preference<TimeFormat> = preferenceStore.getEnum("app_time_format", TimeFormat.FOLLOW_LANGUAGE)

    val tabletUiMode: Preference<TabletUiMode> = preferenceStore.getEnum("tablet_ui_mode", TabletUiMode.AUTOMATIC)

    val imagesInDescription: Preference<Boolean> = preferenceStore.getBoolean("pref_render_images_description", true)

    // RK --> bottom bar tabs a user can hide; they only apply while Updates and History are separate
    val showUpdatesTab: Preference<Boolean> = preferenceStore.getBoolean("pref_show_updates_tab", true)
    val showHistoryTab: Preference<Boolean> = preferenceStore.getBoolean("pref_show_history_tab", true)
    val showLibraryTab: Preference<Boolean> = preferenceStore.getBoolean("pref_show_library_tab", true) // RK
    val showBrowseTab: Preference<Boolean> = preferenceStore.getBoolean("pref_show_browse_tab", true) // RK
    // RK <--

    // RK --> the order of the floating bar's tabs, as comma-separated keys (see HomeTabOrder)
    val tabOrder: Preference<String> = preferenceStore.getString("pref_tab_order", "library,updates,history,browse")
    // RK <--

    // RK --> which tab the app opens on: "" = first in the order above, else library/updates/history/browse
    val defaultHomeTab: Preference<String> = preferenceStore.getString("pref_default_home_tab", "")
    // RK <--

    // RK --> Updates and History as one Recents tab, off so nothing moves until it is asked for
    // RK: a floating button on the library that reopens the series read last
    val showContinueButton: Preference<Boolean> = preferenceStore.getBoolean("pref_show_continue_button", false)

    val combinedRecentsTab: Preference<Boolean> = preferenceStore.getBoolean("pref_combined_recents_tab", false)
    // RK <--

    // RK --> cover-based theming
    val themeCoverBased: Preference<Boolean> = preferenceStore.getBoolean("pref_theme_cover_based_key", true)

    val themeCoverBasedStyle: Preference<PaletteStyle> =
        preferenceStore.getEnum("pref_theme_cover_based_style_key", PaletteStyle.Vibrant)

    val coverVibrantColors: Preference<Set<String>> = preferenceStore.getStringSet("cover_vibrant_colors", emptySet())

    // How many rows of adult-source page-preview thumbnails to show on details (0 = off).
    val previewsRowCount: Preference<Int> = preferenceStore.getInt("pref_previews_row_count", 4)
    // RK <--

    // RK --> DropSauce interface switches
    val hapticFeedback: Preference<Boolean> = preferenceStore.getBoolean("pref_haptic_feedback", true)

    val hideStatusBar: Preference<Boolean> = preferenceStore.getBoolean("pref_hide_status_bar", false)

    /** On: every bottom tab shows its label. Off: only the selected tab does. */
    /** On: content under the floating bar is progressively blurred (Android 13+, a soft fade before). */
    val barBlur: Preference<Boolean> = preferenceStore.getBoolean("pref_bar_blur", true)

    // RK --> Drift's three tuning dials, in percent so the settings slider can drive them
    /** Corner roundness of Drift's posters, cards and buttons; 100 is the design's own. */
    val driftRoundness: Preference<Int> = preferenceStore.getInt("pref_drift_roundness", 100)

    /** Film grain laid over every Drift screen. */
    val driftGrainEnabled: Preference<Boolean> = preferenceStore.getBoolean("pref_drift_grain_enabled", true)
    val driftGrain: Preference<Int> = preferenceStore.getInt("pref_drift_grain", 22)

    /** How bright the slow glow behind each title is. */
    val driftGlow: Preference<Int> = preferenceStore.getInt("pref_drift_glow", 75)

    /** Swiping sideways between the main screens; off by default. */
    val driftSwipeTabs: Preference<Boolean> = preferenceStore.getBoolean("pref_drift_swipe_tabs", false)

    /** Drift's own library display mode; the Material grid/list modes do not apply to it. */
    val driftLibraryLayout: Preference<eu.kanade.domain.ui.model.DriftLibraryLayout> =
        preferenceStore.getEnum("pref_drift_library_layout", eu.kanade.domain.ui.model.DriftLibraryLayout.POSTERS)
    // RK <--

    /** On: the classic full-width bottom bar instead of the floating pill. */
    val navLegacy: Preference<Boolean> = preferenceStore.getBoolean("pref_nav_legacy", false)

    /** On: long descriptions open collapsed on the details screen; off opens them in full. */
    val collapseDescription: Preference<Boolean> = preferenceStore.getBoolean("pref_collapse_description", true)

    val navLabels: Preference<Boolean> = preferenceStore.getBoolean("pref_nav_labels", false)

    // RK: up to three launcher shortcuts to the most recently read manga. Off by default, since the
    // launcher shows titles outside the app's own lock.
    val recentShortcuts: Preference<Boolean> = preferenceStore.getBoolean("pref_recent_shortcuts", false)

    // RK: draw the Updates tab badge as a plain dot instead of the unread count
    val updatesBadgeDot: Preference<Boolean> = preferenceStore.getBoolean("pref_updates_badge_dot", false)

    val exitConfirmation: Preference<Boolean> = preferenceStore.getBoolean("pref_exit_confirmation", false)

    /** On: a row of one-tap Unread / Started / Downloaded / Completed chips under the library toolbar. */
    val quickFilters: Preference<Boolean> = preferenceStore.getBoolean("pref_quick_filters", true)

    /** On: after scrolling a long library away from where it was, a pill offers a jump back to that spot. */
    val listCheckpoint: Preference<Boolean> = preferenceStore.getBoolean("pref_list_checkpoint", true)

    /** Where a list was left, as "index:pixelOffset", per list scope. App state, so backups skip it. */
    fun listCheckpointAt(scope: String): Preference<String> =
        preferenceStore.getString(Preference.appStateKey("list_checkpoint_$scope"), "")

    /** On: the bottom bar always stays. Off: it slides away while scrolling down and returns on scrolling up. */
    val navPinned: Preference<Boolean> = preferenceStore.getBoolean("pref_nav_pinned", true)
    // RK <--

    companion object {
        fun dateFormat(format: String, locale: Locale): DateTimeFormatter = when (format) {
            "" -> DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale)
            else -> DateTimeFormatter.ofPattern(format, locale)
        }

        fun timeFormat(timeFormat: TimeFormat, locale: Locale, is24HourSystem: Boolean): DateTimeFormatter {
            val use24Hours = when (timeFormat) {
                TimeFormat.FOLLOW_LANGUAGE -> {
                    return DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale)
                }

                TimeFormat.FOLLOW_SYSTEM -> is24HourSystem
                TimeFormat.HOURS_24 -> true
                TimeFormat.HOURS_12 -> false
            }

            val skeleton = if (use24Hours) "Hm" else "hm"
            val pattern = DateFormat.getBestDateTimePattern(locale, skeleton)
            return try {
                DateTimeFormatter.ofPattern(pattern, locale)
            } catch (e: IllegalArgumentException) {
                val fallbackPattern = if (use24Hours) "HH:mm" else "h:mm a"
                logcat(LogPriority.ERROR, e) {
                    "Failed to apply best pattern ('$pattern'), falling back to '$fallbackPattern'"
                }
                DateTimeFormatter.ofPattern(fallbackPattern, locale)
            }
        }

        fun dateTimeFormat(
            dateFormat: String,
            timeFormat: TimeFormat,
            locale: Locale,
            is24HourSystem: Boolean,
        ): DateTimeFormatter {
            return DateTimeFormatterBuilder()
                .append(dateFormat(dateFormat, locale))
                .appendLiteral(' ')
                .append(timeFormat(timeFormat, locale, is24HourSystem))
                .toFormatter(locale)
        }
    }
}
