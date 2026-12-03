package io.github.boulea7.focusspace.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * FocusLogRepository: in-memory append / fish merge, 300 ms debounce
 * coalescing (one store write for a burst), immediate flush on stop,
 * clear-all reset and recovery status passthrough (SPEC §7).
 */
class FocusLogRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val fixedClock = FakeClock(1_796_349_600_000L)

    /** Counts actual [FocusLogStore.save] calls while delegating to the file store. */
    private class CountingStore(file: File, clock: Clock) : FocusLogStore(file, clock) {
        var saves: Int = 0
            private set

        override fun save(data: FocusLogData) {
            saves += 1
            super.save(data)
        }
    }

    /** Debounce scheduler that keeps only the latest pending action; test runs it manually. */
    private class ManualDebounceScheduler : FlushScheduler {
        var scheduleCalls: Int = 0
            private set
        var lastDelayMs: Long = 0L
            private set
        private var pending: (() -> Unit)? = null

        override fun scheduleDebounced(delayMs: Long, action: () -> Unit) {
            scheduleCalls += 1
            lastDelayMs = delayMs
            pending = action // debounce: replace the previous pending action
        }

        fun runPending() {
            val action = pending
            pending = null
            action?.invoke()
        }

        fun hasPending(): Boolean = pending != null
    }

    private fun session(id: String) = FocusSession(
        id = id,
        date = "2026-12-04",
        kind = SessionKind.FOCUS,
        roundIndex = 1,
        cycleIndex = 1,
        plannedMinutes = 25,
        actualSeconds = 1500,
        completed = true,
        startedAtEpochMs = 1_796_348_100_000L,
        endedAtEpochMs = 1_796_349_600_000L,
    )

    @Test
    fun burstOfMutationsCoalescesIntoOneWriteAfterDebounce() {
        val dir = tempFolder.newFolder("coalesce")
        val store = CountingStore(File(dir, "focus-log.json"), fixedClock)
        val scheduler = ManualDebounceScheduler()
        val repo = FocusLogRepository(store, fixedClock, scheduler)

        repo.appendSession(session("s1"))
        repo.appendSession(session("s2"))
        repo.updateFishAggregates(mapOf("2026-12-04" to 1), mapOf("2026-12-04" to 1))
        repo.updateFishAggregates(mapOf("2026-12-04" to 2), mapOf("2026-12-04" to 2))
        repo.appendSession(session("s3"))

        // Every mutation requested a debounced flush at the 300 ms window, but
        // nothing has hit the store yet.
        assertEquals(5, scheduler.scheduleCalls)
        assertEquals(FocusRules.LOG_WRITE_COALESCE_MS, scheduler.lastDelayMs)
        assertTrue(scheduler.hasPending())
        assertEquals(0, store.saves)

        // The coalesced flush writes the full merged document exactly once.
        scheduler.runPending()
        assertEquals(1, store.saves)
        assertEquals(3, repo.log.sessions.size)
        assertEquals(2, repo.log.fishTapsByDate["2026-12-04"])

        // A second explicit flush with no new dirty data is a no-op.
        repo.flush()
        assertEquals(1, store.saves)

        // The persisted file survives a fresh load.
        val reopened = FocusLogStore(File(dir, "focus-log.json"), fixedClock).load()
        assertEquals(3, reopened.sessions.size)
        assertEquals(2, reopened.fishTapsByDate["2026-12-04"])
    }

    @Test
    fun flushWithoutSchedulerWritesImmediately() {
        val dir = tempFolder.newFolder("immediate")
        val store = CountingStore(File(dir, "focus-log.json"), fixedClock)
        val repo = FocusLogRepository(store, fixedClock)

        repo.appendSession(session("s1"))
        assertEquals(0, store.saves) // no scheduler -> no automatic write
        repo.flush()
        assertEquals(1, store.saves)
        repo.flush() // clean -> no second write
        assertEquals(1, store.saves)

        val loaded = store.load()
        assertEquals(FocusRecoveryStatus.LOADED_MAIN, store.recoveryStatus)
        assertEquals(1, loaded.sessions.size)
    }

    @Test
    fun clearAllStatsResetsMemoryAndDeletesFiles() {
        val dir = tempFolder.newFolder("clear")
        val file = File(dir, "focus-log.json")
        val store = CountingStore(file, fixedClock)
        val repo = FocusLogRepository(store, fixedClock)

        repo.appendSession(session("s1"))
        repo.flush()
        assertTrue(file.exists())
        File(dir, "focus-log.corrupt-123.json").writeText("bad", Charsets.UTF_8)

        repo.clearAllStats()

        assertTrue(repo.log.sessions.isEmpty())
        assertTrue(repo.log.fishTapsByDate.isEmpty())
        assertFalse(file.exists())
        assertFalse(File(dir, "focus-log.json.bak").exists())
        assertFalse(File(dir, "focus-log.corrupt-123.json").exists())
        // Cleared repository accepts new records.
        repo.appendSession(session("s2"))
        repo.flush()
        assertEquals(1, repo.log.sessions.size)
        assertEquals("s2", repo.log.sessions.single().id)
    }

    @Test
    fun recoveryHintIsExposedFromStoreLoad() {
        val dir = tempFolder.newFolder("recovery")
        val file = File(dir, "focus-log.json")
        file.writeText("broken", Charsets.UTF_8)
        File(dir, "focus-log.json.bak").writeText(
            FocusCodec.toJson(FocusLogData(sessions = listOf(session("bak")))).toString(),
            Charsets.UTF_8,
        )
        val repo = FocusLogRepository(FocusLogStore(file, fixedClock), fixedClock)
        assertEquals(FocusRecoveryStatus.RESTORED_FROM_BACKUP, repo.recoveryStatus)
        assertEquals(FocusLogStore.HINT_RESTORED, repo.recoveryHint)
        assertEquals("bak", repo.log.sessions.single().id)
    }

    @Test
    fun executorSchedulerDebouncesAndRunsAction() {
        val scheduler = ExecutorFlushScheduler.singleThreadDaemon("test-flush")
        try {
            val latch = java.util.concurrent.CountDownLatch(1)
            scheduler.scheduleDebounced(50L) { latch.countDown() }
            assertTrue(latch.await(2, java.util.concurrent.TimeUnit.SECONDS))
        } finally {
            scheduler.shutdown()
        }
    }

    @Test
    fun futureSchemaDegradesToReadOnlyBannerAndNeverTouchesFile() {
        val dir = tempFolder.newFolder("future-repo")
        val file = File(dir, "focus-log.json")
        val futureJson = """{"schemaVersion": 99, "updatedAtEpochMs": 1, "sessions": []}"""
        file.writeText(futureJson, Charsets.UTF_8)

        // Construction must not throw (Application.onCreate crash-loop guard).
        val repo = FocusLogRepository(FocusLogStore(file, fixedClock), fixedClock)

        assertEquals(FocusRecoveryStatus.UNKNOWN_VERSION, repo.recoveryStatus)
        assertEquals(FocusLogStore.HINT_UNKNOWN_VERSION, repo.recoveryHint)
        assertTrue(repo.readOnly)
        assertTrue(repo.log.sessions.isEmpty())

        // Mutations, explicit flushes and clear-all must not overwrite or delete
        // the higher-schema main file (read-only UNKNOWN_VERSION state).
        repo.appendSession(session("s1"))
        repo.flush()
        repo.clearAllStats()

        assertEquals(futureJson, file.readText(Charsets.UTF_8))
        assertTrue(file.exists())
        assertFalse(File(dir, "focus-log.json.bak").exists())
        assertFalse(File(dir, "focus-log.json.tmp").exists())
    }

    @Test
    fun concurrentFlushesAreSerializedAndPersistEverySession() {
        val dir = tempFolder.newFolder("concurrent")
        val store = CountingStore(File(dir, "focus-log.json"), fixedClock)
        val repo = FocusLogRepository(store, fixedClock)

        val threads = 8
        val perThread = 25
        val errors = java.util.Collections.synchronizedList(mutableListOf<Throwable>())
        val done = java.util.concurrent.CountDownLatch(threads)
        val start = java.util.concurrent.CountDownLatch(1)
        val workers = (0 until threads).map { t ->
            Thread {
                try {
                    start.await()
                    repeat(perThread) { i ->
                        repo.appendSession(session("c-$t-$i"))
                        repo.flush()
                    }
                } catch (t: Throwable) {
                    errors.add(t)
                } finally {
                    done.countDown()
                }
            }
        }
        workers.forEach { it.start() }
        start.countDown()
        assertTrue("workers did not finish in time", done.await(30, java.util.concurrent.TimeUnit.SECONDS))
        assertTrue("concurrent repository writes failed: ${errors.take(3)}", errors.isEmpty())

        // Final authoritative write from the test thread, then reload.
        repo.flush()
        val reopened = FocusLogStore(File(dir, "focus-log.json"), fixedClock).load()
        assertEquals(threads * perThread, reopened.sessions.size)
        // The shared tmp artifact must not survive a successful commit.
        assertFalse(File(dir, "focus-log.json.tmp").exists())
    }
}
