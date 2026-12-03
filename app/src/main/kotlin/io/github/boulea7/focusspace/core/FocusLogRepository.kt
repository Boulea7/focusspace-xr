package io.github.boulea7.focusspace.core

import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * Debounced flush scheduler for log writes. The production Controller wires a
 * single-thread IO executor; JVM tests supply a manual scheduler. Repeated
 * [scheduleDebounced] calls replace the pending action so a burst of woodfish
 * taps collapses into one write after the coalesce window (SPEC §7: 300 ms).
 */
interface FlushScheduler {
    fun scheduleDebounced(delayMs: Long, action: () -> Unit)
}

/** Production [FlushScheduler] backed by a single-thread scheduled executor. */
class ExecutorFlushScheduler(
    private val executor: ScheduledExecutorService,
) : FlushScheduler {
    private val lock = Any()
    private var pending: ScheduledFuture<*>? = null

    override fun scheduleDebounced(delayMs: Long, action: () -> Unit) {
        synchronized(lock) {
            pending?.cancel(false)
            pending = executor.schedule({ action() }, delayMs, TimeUnit.MILLISECONDS)
        }
    }

    /**
     * Run [action] on the same single IO thread that runs coalesced flushes and
     * wait up to [timeoutMs] for completion. Lifecycle stop/destroy paths use
     * this to force the final write without doing disk IO (tmp write, fsync,
     * backup copy, rename) on the main thread; the bounded wait prevents an
     * ANR on slow storage. The action is serialised with every debounced write
     * because both run on this one thread.
     */
    fun submitAndAwait(timeoutMs: Long = 2_000L, action: () -> Unit): Boolean {
        val future = executor.submit(java.util.concurrent.Callable {
            action()
            Unit
        })
        return try {
            future.get(timeoutMs, TimeUnit.MILLISECONDS)
            true
        } catch (_: java.util.concurrent.TimeoutException) {
            future.cancel(false)
            false
        } catch (_: Exception) {
            false
        }
    }

    fun shutdown() {
        executor.shutdown()
    }

    companion object {
        /** Creates the daemon single-thread IO executor used by the app. */
        fun singleThreadDaemon(name: String = "focusspace-log-io"): ExecutorFlushScheduler {
            val executor = Executors.newSingleThreadScheduledExecutor { runnable ->
                Thread(runnable, name).apply { isDaemon = true }
            }
            return ExecutorFlushScheduler(executor)
        }
    }
}

/**
 * In-memory [FocusLogData] owner with coalesced atomic persistence.
 *
 * The Controller is the single writer: it appends engine sessions and pushes
 * [FishStats] snapshots here. Every mutation marks the document dirty and
 * schedules one coalesced [FocusLogStore.save]; [flush] is also called from
 * the lifecycle stop path through [ExecutorFlushScheduler.submitAndAwait] to
 * force the final write.
 *
 * Threading: all mutations happen on the main thread; coalesced and lifecycle
 * flushes run on the single IO executor. [writeLock] serialises every
 * [FocusLogStore.save] / [FocusLogStore.deleteAll] (the store shares one
 * `focus-log.json.tmp` and documents thread serialisation as this
 * repository's responsibility), and [data] / [dirty] are volatile so the IO
 * thread always observes the latest document. A write that races a mutation
 * keeps the dirty flag set when the document changed mid-write.
 *
 * Schema guard (SPEC §7 UNKNOWN_VERSION): when the on-disk file declares a
 * schemaVersion newer than this build, the constructor degrades to an empty
 * in-memory library with [readOnly] = true and exposes
 * [FocusLogStore.HINT_UNKNOWN_VERSION]; no save or delete may touch the
 * high-version file, and construction never throws into Application.onCreate.
 */
class FocusLogRepository(
    private val store: FocusLogStore,
    private val clock: Clock = SystemClock,
    private val flushScheduler: FlushScheduler? = null,
) {
    private val writeLock = Any()

    /** True in the UNKNOWN_VERSION read-only degradation; all file writes are skipped. */
    @Volatile
    var readOnly: Boolean = false
        private set

    @Volatile
    private var data: FocusLogData = loadInitialData()

    /** Recovery outcome/hint from the startup load (drives the corrupt banner). */
    val recoveryStatus: FocusRecoveryStatus get() = store.recoveryStatus

    /** Banner hint code, including the newer-schema `store_unknown_version` state. */
    val recoveryHint: String?
        get() = when (store.recoveryStatus) {
            FocusRecoveryStatus.UNKNOWN_VERSION -> FocusLogStore.HINT_UNKNOWN_VERSION
            else -> store.recoveryMessage
        }

    /** Current immutable document (StateFlow source for W2). */
    val log: FocusLogData get() = data

    @Volatile
    private var dirty: Boolean = false

    /** Append a completed / early / break session and schedule persistence. */
    fun appendSession(session: FocusSession) {
        synchronized(writeLock) {
            data = data.copy(sessions = data.sessions + session)
            markDirtyLocked()
        }
    }

    /** Replace the per-day fish aggregates with the [FishStats] snapshots. */
    fun updateFishAggregates(
        tapsByDate: Map<String, Int>,
        bestComboByDate: Map<String, Int>,
    ) {
        synchronized(writeLock) {
            data = data.copy(
                fishTapsByDate = tapsByDate,
                bestComboByDate = bestComboByDate,
            )
            markDirtyLocked()
        }
    }

    /**
     * Persist immediately if dirty. Serialised on [writeLock] so a coalesced
     * IO-thread flush and a lifecycle flush can never run the shared-tmp store
     * write concurrently. Safe to call from any thread.
     */
    fun flush() {
        synchronized(writeLock) {
            if (readOnly || !dirty) return
            val snapshot = data
            store.save(snapshot)
            // If a mutation replaced the document while the write was in flight,
            // the snapshot is stale: leave dirty set so the next flush persists
            // the newer document (the mutation already scheduled one).
            if (data === snapshot) dirty = false
        }
    }

    /**
     * Clear all statistics ("清空全部统计"): reset the in-memory document and
     * delete the JSON, `.bak`, tmp and quarantine files. Settings are not
     * touched. In the read-only unknown-version state the high-schema file is
     * never deleted or overwritten.
     */
    fun clearAllStats() {
        synchronized(writeLock) {
            data = FocusLogData(updatedAtEpochMs = clock.nowMillis())
            dirty = false
            if (!readOnly) {
                store.deleteAll()
            }
        }
    }

    private fun markDirtyLocked() {
        dirty = true
        flushScheduler?.scheduleDebounced(FocusRules.LOG_WRITE_COALESCE_MS) {
            flush()
        }
    }

    private fun loadInitialData(): FocusLogData = try {
        store.load()
    } catch (e: UnsupportedFocusSchemaException) {
        // SPEC §7 UNKNOWN_VERSION: empty read-only library + banner; the
        // original high-version file stays byte-for-byte untouched.
        readOnly = true
        FocusLogData()
    }
}
