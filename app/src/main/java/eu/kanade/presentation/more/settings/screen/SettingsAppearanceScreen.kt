package eu.kanade.presentation.more.settings.screen

import android.app.Activity
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.core.app.ActivityCompat
import androidx.fragment.app.FragmentActivity
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.materialkolor.PaletteStyle
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.TabletUiMode
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.domain.ui.model.TimeFormat
import eu.kanade.domain.ui.model.setAppCompatDelegateThemeMode
import eu.kanade.presentation.components.AlertDialog
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.appearance.AppLanguageScreen
import eu.kanade.presentation.more.settings.screen.appearance.ScreensOrderScreen
import eu.kanade.presentation.more.settings.widget.AppIconPreferenceWidget
import eu.kanade.presentation.more.settings.widget.AppThemeModePreferenceWidget
import eu.kanade.presentation.more.settings.widget.AppThemePreferenceWidget
import eu.kanade.presentation.more.settings.widget.PreviewDrawing
import eu.kanade.presentation.more.settings.widget.previewBlock
import eu.kanade.presentation.util.rememberIs24HourSystem
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.ui.base.delegate.SecureActivityDelegate
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.authenticate
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.isAuthenticationSupported
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toLocalDateTime
import mihon.app.di.appGraph
import raito.domain.category.seedRecentsSurfaceFromUpdates
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import kotlin.math.roundToInt
import kotlin.time.Clock

object SettingsAppearanceScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_category_appearance

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val uiPreferences = remember { context.appGraph.uiPreferences }

        // RK: DropSauce's Appearance layout: Theme, list, Details, Main screen, then Privacy. Rows DropSauce
        // does not have sit in Raito's own groups at the end.
        return listOf(
            getThemeGroup(uiPreferences = uiPreferences),
            getLibraryListGroup(),
            getDetailsGroup(uiPreferences = uiPreferences),
            getMainScreenGroup(uiPreferences = uiPreferences),
            getPrivacyGroup(),
            getRaitoGroup(uiPreferences = uiPreferences),
            getFormatsGroup(uiPreferences = uiPreferences),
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
                        tachiyomi.domain.library.model.LibraryDisplayMode.DetailedList to
                            stringResource(MR.strings.action_display_detailed_list),
                        tachiyomi.domain.library.model.LibraryDisplayMode.CoverOnlyGrid to
                            stringResource(MR.strings.action_display_cover_only_grid),
                    ),
                    title = stringResource(MR.strings.action_display_mode),
                    preview = ::libraryModePreview,
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = libraryPreferences.portraitColumns,
                    title = stringResource(MR.strings.pref_grid_size),
                    valueRange = 0..10,
                    valueText = columnsText,
                    // one size for both orientations: landscape gets as many more columns as the screen is wider
                    onValueChanged = { columns ->
                        val metrics = context.resources.displayMetrics
                        val ratio = maxOf(metrics.widthPixels, metrics.heightPixels).toFloat() /
                            minOf(metrics.widthPixels, metrics.heightPixels)
                        libraryPreferences.landscapeColumns.set((columns * ratio).roundToInt().coerceAtMost(10))
                        true
                    },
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
                Preference.PreferenceItem.ListPreference(
                    preference = raitoLibraryPreferences.progressBadge,
                    entries = raito.domain.library.LibraryProgressMode.entries
                        .associateWith { stringResource(it.titleRes) },
                    title = stringResource(MR.strings.action_display_progress_badge),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.browseLibraryBadge,
                    title = stringResource(MR.strings.pref_badge_in_library),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = libraryPreferences.downloadBadge,
                    title = stringResource(MR.strings.action_display_download_badge),
                ),
            ),
        )
    }

    @Composable
    private fun getPrivacyGroup(): Preference.PreferenceGroup {
        val context = LocalContext.current
        val securityPreferences = remember { context.appGraph.securityPreferences }
        val authSupported = remember { context.isAuthenticationSupported() }
        val useAuth by securityPreferences.useAuthenticator.collectAsState()
        val lockAfter by securityPreferences.lockAppAfter.collectAsState()
        val unlockTitle = stringResource(MR.strings.pref_require_unlock)

        var chooseMethod by remember { mutableStateOf(false) }
        var setPin by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        if (chooseMethod) {
            AlertDialog(
                onDismissRequest = { chooseMethod = false },
                title = { Text(unlockTitle) },
                text = {
                    Column {
                        TextButton(
                            enabled = authSupported,
                            onClick = {
                                chooseMethod = false
                                scope.launch {
                                    val ok = (context as FragmentActivity).authenticate(title = unlockTitle)
                                    if (ok) {
                                        securityPreferences.clearPin()
                                        SecureActivityDelegate.unlock()
                                        securityPreferences.useAuthenticator.set(true)
                                    }
                                }
                            },
                        ) {
                            Text(stringResource(MR.strings.lock_with_biometrics))
                        }
                        TextButton(
                            onClick = {
                                chooseMethod = false
                                setPin = true
                            },
                        ) {
                            Text(stringResource(MR.strings.pin_set))
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { chooseMethod = false }) {
                        Text(stringResource(MR.strings.action_cancel))
                    }
                },
            )
        }
        if (setPin) {
            raito.presentation.security.SetPinDialog(
                onConfirm = { pin ->
                    securityPreferences.setPin(pin)
                    SecureActivityDelegate.unlock()
                    securityPreferences.useAuthenticator.set(true)
                    setPin = false
                },
                onDismissRequest = { setPin = false },
            )
        }

        // a value picked before this list (2 or 10 minutes, never) stays listed until it is changed
        val lockValues = listOf(0, SecurityPreferences.LOCK_AFTER_10_SECONDS, 1, 5)
            .let { if (lockAfter in it) it else it + lockAfter }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_privacy_short),
            preferenceItems = listOf(
                Preference.PreferenceItem.SwitchPreference(
                    preference = securityPreferences.useAuthenticator,
                    title = unlockTitle,
                    subtitle = stringResource(MR.strings.pref_require_unlock_summary),
                    onValueChanged = { enable ->
                        when {
                            enable -> {
                                chooseMethod = true
                                false // set once a method is confirmed
                            }
                            securityPreferences.hasPin() -> {
                                securityPreferences.clearPin()
                                true
                            }
                            else -> (context as FragmentActivity).authenticate(title = unlockTitle)
                        }
                    },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = securityPreferences.lockAppAfter,
                    entries = lockValues.associateWith {
                        when (it) {
                            -1 -> stringResource(MR.strings.lock_never)
                            0 -> stringResource(MR.strings.lock_always)
                            SecurityPreferences.LOCK_AFTER_10_SECONDS ->
                                stringResource(MR.strings.lock_after_10_seconds)
                            else -> pluralStringResource(MR.plurals.lock_after_mins, count = it, it)
                        }
                    },
                    title = stringResource(MR.strings.lock_when_idle),
                    visible = useAuth,
                    onValueChanged = {
                        (context as FragmentActivity).authenticate(
                            title = context.stringResource(MR.strings.lock_when_idle),
                        )
                    },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = securityPreferences.secureScreen,
                    // DropSauce's order: allow, block adult, block incognito, block all
                    entries = listOf(
                        SecurityPreferences.SecureScreenMode.NEVER,
                        SecurityPreferences.SecureScreenMode.NSFW,
                        SecurityPreferences.SecureScreenMode.INCOGNITO,
                        SecurityPreferences.SecureScreenMode.ALWAYS,
                    ).associateWith { stringResource(it.titleRes) },
                    title = stringResource(MR.strings.secure_screen),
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

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_theme),
            preferenceItems = listOf(
                Preference.PreferenceItem.CustomPreference(
                    title = stringResource(MR.strings.pref_app_theme),
                ) {
                    Column {
                        AppThemeModePreferenceWidget(
                            value = themeMode,
                            amoled = amoled,
                            onItemClick = { mode, black ->
                                val blackChanged = black != amoled
                                amoledPref.set(black)
                                themeModePref.set(mode)
                                setAppCompatDelegateThemeMode(mode)
                                if (blackChanged) (context as? Activity)?.let { ActivityCompat.recreate(it) }
                            },
                        )

                        AppThemePreferenceWidget(
                            value = appTheme,
                            amoled = amoled,
                            onItemClick = {
                                appThemePref.set(it)
                                // RK: the theme-matched app icon follows the theme
                                eu.kanade.tachiyomi.util.system.AppIconManager.apply(
                                    context,
                                    uiPreferences.appIcon.get(),
                                    it,
                                    eu.kanade.tachiyomi.util.system.AppIconManager.look(themeMode, amoled),
                                )
                            },
                        )
                    }
                },
                // RK -->
                Preference.PreferenceItem.CustomPreference(
                    title = stringResource(MR.strings.pref_app_icon),
                ) {
                    val appIcon by uiPreferences.appIcon.collectAsState()
                    val look = eu.kanade.tachiyomi.util.system.AppIconManager.look(themeMode, amoled)
                    AppIconPreferenceWidget(
                        value = appIcon,
                        theme = appTheme,
                        look = look,
                        onItemClick = {
                            uiPreferences.appIcon.set(it)
                            eu.kanade.tachiyomi.util.system.AppIconManager.apply(context, it, appTheme, look)
                        },
                    )
                },
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.pref_app_language),
                    onClick = { navigator.push(AppLanguageScreen()) },
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = uiPreferences.uiScale,
                    title = stringResource(MR.strings.pref_ui_scale),
                    valueRange = 80..120 step 10,
                    valueText = { "$it%" },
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
            ),
        )
    }

    // RK --> DropSauce's Details group
    @Composable
    private fun getDetailsGroup(uiPreferences: UiPreferences): Preference.PreferenceGroup {
        val backdrop by uiPreferences.detailsBackdrop.collectAsState()
        val pagesTab by uiPreferences.pagesTab.collectAsState()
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
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.pagesTab,
                    title = stringResource(MR.strings.pref_pages_tab),
                    subtitle = stringResource(MR.strings.pref_pages_tab_summary),
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.detailsTab,
                    entries = mapOf(
                        -1 to stringResource(MR.strings.details_tab_last_used),
                        0 to stringResource(MR.strings.chapters),
                        1 to stringResource(MR.strings.details_tab_pages),
                        2 to stringResource(MR.strings.label_bookmarks),
                    ),
                    title = stringResource(MR.strings.pref_default_tab),
                    visible = pagesTab,
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.detailsStyle,
                    entries = eu.kanade.domain.ui.model.DetailsStyle.entries
                        .associateWith { stringResource(it.titleRes) },
                    title = stringResource(MR.strings.pref_details_style),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.detailsBackdrop,
                    title = stringResource(MR.strings.pref_details_backdrop),
                    subtitle = stringResource(MR.strings.pref_details_backdrop_summary),
                ),
                Preference.PreferenceItem.SliderPreference(
                    preference = uiPreferences.detailsBackdropBlur,
                    title = stringResource(MR.strings.pref_details_backdrop_blur),
                    valueRange = 0..2,
                    valueText = {
                        stringResource(
                            when (it) {
                                0 -> MR.strings.backdrop_blur_none
                                1 -> MR.strings.backdrop_blur_light
                                else -> MR.strings.label_default
                            },
                        )
                    },
                    visible = backdrop,
                ),
            ),
        )
    }

    // DropSauce's Main screen group: what the navigation shows and how it behaves
    @Composable
    private fun getMainScreenGroup(uiPreferences: UiPreferences): Preference.PreferenceGroup {
        val navigator = LocalNavigator.currentOrThrow
        val combinedRecents by uiPreferences.combinedRecentsTab.collectAsState()
        // RK: Drift replaces the whole shell (its own pager, glass bar and island), so the Material bar's switches do nothing there
        val drift = uiPreferences.appTheme.collectAsState().value.drift
        val showLibraryTab by uiPreferences.showLibraryTab.collectAsState()
        val showUpdatesTab by uiPreferences.showUpdatesTab.collectAsState()
        val showHistoryTab by uiPreferences.showHistoryTab.collectAsState()
        val showBrowseTab by uiPreferences.showBrowseTab.collectAsState()
        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_main_screen),
            preferenceItems = listOf(
                Preference.PreferenceItem.MultiSelectListPreference(
                    preference = uiPreferences.searchSuggestions,
                    entries = eu.kanade.domain.ui.model.SearchSuggestionType.entries
                        .associate { it.name to stringResource(it.titleRes) },
                    title = stringResource(MR.strings.pref_search_suggestions),
                ),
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

    // Raito's own theme and tab rows, which DropSauce does not have
    @Composable
    private fun getRaitoGroup(uiPreferences: UiPreferences): Preference.PreferenceGroup {
        val context = LocalContext.current
        val appTheme by uiPreferences.appTheme.collectAsState()
        val themeCoverBased by uiPreferences.themeCoverBased.collectAsState()
        val grainEnabled by uiPreferences.driftGrainEnabled.collectAsState()
        val combinedRecents by uiPreferences.combinedRecentsTab.collectAsState()
        // the combined Recents tab's seed reads and writes this surface's own keys
        val sourcePreferences = remember { context.appGraph.raitoSourcePreferences }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_raito_extras),
            preferenceItems = listOf(
                // RK -->
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.themeCoverBased,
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
        tachiyomi.domain.library.model.LibraryDisplayMode.DetailedList -> repeat(3) { i ->
            val y = 0.12f + i * 0.28f
            previewBlock(cover, 0.14f, y, 0.18f, 0.22f)
            previewBlock(line, 0.38f, y + 0.04f, 0.46f, 0.05f)
            previewBlock(faint, 0.38f, y + 0.13f, 0.32f, 0.04f)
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
