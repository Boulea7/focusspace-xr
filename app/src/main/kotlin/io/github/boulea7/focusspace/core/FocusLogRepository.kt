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
 * schedules one coalesced [FocusLogStore.save]; [flush] is also called
 * directly from `Application.onStop` to force the final write.
 */
class FocusLogRepository(
    private val store: FocusLogStore,
    private val clock: Clock = SystemClock,
    private val flushScheduler: FlushScheduler? = null,
) {
    private var data: FocusLogData = store.load()

    /** Recovery outcome/hint from the startup load (drives the corrupt banner). */
    val recoveryStatus: FocusRecoveryStatus get() = store.recoveryStatus
    val recoveryHint: String? get() = store.recoveryMessage

    /** Current immutable document (StateFlow source for W2). */
    val log: FocusLogData get() = data

    private var dirty: Boolean = false

    /** Append a completed / early / break session and schedule persistence. */
    fun appendSession(session: FocusSession) {
        data = data.copy(sessions = data.sessions + session)
        markDirty()
    }

    /** Replace the per-day fish aggregates with the [FishStats] snapshots. */
    fun updateFishAggregates(
        tapsByDate: Map<String, Int>,
        bestComboByDate: Map<String, Int>,
    ) {
        data = data.copy(
            fishTapsByDate = tapsByDate,
            bestComboByDate = bestComboByDate,
        )
        markDirty()
    }

    /**
     * Persist immediately if dirty. Safe to call from the main thread at
     * `onStop`; the store performs the atomic file write.
     */
    fun flush() {
        if (!dirty) return
        store.save(data)
        dirty = false
    }

    /**
     * Clear all statistics ("清空全部统计"): reset the in-memory document and
     * delete the JSON, `.bak`, tmp and quarantine files. Settings are not
     * touched.
     */
    fun clearAllStats() {
        data = FocusLogData(updatedAtEpochMs = clock.nowMillis())
        store.deleteAll()
        dirty = false
    }

    private fun markDirty() {
        dirty = true
        flushScheduler?.scheduleDebounced(FocusRules.LOG_WRITE_COALESCE_MS) {
            flush()
        }
    }
}
