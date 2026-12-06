package eu.kanade.presentation.more.settings.screen

import android.app.Activity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.core.app.ActivityCompat
import cafe.adriel.voyager.navigator.LocalNavigator
import dev.icerock.moko.resources.StringResource
import cafe.adriel.voyager.navigator.currentOrThrow
import com.materialkolor.PaletteStyle
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppDisplaySize
import eu.kanade.domain.ui.model.TabletUiMode
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.domain.ui.model.TimeFormat
import eu.kanade.domain.ui.model.setAppCompatDelegateThemeMode
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.appearance.AppLanguageScreen
import eu.kanade.presentation.more.settings.screen.appearance.ScreensOrderScreen
import eu.kanade.presentation.more.settings.widget.AppThemeModePreferenceWidget
import eu.kanade.presentation.more.settings.widget.AppThemePreferenceWidget
import eu.kanade.presentation.more.settings.widget.PreviewDrawing
import eu.kanade.presentation.more.settings.widget.previewBlock
import eu.kanade.presentation.util.rememberIs24HourSystem
import eu.kanade.tachiyomi.util.system.toast
import kotlin.time.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toLocalDateTime
import mihon.app.di.appGraph
import raito.domain.category.seedRecentsSurfaceFromUpdates
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState

object SettingsAppearanceScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_category_appearance

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val uiPreferences = remember { context.appGraph.uiPreferences }

        // RK: DropSauce's Appearance layout: Theme, list, Details, Main screen, then Privacy. Raito's own
        // rows (date and time formats, tablet mode) follow the Theme group in a group of their own.
        return listOf(
            getThemeGroup(uiPreferences = uiPreferences),
            getLibraryListGroup(),
            getDetailsGroup(uiPreferences = uiPreferences),
            getMainScreenGroup(uiPreferences = uiPreferences),
            getFormatsGroup(uiPreferences = uiPreferences),
            getPrivacyGroup(),
        )
    }

    // RK --> DropSauce's list group, wired to the library's own display preferences
    @Composable
    private fun getLibraryListGroup(): Preference.PreferenceGroup {
        val context = LocalContext.current
        val libraryPreferences = remember { context.appGraph.libraryPreferences }
        val raitoLibraryPreferences = remember { context.appGraph.raitoLibraryPreferences }
        val uiPreferences = remember { context.appGraph.uiPreferences }
        val auto = stringResource(MR.strings.label_auto)
        val columnsText: @Composable (Int) -> String = { if (it == 0) auto else it.toString() }
        // RK: Drift's library has its own display modes (the library Display tab); the Material grid/list ones do nothing there
        val drift = uiPreferences.appTheme.collectAsState().value.drift
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_library_list),
            visible = !drift,
            preferenceItems = listOf(
                Preference.PreferenceItem.ListPreference(
                    preference = libraryPreferences.displayMode,
                    entries = mapOf(
                        tachiyomi.domain.library.model.LibraryDisplayMode.CompactGrid to
                            stringResource(MR.strings.action_display_grid),
                        tachiyomi.domain.library.model.LibraryDisplayMode.ComfortableGrid to
                            stringResource(MR.strings.action_display_comfortable_grid),
                        tachiyomi.domain.library.model.LibraryDisplayMode.ComfortableGridPanorama to
                            stringResource(MR.strings.action_display_comfortable_grid_panorama),
                        tachiyomi.domain.library.model.LibraryDisplayMode.List to
                            stringResource(MR.strings.action_display_list),
                        tachiyomi.domain.library.model.LibraryDisplayMode.CoverOnlyGrid to
                            stringResource(MR.strings.action_display_cover_only_grid),
                    ),
                    title = stringResource(MR.strings.action_display_mode),
                    preview = ::libraryModePreview,
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = libraryPreferences.portraitColumns,
                    title = stringResource(MR.strings.pref_library_columns) + " (" +
                        stringResource(MR.strings.portrait) + ")",
                    valueRange = 0..10,
                    valueText = columnsText,
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = libraryPreferences.landscapeColumns,
                    title = stringResource(MR.strings.pref_library_columns) + " (" +
                        stringResource(MR.strings.landscape) + ")",
                    valueRange = 0..10,
                    valueText = columnsText,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = libraryPreferences.unreadBadge,
                    title = stringResource(MR.strings.action_display_unread_badge),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = libraryPreferences.downloadBadge,
                    title = stringResource(MR.strings.action_display_download_badge),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = libraryPreferences.localBadge,
                    title = stringResource(MR.strings.action_display_local_badge),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = libraryPreferences.languageBadge,
                    title = stringResource(MR.strings.action_display_language_badge),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = raitoLibraryPreferences.progressBadge,
                    entries = raito.domain.library.LibraryProgressMode.entries
                        .associateWith { stringResource(it.titleRes) },
                    title = stringResource(MR.strings.action_display_progress_badge),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.quickFilters,
                    title = stringResource(MR.strings.pref_quick_filters),
                    subtitle = stringResource(MR.strings.pref_quick_filters_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.listCheckpoint,
                    title = stringResource(MR.strings.pref_list_checkpoint),
                    subtitle = stringResource(MR.strings.pref_list_checkpoint_summary),
                ),
            ),
        )
    }

    @Composable
    private fun getPrivacyGroup(): Preference.PreferenceGroup {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val securityPreferences = remember { context.appGraph.securityPreferences }
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_privacy_short),
            preferenceItems = listOf(
                Preference.PreferenceItem.ListPreference(
                    preference = securityPreferences.secureScreen,
                    entries = eu.kanade.tachiyomi.core.security.SecurityPreferences.SecureScreenMode.entries
                        .associateWith { stringResource(it.titleRes) },
                    title = stringResource(MR.strings.secure_screen),
                    subtitle = stringResource(MR.strings.secure_screen_summary),
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.pref_category_security),
                    subtitle = stringResource(MR.strings.pref_privacy_link_summary),
                    onClick = { navigator.push(SettingsSecurityScreen) },
                ),
            ),
        )
    }
    // RK <--

    @Composable
    private fun getThemeGroup(
        uiPreferences: UiPreferences,
    ): Preference.PreferenceGroup {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow // RK

        val themeModePref = uiPreferences.themeMode
        val themeMode by themeModePref.collectAsState()

        val appThemePref = uiPreferences.appTheme
        val appTheme by appThemePref.collectAsState()

        val amoledPref = uiPreferences.themeDarkAmoled
        val amoled by amoledPref.collectAsState()

        // RK -->
        val grainEnabled by uiPreferences.driftGrainEnabled.collectAsState() // RK
        val themeCoverBasedPref = uiPreferences.themeCoverBased
        val themeCoverBased by themeCoverBasedPref.collectAsState()
        // RK <--

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_theme),
            preferenceItems = listOf(
                Preference.PreferenceItem.CustomPreference(
                    title = stringResource(MR.strings.pref_app_theme),
                ) {
                    Column {
                        AppThemeModePreferenceWidget(
                            value = themeMode,
                            onItemClick = {
                                themeModePref.set(it)
                                setAppCompatDelegateThemeMode(it)
                            },
                        )

                        AppThemePreferenceWidget(
                            value = appTheme,
                            amoled = amoled,
                            onItemClick = {
                                appThemePref.set(it)
                                // RK: the theme-matched app icon follows the theme
                                eu.kanade.tachiyomi.util.system.AppIconManager.apply(context, uiPreferences.appIcon.get(), it)
                            },
                        )
                    }
                },
                Preference.PreferenceItem.SwitchPreference(
                    preference = amoledPref,
                    title = stringResource(MR.strings.pref_dark_theme_pure_black),
                    visible = themeMode != ThemeMode.LIGHT,
                    onValueChanged = {
                        (context as? Activity)?.let { ActivityCompat.recreate(it) }
                        true
                    },
                ),
                // RK -->
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.appIcon,
                    entries = eu.kanade.domain.ui.model.AppIcon.entries.associateWith { stringResource(it.titleRes) },
                    title = stringResource(MR.strings.pref_app_icon),
                    onValueChanged = {
                        eu.kanade.tachiyomi.util.system.AppIconManager.apply(context, it, appTheme)
                        true
                    },
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.pref_app_language),
                    onClick = { navigator.push(AppLanguageScreen()) },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.appDisplaySize,
                    entries = AppDisplaySize.entries.associateWith { stringResource(it.titleRes) },
                    title = stringResource(MR.strings.pref_app_display_size),
                    subtitle = null,
                    segmented = true,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.hapticFeedback,
                    title = stringResource(MR.strings.pref_haptic_feedback),
                    subtitle = stringResource(MR.strings.pref_haptic_feedback_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.hideStatusBar,
                    title = stringResource(MR.strings.pref_hide_status_bar),
                    subtitle = stringResource(MR.strings.pref_hide_status_bar_summary),
                ),
                // RK -->
                Preference.PreferenceItem.SwitchPreference(
                    preference = themeCoverBasedPref,
                    title = stringResource(MR.strings.pref_theme_cover_based),
                    subtitle = stringResource(MR.strings.pref_theme_cover_based_summary),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.themeCoverBasedStyle,
                    entries = PaletteStyle.entries.associateWith { it.name },
                    title = stringResource(MR.strings.pref_theme_cover_based_style),
                    visible = themeCoverBased,
                ),
                // RK --> Drift's tuning dials
                Preference.PreferenceItem.SliderPreference(
                    preference = uiPreferences.driftRoundness,
                    title = stringResource(MR.strings.pref_drift_roundness),
                    subtitle = stringResource(MR.strings.pref_drift_roundness_summary),
                    valueRange = 0..140,
                    valueText = { "$it%" },
                    visible = appTheme.drift,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.driftGrainEnabled,
                    title = stringResource(MR.strings.pref_drift_grain_enabled),
                    subtitle = stringResource(MR.strings.pref_drift_grain_enabled_summary),
                    visible = appTheme.drift,
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = uiPreferences.driftGrain,
                    title = stringResource(MR.strings.pref_drift_grain),
                    subtitle = stringResource(MR.strings.pref_drift_grain_summary),
                    valueRange = 0..50,
                    valueText = { "$it%" },
                    visible = appTheme.drift && grainEnabled,
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = uiPreferences.driftGlow,
                    title = stringResource(MR.strings.pref_drift_glow),
                    subtitle = stringResource(MR.strings.pref_drift_glow_summary),
                    valueRange = 0..100,
                    valueText = { "$it%" },
                    visible = appTheme.drift,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.driftSwipeTabs,
                    title = stringResource(MR.strings.pref_drift_swipe_tabs),
                    subtitle = stringResource(MR.strings.pref_drift_swipe_tabs_summary),
                    visible = appTheme.drift,
                ),
                // RK <--
            ),
        )
    }

    // RK --> DropSauce's Details group
    @Composable
    private fun getDetailsGroup(uiPreferences: UiPreferences): Preference.PreferenceGroup {
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_details),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.collapseDescription,
                    title = stringResource(MR.strings.pref_collapse_description),
                    subtitle = stringResource(MR.strings.pref_collapse_description_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.imagesInDescription,
                    title = stringResource(MR.strings.pref_display_images_description),
                ),
            ),
        )
    }

    // DropSauce's Main screen group: what the navigation shows and how it behaves
    @Composable
    private fun getMainScreenGroup(uiPreferences: UiPreferences): Preference.PreferenceGroup {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val combinedRecents by uiPreferences.combinedRecentsTab.collectAsState()
        // RK: Drift replaces the whole shell (its own pager, glass bar and island), so the Material bar's switches do nothing there
        val drift = uiPreferences.appTheme.collectAsState().value.drift
        val showLibraryTab by uiPreferences.showLibraryTab.collectAsState()
        val showUpdatesTab by uiPreferences.showUpdatesTab.collectAsState()
        val showHistoryTab by uiPreferences.showHistoryTab.collectAsState()
        val showBrowseTab by uiPreferences.showBrowseTab.collectAsState()
        // the combined Recents tab's seed reads and writes this surface's own keys
        val sourcePreferences = remember { context.appGraph.raitoSourcePreferences }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_main_screen),
            preferenceItems = listOf(
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.defaultHomeTab,
                    // RK: only the tabs that are shown can be the default; one hidden in Screens order would otherwise
                    // be picked here and quietly replaced by the first tab at launch
                    entries = buildMap {
                        put("", stringResource(MR.strings.pref_default_home_screen_first))
                        if (showLibraryTab) put("library", stringResource(MR.strings.label_library))
                        if (combinedRecents) {
                            put("updates", stringResource(MR.strings.label_recents))
                        } else {
                            if (showUpdatesTab) put("updates", stringResource(MR.strings.label_recent_updates))
                            if (showHistoryTab) put("history", stringResource(MR.strings.label_recent_manga))
                        }
                        if (showBrowseTab) put("browse", stringResource(MR.strings.browse))
                    },
                    subtitleProvider = { value, entries -> entries[value] ?: entries[""] },
                    title = stringResource(MR.strings.pref_default_home_screen),
                ),
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.pref_screens_order),
                    subtitle = stringResource(MR.strings.pref_screens_order_summary),
                    onClick = { navigator.push(ScreensOrderScreen()) },
                ),
                // Updates and History as one Recents tab. Turning it on hands the combined surface the
                // filter Updates was using, once, so the feed does not quietly widen.
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.combinedRecentsTab,
                    title = stringResource(MR.strings.pref_combined_recents_tab),
                    subtitle = stringResource(MR.strings.pref_combined_recents_tab_summary),
                    onValueChanged = { enabled ->
                        if (enabled) sourcePreferences.seedRecentsSurfaceFromUpdates()
                        true
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.showUpdatesTab,
                    title = stringResource(MR.strings.pref_show_updates_tab),
                    visible = !combinedRecents,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.showHistoryTab,
                    title = stringResource(MR.strings.pref_show_history_tab),
                    visible = !combinedRecents,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.showContinueButton,
                    title = stringResource(MR.strings.pref_show_continue_button),
                    subtitle = stringResource(MR.strings.pref_show_continue_button_summary),
                    visible = !drift, // RK: Drift's island always carries Resume
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.navLabels,
                    title = stringResource(MR.strings.pref_nav_labels),
                    subtitle = stringResource(MR.strings.pref_nav_labels_summary),
                    visible = !drift,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.navLegacy,
                    title = stringResource(MR.strings.pref_nav_legacy),
                    subtitle = stringResource(MR.strings.pref_nav_legacy_summary),
                    visible = !drift,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.barBlur,
                    title = stringResource(MR.strings.pref_bar_blur),
                    subtitle = stringResource(MR.strings.pref_bar_blur_summary),
                    visible = !drift,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.navPinned,
                    title = stringResource(MR.strings.pref_nav_pinned),
                    subtitle = stringResource(MR.strings.pref_nav_pinned_summary),
                    visible = !drift,
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.exitConfirmation,
                    title = stringResource(MR.strings.pref_exit_confirmation),
                    subtitle = stringResource(MR.strings.pref_exit_confirmation_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.recentShortcuts,
                    title = stringResource(MR.strings.pref_recent_shortcuts),
                    subtitle = stringResource(MR.strings.pref_recent_shortcuts_summary),
                ),
            ),
        )
    }

    // Raito's own display rows, which DropSauce has no group for
    @Composable
    private fun getFormatsGroup(uiPreferences: UiPreferences): Preference.PreferenceGroup {
        val context = LocalContext.current
        val locale = LocalLocale.current
        val is24HourSystem = rememberIs24HourSystem()
        val now = remember { Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).toJavaLocalDateTime() }
        val dateFormat by uiPreferences.dateFormat.collectAsState()
        val formattedDateNow = remember(dateFormat) {
            UiPreferences.dateFormat(dateFormat, locale.platformLocale).format(now)
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_language_formats),
            preferenceItems = listOf(
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.tabletUiMode,
                    entries = TabletUiMode.entries.associateWith { stringResource(it.titleRes) },
                    title = stringResource(MR.strings.pref_tablet_ui_mode),
                    onValueChanged = {
                        context.toast(MR.strings.requires_app_restart)
                        true
                    },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.dateFormat,
                    entries = DateFormats.associateWith {
                        val formattedDate = UiPreferences.dateFormat(it, locale.platformLocale).format(now)
                        "${it.ifEmpty { stringResource(MR.strings.label_default) }} ($formattedDate)"
                    },
                    title = stringResource(MR.strings.pref_date_format),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.timeFormat,
                    entries = TimeFormat.entries.associateWith {
                        val formattedTime = UiPreferences.timeFormat(it, locale.platformLocale, is24HourSystem).format(now)
                        "${stringResource(it.titleRes)} ($formattedTime)"
                    },
                    title = stringResource(MR.strings.pref_time_format),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.relativeTime,
                    title = stringResource(MR.strings.pref_relative_format),
                    subtitle = stringResource(
                        MR.strings.pref_relative_format_summary,
                        stringResource(MR.strings.relative_time_today),
                        formattedDateNow,
                    ),
                ),
            ),
        )
    }
    // RK <--
}

// RK --> DropSauce's list-mode drawings: covers as blocks, text as bars (it draws four modes, Raito has five)
private fun libraryModePreview(mode: tachiyomi.domain.library.model.LibraryDisplayMode): PreviewDrawing = { palette ->
    val cover = palette.accent.copy(alpha = 0.75f)
    val line = palette.page
    val faint = palette.page.copy(alpha = palette.page.alpha * 0.6f)
    when (mode) {
        tachiyomi.domain.library.model.LibraryDisplayMode.List -> repeat(4) { i ->
            val y = 0.15f + i * 0.19f
            previewBlock(cover, 0.14f, y, 0.15f, 0.13f)
            previewBlock(line, 0.36f, y + 0.04f, 0.48f, 0.05f)
        }
        tachiyomi.domain.library.model.LibraryDisplayMode.ComfortableGrid -> repeat(4) { i ->
            val x = 0.14f + (i % 2) * 0.39f
            val y = 0.12f + (i / 2) * 0.41f
            previewBlock(cover, x, y, 0.33f, 0.27f)
            previewBlock(line, x, y + 0.3f, 0.24f, 0.04f)
        }
        tachiyomi.domain.library.model.LibraryDisplayMode.ComfortableGridPanorama -> repeat(3) { i ->
            val y = 0.12f + i * 0.28f
            previewBlock(cover, 0.14f, y, 0.72f, 0.16f)
            previewBlock(faint, 0.14f, y + 0.18f, 0.4f, 0.04f)
        }
        tachiyomi.domain.library.model.LibraryDisplayMode.CompactGrid -> repeat(4) { i ->
            val x = 0.14f + (i % 2) * 0.39f
            val y = 0.12f + (i / 2) * 0.41f
            previewBlock(cover, x, y, 0.33f, 0.36f)
            previewBlock(line, x + 0.03f, y + 0.26f, 0.2f, 0.04f)
        }
        tachiyomi.domain.library.model.LibraryDisplayMode.CoverOnlyGrid -> repeat(4) { i ->
            previewBlock(cover, 0.14f + (i % 2) * 0.39f, 0.12f + (i / 2) * 0.4f, 0.33f, 0.36f)
        }
    }
}
// RK <--

private val DateFormats = listOf(
    "", // Default
    "MM/dd/yy",
    "dd/MM/yy",
    "yyyy-MM-dd",
    "dd MMM yyyy",
    "MMM dd, yyyy",
)
