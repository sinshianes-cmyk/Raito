package mihon.core.migration

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job

object Migrator {

    private var result: Deferred<Boolean>? = null

    /** Completes once [initialize] has set up the migrations, so [await] can wait for a background start. */
    private var pending: CompletableDeferred<Unit>? = null
    val scope = CoroutineScope(Dispatchers.IO + Job())

    /**
     * Says that [initialize] will run, possibly on another thread. Call it before any [await] can happen,
     * so those waits hold until the migrations exist rather than answering with nothing to wait for.
     */
    fun beginInitialize() {
        pending = CompletableDeferred()
    }

    fun initialize(
        old: Int,
        new: Int,
        migrations: List<Migration>,
        dryrun: Boolean = false,
        onMigrationComplete: () -> Unit,
    ) {
        try {
            val migrationContext = MigrationContext(dryrun, old)
            val migrationJobFactory = MigrationJobFactory(migrationContext, scope)
            val migrationStrategyFactory = MigrationStrategyFactory(migrationJobFactory, onMigrationComplete)
            val strategy = migrationStrategyFactory.create(old, new)
            result = strategy(migrations)
        } finally {
            pending?.complete(Unit)
        }
    }

    suspend fun await(): Boolean {
        pending?.await()
        val result = result ?: CompletableDeferred(false)
        return result.await()
    }

    fun release() {
        result = null
    }

    val isRunning: Boolean
        get() = pending?.isCompleted == false || result?.isCompleted == false

    suspend fun awaitAndRelease(): Boolean {
        return await().also { release() }
    }
}
