package raito.data.backup

import tachiyomi.core.common.preference.getAndSet
import dev.zacsweers.metro.Inject
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.data.backup.models.BackupExtension
import eu.kanade.tachiyomi.data.backup.models.PreferenceValue
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstallStep
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import mihon.data.extension.service.ExtensionStoreService
import mihon.domain.extension.repository.ExtensionStoreRepository
import raito.domain.source.RaitoSourcePreferences
import raito.novel.install.LnPluginInstaller
import raito.novel.registry.LnRegistryEntry
import raito.novel.registry.LnRepoRegistries
import raito.novel.registry.toMetadata
import raito.util.runCatchingCancellable
import tachiyomi.core.common.util.system.logcat

/**
 * After a restore, adds the backup repos the user trusted and installs the backup's apps and plugins this
 * device lacks from the repos now on it, one at a time through the normal installers. A repo is added as
 * the Add repo button adds one, read live, and only while it still signs with the key the user saw.
 */
@Inject
class RestoreExtensionInstaller(
    private val sources: RestoreInstallSources,
    private val storeService: ExtensionStoreService,
    private val storeRepository: ExtensionStoreRepository,
    private val pluginRepos: LnRepoRegistries,
    private val extensionManager: ExtensionManager,
    private val pluginInstaller: LnPluginInstaller,
    private val sourcePreferences: SourcePreferences,
    private val raitoSourcePreferences: RaitoSourcePreferences,
) {

    /** Returns a line for the restore log per trusted repo that could not be added. */
    suspend fun addTrusted(approved: ApprovedRepos): List<String> {
        val failed = mutableListOf<String>()
        approved.apps.forEach { (url, key) ->
            val live = storeService.fetch(url).getOrNull()
            when {
                live == null -> failed += "Repo not added (unreachable): $url"
                live.signingKey != key -> failed += "Repo not added (signing key changed): $url"
                else -> storeRepository.upsert(live)
            }
        }
        approved.plugins.forEach { url ->
            pluginRepos.add(url).onFailure { failed += "Repo not added (unreachable): $url" }
        }
        return failed
    }

    /** Returns each of the backup's missing apps and plugins that did not come back, with why. */
    suspend fun install(apps: List<BackupExtension>, preferences: Map<String, PreferenceValue>): List<NotInstalled> {
        restorePins(apps)
        val missing = sources.missing(apps, preferences)
        if (missing.isEmpty()) return emptyList()
        val listings = sources.device()
        // Apps the backup had in the sandbox go back there, whatever installer this device is set to
        val sandboxed = apps.filter { it.isPrivate }.mapTo(HashSet()) { it.pkgName }
        return missing.mapNotNull { item ->
            val reason = when (item) {
                is RestoreItem.App -> listings.find(item)?.let { install(it, item.pkgName in sandboxed) }
                is RestoreItem.Plugin -> listings.find(item)?.let { install(it) }
            } ?: Reason.NotListed
            NotInstalled(listings.nameOf(item), reason).takeUnless { reason == Reason.Installed }
        }
    }

    /** Pins the sources the backup had pinned, added to the pins this device has. Needs no install. */
    private fun restorePins(apps: List<BackupExtension>) {
        val (manga, novel) = apps
            .filter { it.pinnedSources.isNotEmpty() }
            .partition { Extension.Kind.fromIndex(it.pkgName) == Extension.Kind.MANGA }
        val mangaIds = manga.flatMap { it.pinnedSources }.toSet()
        val novelIds = novel.flatMap { it.pinnedSources }.toSet()
        if (mangaIds.isNotEmpty()) sourcePreferences.pinnedSources.getAndSet { it + mangaIds }
        if (novelIds.isNotEmpty()) raitoSourcePreferences.pinnedNovelSources.getAndSet { it + novelIds }
    }

    private suspend fun install(extension: Extension.Available, sandbox: Boolean = false): Reason {
        val step = runCatchingCancellable {
            // Bounded so one slow download or an unanswered prompt can't stall the whole restore.
            withTimeoutOrNull(INSTALL_TIMEOUT_MS) {
                val install = if (sandbox) {
                    extensionManager.installExtensionPrivately(extension)
                } else {
                    extensionManager.installExtension(extension)
                }
                install.first { it.isCompleted() }
            }
        }.getOrElse {
            logcat(LogPriority.WARN, it) { "Extension restore failed: ${extension.pkgName}" }
            return Reason.InstallFailed
        }
        return when (step) {
            null -> Reason.TimedOut
            InstallStep.Installed -> Reason.Installed
            // The installer reports a dismissed prompt or a cancelled queue entry as Idle.
            InstallStep.Idle -> Reason.InstallCancelled
            else -> Reason.InstallFailed
        }
    }

    private suspend fun install(entry: LnRegistryEntry): Reason =
        runCatchingCancellable { pluginInstaller.installFromUrl(entry.url, entry.toMetadata()) }.fold(
            onSuccess = { Reason.Installed },
            onFailure = {
                logcat(LogPriority.WARN, it) { "Plugin restore failed: ${entry.url}" }
                Reason.InstallFailed
            },
        )

    data class NotInstalled(val name: String, val reason: Reason)

    enum class Reason(val label: String) {
        Installed("installed"),
        NotListed("in no trusted repo"),
        InstallFailed("install failed"),
        InstallCancelled("install cancelled"),
        TimedOut("install timed out"),
    }

    private companion object {
        const val INSTALL_TIMEOUT_MS = 90_000L
    }
}
