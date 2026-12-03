package io.github.boulea7.focusspace.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * FocusLogStore: atomic write artifacts, main -> `.bak` recovery,
 * main+backup corruption quarantine, future schema guard and deleteAll
 * (SPEC §7 / §11.3).
 */
class FocusLogStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val fixedNow = 1_733_300_000_000L
    private val fixedClock = object : Clock {
        override fun nowMillis(): Long = fixedNow
    }

    private fun newStore(name: String = "focusspace"): FocusLogStore {
        val dir = tempFolder.newFolder(name)
        return FocusLogStore(File(dir, "focus-log.json"), fixedClock)
    }

    private fun sampleSession(id: String = "fs-20261204-1733300000000"): FocusSession = FocusSession(
        id = id,
        date = "2026-12-04",
        kind = SessionKind.FOCUS,
        roundIndex = 1,
        cycleIndex = 1,
        plannedMinutes = 25,
        actualSeconds = 1500,
        completed = true,
        startedAtEpochMs = 1_733_298_500_000L,
        endedAtEpochMs = fixedNow,
        soundChannels = mapOf("rain" to 0.4),
        fishTaps = 12,
    )

    private fun sampleData(id: String = "fs-20261204-1733300000000") = FocusLogData(
        updatedAtEpochMs = 0L,
        sessions = listOf(sampleSession(id)),
        fishTapsByDate = mapOf("2026-12-04" to 128),
        bestComboByDate = mapOf("2026-12-04" to 17),
    )

    @Test
    fun saveAndLoadRoundTripsLog() {
        val store = newStore()
        store.save(sampleData())

        val loaded = store.load()
        assertEquals(FocusRecoveryStatus.LOADED_MAIN, store.recoveryStatus)
        // save stamps updatedAt from the injected clock.
        assertEquals(fixedNow, loaded.updatedAtEpochMs)
        assertEquals(FocusLogData.CURRENT_SCHEMA, loaded.schemaVersion)
        assertEquals(1, loaded.sessions.size)
        assertEquals(sampleSession(), loaded.sessions.single())
        assertEquals(mapOf("2026-12-04" to 128), loaded.fishTapsByDate)

        // Atomic-write artifacts: main exists, tmp renamed away.
        assertTrue(store.file.exists())
        assertFalse(File(store.file.parentFile, "focus-log.json.tmp").exists())
        // First save had no previous main, so no .bak yet.
        assertFalse(store.backupFile.exists())
    }

    @Test
    fun missingFilesLoadEmptyWithEmptyStatus() {
        val store = newStore("empty")
        val data = store.load()
        assertEquals(FocusRecoveryStatus.EMPTY, store.recoveryStatus)
        assertTrue(data.sessions.isEmpty())
        assertEquals(FocusLogData.CURRENT_SCHEMA, data.schemaVersion)
    }

    @Test
    fun secondSaveCopiesPreviousMainToBackup() {
        val store = newStore("bak")
        store.save(sampleData("old-id"))
        assertTrue(store.file.exists())
        assertFalse(store.backupFile.exists())

        store.save(sampleData("new-id"))
        assertTrue(store.backupFile.exists())
        val backupJson = JSONObject(store.backupFile.readText(Charsets.UTF_8))
        assertEquals("old-id", FocusCodec.fromJson(backupJson).sessions.single().id)

        val main = store.load()
        assertEquals(FocusRecoveryStatus.LOADED_MAIN, store.recoveryStatus)
        assertEquals("new-id", main.sessions.single().id)
    }

    @Test
    fun corruptMainRestoredFromValidBackup() {
        val store = newStore("restore")
        store.file.writeText("{ this is not valid json !!!", Charsets.UTF_8)
        store.backupFile.writeText(
            FocusCodec.toJson(sampleData("bak-record")).toString(2),
            Charsets.UTF_8,
        )

        val loaded = store.load()
        assertEquals(FocusRecoveryStatus.RESTORED_FROM_BACKUP, store.recoveryStatus)
        assertEquals(FocusLogStore.HINT_RESTORED, store.recoveryMessage)
        assertEquals(listOf("bak-record"), loaded.sessions.map { it.id })
        // Main was rewritten from the backup.
        val rewritten = FocusCodec.fromJson(JSONObject(store.file.readText(Charsets.UTF_8)))
        assertEquals("bak-record", rewritten.sessions.single().id)
    }

    @Test
    fun missingMainLoadedFromBackupAndRewritten() {
        val store = newStore("frombak")
        store.backupFile.writeText(
            FocusCodec.toJson(sampleData("only-bak")).toString(),
            Charsets.UTF_8,
        )

        val loaded = store.load()
        assertEquals(FocusRecoveryStatus.LOADED_FROM_BACKUP, store.recoveryStatus)
        assertEquals("only-bak", loaded.sessions.single().id)
        assertTrue(store.file.exists())
    }

    @Test
    fun bothMainAndBackupCorruptQuarantinesMainAndStartsEmpty() {
        val store = newStore("quarantine")
        store.file.writeText("not json at all", Charsets.UTF_8)
        store.backupFile.writeText("also broken {{{", Charsets.UTF_8)

        val loaded = store.load()
        assertEquals(FocusRecoveryStatus.RESET_FROM_CORRUPT, store.recoveryStatus)
        assertEquals(FocusLogStore.HINT_CORRUPT, store.recoveryMessage)
        assertTrue(loaded.sessions.isEmpty())

        // Corrupt main was isolated as focus-log.corrupt-<epochMs>.json.
        val quarantined = store.file.parentFile
            .listFiles { f -> f.name.startsWith("focus-log.corrupt-") && f.name.endsWith(".json") }
            ?.toList()
        assertEquals(1, quarantined?.size)
        assertEquals("focus-log.corrupt-$fixedNow.json", quarantined!!.single().name)
        // The original corrupt main is gone (renamed).
        assertFalse(store.file.exists())
    }

    @Test
    fun corruptMainWithoutBackupQuarantinesAndResets() {
        val store = newStore("nobak")
        store.file.writeText("<<<broken>>>", Charsets.UTF_8)

        val loaded = store.load()
        assertEquals(FocusRecoveryStatus.RESET_FROM_CORRUPT, store.recoveryStatus)
        assertEquals(FocusLogStore.HINT_CORRUPT, store.recoveryMessage)
        assertTrue(loaded.sessions.isEmpty())
        assertNotNull(
            store.file.parentFile.listFiles { f -> f.name.startsWith("focus-log.corrupt-") }
                ?.singleOrNull(),
        )
    }

    @Test
    fun futureSchemaVersionThrowsAndLeavesFilesUntouched() {
        val store = newStore("future")
        val futureJson = """{"schemaVersion": 99, "updatedAtEpochMs": 1, "sessions": []}"""
        store.file.writeText(futureJson, Charsets.UTF_8)

        val error = assertThrows(UnsupportedFocusSchemaException::class.java) { store.load() }
        assertEquals(99, error.foundVersion)
        assertEquals(FocusLogData.CURRENT_SCHEMA, error.currentVersion)
        assertEquals(FocusRecoveryStatus.UNKNOWN_VERSION, store.recoveryStatus)
        assertEquals(futureJson, store.file.readText(Charsets.UTF_8))
        assertFalse(
            store.file.parentFile.listFiles { f -> f.name.startsWith("focus-log.corrupt-") }
                ?.any() ?: false,
        )
    }

    @Test
    fun deleteAllRemovesMainBackupTmpAndQuarantineFiles() {
        val store = newStore("delete")
        store.save(sampleData())
        store.backupFile.writeText("bak", Charsets.UTF_8)
        File(store.file.parentFile, "focus-log.json.tmp").writeText("tmp", Charsets.UTF_8)
        File(store.file.parentFile, "focus-log.corrupt-111.json").writeText("bad", Charsets.UTF_8)
        File(store.file.parentFile, "unrelated.txt").writeText("keep", Charsets.UTF_8)

        store.deleteAll()

        assertFalse(store.file.exists())
        assertFalse(store.backupFile.exists())
        assertFalse(File(store.file.parentFile, "focus-log.json.tmp").exists())
        assertFalse(File(store.file.parentFile, "focus-log.corrupt-111.json").exists())
        // Unrelated files are untouched.
        assertTrue(File(store.file.parentFile, "unrelated.txt").exists())
    }

    @Test
    fun saveCreatesParentDirectories() {
        val dir = tempFolder.newFolder("nested")
        val deepFile = File(dir, "focusspace/focus-log.json")
        val store = FocusLogStore(deepFile, fixedClock)
        store.save(sampleData())
        assertTrue(deepFile.exists())
        assertEquals(1, store.load().sessions.size)
    }
}
