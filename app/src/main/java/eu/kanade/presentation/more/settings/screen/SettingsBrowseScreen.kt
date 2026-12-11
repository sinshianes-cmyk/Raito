package eu.kanade.presentation.more.settings.screen

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.base.BasePreferences
import eu.kanade.presentation.components.AlertDialog
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.tachiyomi.source.AndroidSourceManager
import eu.kanade.tachiyomi.ui.home.HomeScreen
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.authenticate
import eu.kanade.tachiyomi.util.system.isShizukuInstalled
import kotlinx.coroutines.launch
import mihon.app.di.appGraph
import mihon.domain.extension.model.ContentWarning
import raito.presentation.browse.repos.RepositoriesScreen
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState as collectPreferenceAsState

object SettingsBrowseScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.label_extensions // RK: DropSauce's Extensions screen, merged with Browse's source settings

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow

        val sourcePreferences = remember { context.appGraph.sourcePreferences }
        // RK: the adult-sources gate, moved here from Advanced so it sits above the settings group it
        // reveals rather than making one appear on a screen the user is not looking at.
        val exhPreferences = remember { context.appGraph.exhPreferences }
        val getExtensionStoreCountAsFlow = remember { context.appGraph.getExtensionStoreCountAsFlow }
        // RK: the Repos screen holds LN plugin repos too, so its row counts them.
        val novelPreferences = remember { context.appGraph.novelPreferences }
        // RK --> the Feed tab's own switches, which the rest of its group hangs off
        val raitoSourcePreferences = remember { context.appGraph.raitoSourcePreferences }
        val showFeedTab by raitoSourcePreferences.showFeedTab.changes()
            .collectAsState(raitoSourcePreferences.showFeedTab.get())
        // RK <--

        val adultSourcesEnabled by exhPreferences.isHentaiEnabled().changes()
            .collectAsState(exhPreferences.isHentaiEnabled().get())
        // RK --> the delegated-sources switch, which also decides whether MangaDex's settings exist
        val delegateSourcePreferences = remember { context.appGraph.delegateSourcePreferences }
        val delegateSources by delegateSourcePreferences.delegateSources().changes()
            .collectAsState(delegateSourcePreferences.delegateSources().get())
        // RK <--

        // RK: resolved once per delegated-sources flip, since the gate awaits the extension scan.
        val mangaDexEnabled by produceState(initialValue = false, delegateSources) {
            value = SettingsMangaDexScreen.isEnabled()
        }

        // RK: page previews are a source capability (a few sources implement PagePreviewSource), so the
        // row lives with sources rather than with the app-wide look in Appearance.
        val uiPreferences = remember { context.appGraph.uiPreferences }

        // RK --> DropSauce's Extensions screen: the installer choice (Private and Shizuku included) lives here,
        // moved from Advanced, and decides whether the auto-update row can apply.
        val uriHandler = LocalUriHandler.current
        val extensionInstallerPref = remember { context.appGraph.basePreferences.extensionInstaller }
        val extensionInstaller by extensionInstallerPref.collectPreferenceAsState()
        val trustExtension = remember { context.appGraph.trustExtension }
        var shizukuMissing by rememberSaveable { mutableStateOf(false) }
        if (shizukuMissing) {
            val dismiss = { shizukuMissing = false }
            AlertDialog(
                onDismissRequest = dismiss,
                title = { Text(text = stringResource(MR.strings.ext_installer_shizuku)) },
                text = { Text(text = stringResource(MR.strings.ext_installer_shizuku_unavailable_dialog)) },
                dismissButton = {
                    TextButton(onClick = dismiss) { Text(text = stringResource(MR.strings.action_cancel)) }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            dismiss()
                            uriHandler.openUri("https://shizuku.rikka.app/download")
                        },
                    ) { Text(text = stringResource(MR.strings.action_ok)) }
                },
            )
        }
        val exploreLayout by raitoSourcePreferences.exploreLayout.collectPreferenceAsState()
        // RK: Drift's Browse is always its tile grid, so the grid/list switch and the per-row count are Material-only
        val driftTheme = androidx.compose.ui.platform.LocalContext.current.appGraph.uiPreferences.appTheme
            .collectPreferenceAsState().value.drift
        // RK <--

        val reposCount by getExtensionStoreCountAsFlow().collectAsState(0)
        val novelRepoUrls by novelPreferences.addedRepoUrls().changes()
            .collectAsState(novelPreferences.addedRepoUrls().get())

        return listOfNotNull(
            // RK --> DropSauce's Catalog group: open the catalog, stores, and how extensions are installed
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_extensions_catalog),
                preferenceItems = listOf(
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.pref_manage_extensions),
                        subtitle = stringResource(MR.strings.pref_manage_extensions_summary),
                        onClick = {
                            navigator.popUntilRoot()
                            // the activity's scope, because this screen's own is gone once it is popped
                            (context as? FragmentActivity)?.lifecycleScope?.launch {
                                HomeScreen.openTab(HomeScreen.Tab.Browse(toExtensions = true))
                            }
                        },
                    ),
                    // one Repos screen for extension stores and LN plugin repos, so one count of both
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.repos),
                        subtitle = (reposCount.toInt() + novelRepoUrls.size).let {
                            pluralStringResource(MR.plurals.repo_count, it, it)
                        },
                        onClick = { navigator.push(RepositoriesScreen()) },
                    ),
                    // DropSauce's Private and Shizuku switches are two of this list's choices
                    Preference.PreferenceItem.ListPreference(
                        preference = extensionInstallerPref,
                        entries = extensionInstallerPref.entries
                            .associateWith { stringResource(it.titleRes) },
                        title = stringResource(MR.strings.ext_installer_pref),
                        onValueChanged = {
                            if (it == BasePreferences.ExtensionInstaller.SHIZUKU && !context.isShizukuInstalled) {
                                shizukuMissing = true
                                false
                            } else {
                                true
                            }
                        },
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.pref_migrate_extensions),
                        subtitle = stringResource(MR.strings.pref_migrate_extensions_summary),
                        onClick = { navigator.push(raito.presentation.migrate.flow.MigrateExtensionsScreen()) },
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.pref_test_extensions),
                        onClick = { navigator.push(raito.presentation.browse.extension.ExtensionTestScreen()) },
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(MR.strings.ext_revoke_trust),
                        onClick = { trustExtension.revokeAll() },
                    ),
                ),
            ),
            // DropSauce's Appearance group. Its Chips layout has no counterpart, so the choice is Raito's
            // grid or list, and the per-row count is the Explore page's own.
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_extensions_layout),
                visible = !driftTheme,
                preferenceItems = listOf(
                    Preference.PreferenceItem.ListPreference(
                        preference = raitoSourcePreferences.sourcesSortOrder,
                        entries = mapOf(
                            raito.domain.source.SourcesSortOrder.ALPHABETIC to stringResource(MR.strings.sort_by_name),
                            raito.domain.source.SourcesSortOrder.LAST_USED to stringResource(MR.strings.sort_last_used),
                        ),
                        title = stringResource(MR.strings.action_sort),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = raitoSourcePreferences.exploreLayout,
                        entries = mapOf(
                            raito.domain.source.ExtensionLayout.CHIPS to stringResource(MR.strings.layout_chips),
                            raito.domain.source.ExtensionLayout.GRID to stringResource(MR.strings.layout_grid),
                            raito.domain.source.ExtensionLayout.LIST to stringResource(MR.strings.action_display_list),
                        ),
                        title = stringResource(MR.strings.pref_extensions_layout),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = raitoSourcePreferences.exploreGridColumns,
                        entries = listOf(3, 4, 5).associateWith { it.toString() },
                        title = stringResource(MR.strings.pref_extensions_per_row),
                        visible = exploreLayout == raito.domain.source.ExtensionLayout.GRID,
                    ),
                ),
            ),
            // DropSauce's Filter group, merged with Raito's content warnings: "Show extensions" is the
            // allowed-warnings list, and the default browse sort is the Latest-first switch.
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_category_extensions),
                preferenceItems = listOf(
                    Preference.PreferenceItem.MultiSelectListPreference(
                        preference = sourcePreferences.enabledContentWarnings,
                        entries = mapOf(
                            ContentWarning.SAFE to stringResource(MR.strings.ext_content_warning_safe),
                            ContentWarning.MIXED to stringResource(MR.strings.ext_content_warning_mixed),
                            ContentWarning.NSFW to stringResource(MR.strings.ext_content_warning_nsfw),
                        ),
                        title = stringResource(MR.strings.pref_allowed_content_warnings),
                        subtitleProvider = { value, entries ->
                            remember(value, entries) {
                                entries.filterKeys { it in value }.values.joinToString()
                            }
                                .takeUnless { it.isBlank() }
                                ?: stringResource(MR.strings.none)
                        },
                        onValueChanged = { newValue ->
                            val added = newValue - sourcePreferences.enabledContentWarnings.get()
                            if (added.any { it != ContentWarning.SAFE }) {
                                (context as FragmentActivity).authenticate(
                                    title = context.stringResource(MR.strings.pref_allowed_content_warnings),
                                )
                            } else {
                                true
                            }
                        },
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.applyContentWarningsToInstalled,
                        title = stringResource(MR.strings.pref_apply_content_warnings_to_installed),
                        subtitle = stringResource(MR.strings.pref_apply_content_warnings_to_installed_summary),
                        onValueChanged = { newValue ->
                            if (newValue) {
                                true
                            } else {
                                (context as FragmentActivity).authenticate(
                                    title = context.stringResource(
                                        MR.strings.pref_apply_content_warnings_to_installed,
                                    ),
                                )
                            }
                        },
                    ),
                    // the built-in adult sources gate, in the group that decides which extensions load
                    Preference.PreferenceItem.SwitchPreference(
                        preference = exhPreferences.isHentaiEnabled(),
                        title = stringResource(MR.strings.pref_enable_adult_sources),
                        subtitle = stringResource(MR.strings.pref_enable_adult_sources_summary),
                    ),
                    // Komikku's delegated-sources switch, beside the gate for the same subsystem
                    Preference.PreferenceItem.SwitchPreference(
                        preference = delegateSourcePreferences.delegateSources(),
                        title = stringResource(MR.strings.toggle_delegated_sources),
                        subtitle = stringResource(
                            MR.strings.toggle_delegated_sources_summary,
                            stringResource(MR.strings.app_name),
                            AndroidSourceManager.DELEGATED_SOURCE_NAMES.joinToString(),
                        ),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = raitoSourcePreferences.defaultListingLatest,
                        entries = mapOf(
                            false to stringResource(MR.strings.popular),
                            true to stringResource(MR.strings.latest),
                        ),
                        title = stringResource(MR.strings.pref_default_browse_order),
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = raitoSourcePreferences.nsfwIncognito,
                        entries = mapOf(
                            raito.domain.source.NsfwIncognito.ENABLED to stringResource(MR.strings.action_enable),
                            raito.domain.source.NsfwIncognito.ASK to stringResource(MR.strings.ask_every_time),
                            raito.domain.source.NsfwIncognito.DISABLED to stringResource(MR.strings.action_disable),
                        ),
                        title = stringResource(MR.strings.pref_incognito_nsfw),
                    ),
                    Preference.PreferenceItem.InfoPreference(stringResource(MR.strings.content_warnings_info)),
                ),
            ),
            // DropSauce's Auto update group. Notifications were already Raito's row; auto-update installs
            // by itself only where the installer can do it silently, so it shows for Shizuku and Private.
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_extensions_updates),
                preferenceItems = listOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.notifyExtensionUpdates,
                        title = stringResource(MR.strings.pref_notify_extension_updates),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.autoUpdateExtensions,
                        title = stringResource(MR.strings.pref_auto_update_extensions),
                        subtitle = stringResource(MR.strings.pref_auto_update_extensions_summary),
                        visible = extensionInstaller == BasePreferences.ExtensionInstaller.SHIZUKU ||
                            extensionInstaller == BasePreferences.ExtensionInstaller.PRIVATE,
                    ),
                ),
            ),
            // Raito's own source rows, which DropSauce has no group for
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.label_sources),
                preferenceItems = listOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.hideInLibraryItems,
                        title = stringResource(MR.strings.pref_hide_in_library_items),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = raitoSourcePreferences.hideSourceLatestButton,
                        title = stringResource(MR.strings.pref_hide_source_latest_button),
                        subtitle = stringResource(MR.strings.pref_hide_source_latest_button_summary),
                    ),
                    // page previews are a source capability, so the row lives with sources
                    Preference.PreferenceItem.SliderPreference(
                        preference = uiPreferences.previewsRowCount,
                        valueRange = 0..10,
                        title = stringResource(MR.strings.pref_previews_row_count),
                        subtitle = stringResource(MR.strings.pref_previews_row_count_summary),
                    ),
                ),
            ),
            // the Feed tab is Raito's, and every switch here is off by default
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.label_feed),
                preferenceItems = listOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = raitoSourcePreferences.showFeedTab,
                        title = stringResource(MR.strings.pref_show_feed_tab),
                        subtitle = stringResource(MR.strings.pref_show_feed_tab_summary),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = raitoSourcePreferences.feedTabInFront,
                        title = stringResource(MR.strings.pref_feed_tab_first),
                        subtitle = stringResource(MR.strings.pref_feed_tab_first_summary),
                        visible = showFeedTab,
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = raitoSourcePreferences.hideInLibraryFeedItems,
                        title = stringResource(MR.strings.pref_hide_in_library_items),
                        visible = showFeedTab,
                    ),
                ),
            ),
            // RK <--
            // settings owned by the app rather than by an installed extension; the group disappears
            // entirely when neither source is on, which is why it is built conditionally
            getSourceSettingsGroup(navigator, adultSourcesEnabled, mangaDexEnabled),
            // RK: Recommendations moved to Services, next to Suggestions and Tracking
        )
    }

    @Composable
    private fun getSourceSettingsGroup(
        navigator: Navigator,
        adultSourcesEnabled: Boolean,
        mangaDexEnabled: Boolean,
    ): Preference.PreferenceGroup? {
        val rows = listOfNotNull(
            // Both gates are passed in as observed state: isEnabled() is a one-shot read, so the first
            // row would not appear until the screen was recreated, even though the switch that reveals
            // it is right above.
            Preference.PreferenceItem.TextPreference(
                title = stringResource(MR.strings.pref_category_eh),
                subtitle = stringResource(MR.strings.pref_ehentai_summary),
                onClick = { navigator.push(SettingsEhScreen) },
            ).takeIf { adultSourcesEnabled },
            Preference.PreferenceItem.TextPreference(
                title = stringResource(MR.strings.pref_category_mangadex),
                subtitle = stringResource(MR.strings.pref_mangadex_summary),
                onClick = { navigator.push(SettingsMangaDexScreen) },
            ).takeIf { mangaDexEnabled },
        )
        return if (rows.isEmpty()) {
            null
        } else {
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.source_settings),
                preferenceItems = rows,
            )
        }
    }
}
