package raito.data.extension

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.domain.base.BasePreferences
import eu.kanade.tachiyomi.extension.ExtensionManager
import eu.kanade.tachiyomi.extension.model.Extension
import eu.kanade.tachiyomi.extension.model.InstallStep
import eu.kanade.tachiyomi.util.system.isPackageInstalled
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import mihon.core.metro.AppCoroutineScope
import raito.util.runCatchingCancellable
import tachiyomi.core.common.util.system.logcat
import kotlin.time.Duration.Companion.minutes

/**
 * Moves every system-installed extension into the app's sandbox. Each one is installed into the sandbox
 * first, so nothing is removed that could not be brought back, and only then is the system copy
 * uninstalled. The uninstalls run as a queue: the next system uninstall prompt opens only after the
 * previous one was confirmed or dismissed, so there is never a pile of prompts open at once.
 */
@Inject
@SingleIn(AppScope::class)
class SandboxMigrator(
    @AppCoroutineScope private val scope: CoroutineScope,
    private val context: Context,
    private val extensionManager: ExtensionManager,
    private val basePreferences: BasePreferences,
) {

    enum class Phase { Preparing, Installing, Uninstalling }

    data class State(
        val total: Int = 0,
        val done: Int = 0,
        val current: String? = null,
        val phase: Phase = Phase.Preparing,
        /** Extensions left as they were, with no store listing or because the uninstall was dismissed. */
        val skipped: List<String> = emptyList(),
        val failed: List<String> = emptyList(),
        val finished: Boolean = false,
    )

    private val _state = MutableStateFlow<State?>(null)
    val state: StateFlow<State?> = _state.asStateFlow()

    private var job: Job? = null

    fun start() {
        if (job?.isActive == true) return
        _state.value = State()
        job = scope.launch { run() }
    }

    fun cancel() {
        job?.cancel()
    }

    /** Clears a finished run's summary. */
    fun dismiss() {
        if (job?.isActive != true) _state.value = null
    }

    private suspend fun run() {
        try {
            val candidates = (
                extensionManager.getLoadedExtensions() +
                    extensionManager.getNotLoadedExtensions() +
                    extensionManager.getLoadedNovelExtensions() +
                    extensionManager.getNotLoadedNovelExtensions()
                )
                .filter { it.isShared && context.isPackageInstalled(it.pkgName) }
                .distinctBy { it.pkgName }
            _state.update { it?.copy(total = candidates.size) }
            // Later installs and updates go to the sandbox too
            basePreferences.extensionInstaller.set(BasePreferences.ExtensionInstaller.PRIVATE)

            for (extension in candidates) {
                currentCoroutineContext().ensureActive()
                migrate(extension)
            }
        } finally {
            extensionManager.reloadInstalledExtensions()
            _state.update { it?.copy(finished = true, current = null) }
        }
    }

    private suspend fun migrate(extension: Extension.Installed) {
        _state.update { it?.copy(current = extension.name, phase = Phase.Installing) }

        val listing = extensionManager.findListing(extension)
        if (listing == null) {
            finish(extension) { copy(skipped = skipped + extension.name) }
            return
        }

        val installed = runCatchingCancellable {
            withTimeoutOrNull(INSTALL_TIMEOUT) {
                extensionManager.installExtensionPrivately(listing).first { it.isCompleted() }
            }
        }.getOrElse {
            logcat(LogPriority.WARN, it) { "Sandbox install failed: ${extension.pkgName}" }
            null
        } == InstallStep.Installed
        if (!installed) {
            // Left installed as it was: it has no sandbox copy to fall back on
            finish(extension) { copy(failed = failed + extension.name) }
            return
        }

        _state.update { it?.copy(phase = Phase.Uninstalling) }
        val removed = uninstallSystemCopy(extension.pkgName)
        finish(extension) { if (removed) this else copy(skipped = skipped + extension.name) }
    }

    private fun finish(extension: Extension, change: State.() -> State) {
        _state.update { it?.change()?.let { next -> next.copy(done = next.done + 1) } }
    }

    /**
     * Opens the system uninstall prompt and returns once it was answered: true when the package is gone,
     * false when it was dismissed or never answered. Waits for the app to be in front before opening it.
     */
    private suspend fun uninstallSystemCopy(pkgName: String): Boolean {
        awaitResumed()
        withContext(Dispatchers.Main) {
            @Suppress("DEPRECATION")
            val intent = Intent(Intent.ACTION_UNINSTALL_PACKAGE, "package:$pkgName".toUri())
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }

        return withTimeoutOrNull(UNINSTALL_TIMEOUT) { awaitAnswer(pkgName) } ?: false
    }

    private suspend fun awaitAnswer(pkgName: String): Boolean {
        var promptShown = false
        while (true) {
            if (!context.isPackageInstalled(pkgName)) return true
            if (!isResumed()) {
                promptShown = true
            } else if (promptShown) {
                // Back in front: the prompt was answered, so the package is either gone or kept
                delay(SETTLE_DELAY_MS)
                return !context.isPackageInstalled(pkgName)
            }
            delay(POLL_DELAY_MS)
        }
    }

    private suspend fun isResumed(): Boolean = withContext(Dispatchers.Main) {
        ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
    }

    private suspend fun awaitResumed() {
        while (!isResumed()) delay(POLL_DELAY_MS)
    }

    private companion object {
        val INSTALL_TIMEOUT = 3.minutes
        val UNINSTALL_TIMEOUT = 3.minutes
        const val POLL_DELAY_MS = 300L
        const val SETTLE_DELAY_MS = 800L
    }
}
