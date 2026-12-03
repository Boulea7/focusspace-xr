package io.github.boulea7.focusspace.core

import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Storage failure (write/persist); callers catch and keep the in-memory log usable. */
open class FocusLogStorageException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** The log file uses a schemaVersion newer than this build understands. */
class UnsupportedFocusSchemaException(
    val foundVersion: Int,
    val currentVersion: Int,
) : FocusLogStorageException("Unsupported focus-log schemaVersion $foundVersion (current $currentVersion)")

/** Outcome of the startup load recovery flow (drives the W1 status-bar hint). */
enum class FocusRecoveryStatus {
    /** Main file parsed normally. */
    LOADED_MAIN,
    /** Main file absent; loaded from `.bak` and rewrote the main file. */
    LOADED_FROM_BACKUP,
    /** Main file corrupt; valid `.bak` restored over the main file. */
    RESTORED_FROM_BACKUP,
    /** Main and backup both unusable; corrupt main quarantined, empty log. */
    RESET_FROM_CORRUPT,
    /** Main file schemaVersion is newer than this build (read-only error state). */
    UNKNOWN_VERSION,
    /** First launch / no files: empty log. */
    EMPTY,
}

/**
 * Atomic `focus-log.json` persistence with backup and corruption recovery
 * (SPEC §7).
 *
 * File layout in the directory supplied by the Android layer
 * (`context.filesDir/focusspace/`):
 * - main `focus-log.json`;
 * - `focus-log.json.tmp` (write + flush + fsync, then atomic rename);
 * - `focus-log.json.bak` (previous main copied before each commit);
 * - `focus-log.corrupt-<epochMs>.json` (quarantined unreadable main).
 *
 * Fully testable on the JVM with a temporary directory. Thread serialisation
 * and the 300 ms write coalescing are [FocusLogRepository] / the Android
 * Controller's responsibility.
 */
open class FocusLogStore(
    val file: File,
    private val clock: Clock = SystemClock,
) {
    val backupFile: File get() = File(file.parentFile, file.name + ".bak")
    private val tmpFile: File get() = File(file.parentFile, file.name + ".tmp")

    /** Recovery outcome of the most recent [load]. */
    var recoveryStatus: FocusRecoveryStatus = FocusRecoveryStatus.EMPTY
        private set

    /** Recovery hint code (`store_restored` / `store_corrupt`) or null. */
    var recoveryMessage: String? = null
        private set

    /**
     * Loads the log following the SPEC recovery order:
     * main -> `.bak` -> quarantine + empty start.
     *
     * @throws UnsupportedFocusSchemaException when the main file declares a
     *  newer schema version; files are left untouched.
     */
    fun load(): FocusLogData {
        if (!file.exists()) {
            val restored = loadFromBackup(restoreMain = true)
            if (restored != null) {
                recoveryStatus = FocusRecoveryStatus.LOADED_FROM_BACKUP
                recoveryMessage = null
                return restored
            }
            recoveryStatus = FocusRecoveryStatus.EMPTY
            recoveryMessage = null
            return FocusLogData()
        }

        val mainJson = readJsonObject(file)
        if (mainJson != null) {
            val version = mainJson.optInt("schemaVersion", FocusLogData.CURRENT_SCHEMA)
            if (version > FocusLogData.CURRENT_SCHEMA) {
                recoveryStatus = FocusRecoveryStatus.UNKNOWN_VERSION
                throw UnsupportedFocusSchemaException(version, FocusLogData.CURRENT_SCHEMA)
            }
            try {
                val data = FocusCodec.fromJson(mainJson)
                recoveryStatus = FocusRecoveryStatus.LOADED_MAIN
                recoveryMessage = null
                return data
            } catch (_: Exception) {
                // Structurally parseable envelope but codec failure: fall through to backup.
            }
        }

        val fromBackup = loadFromBackup(restoreMain = true)
        if (fromBackup != null) {
            recoveryStatus = FocusRecoveryStatus.RESTORED_FROM_BACKUP
            recoveryMessage = HINT_RESTORED
            return fromBackup
        }

        quarantineCorruptMain()
        recoveryStatus = FocusRecoveryStatus.RESET_FROM_CORRUPT
        recoveryMessage = HINT_CORRUPT
        return FocusLogData()
    }

    private fun loadFromBackup(restoreMain: Boolean): FocusLogData? {
        val bak = backupFile
        if (!bak.exists()) return null
        val json = readJsonObject(bak) ?: return null
        val version = json.optInt("schemaVersion", FocusLogData.CURRENT_SCHEMA)
        if (version > FocusLogData.CURRENT_SCHEMA) return null
        return try {
            val data = FocusCodec.fromJson(json)
            if (restoreMain) {
                runCatching { bak.copyTo(file, overwrite = true) }
            }
            data
        } catch (_: Exception) {
            null
        }
    }

    private fun quarantineCorruptMain() {
        if (!file.exists()) return
        val quarantine = File(
            file.parentFile,
            "${file.nameWithoutExtension}.corrupt-${clock.nowMillis()}.json",
        )
        try {
            if (!file.renameTo(quarantine)) {
                Files.copy(file.toPath(), quarantine.toPath(), StandardCopyOption.REPLACE_EXISTING)
                file.delete()
            }
        } catch (_: Exception) {
            // Quarantine failure must not block the empty start.
        }
    }

    /**
     * Atomically persists [data]: write `focus-log.json.tmp` (flush +
     * best-effort fsync), copy the previous main to `.bak`, then rename over
     * the main file (falling back to atomic move / copy).
     */
    open fun save(data: FocusLogData) {
        val parent = file.parentFile
        if (parent != null && !parent.exists()) parent.mkdirs()

        val stamped = data.copy(
            schemaVersion = FocusLogData.CURRENT_SCHEMA,
            updatedAtEpochMs = clock.nowMillis(),
        )
        val root = FocusCodec.toJson(stamped)

        try {
            FileOutputStream(tmpFile).use { fos ->
                OutputStreamWriter(fos, StandardCharsets.UTF_8).use { writer ->
                    writer.write(root.toString(2))
                    writer.flush()
                }
                try {
                    fos.fd.sync()
                } catch (_: java.io.IOException) {
                    // fsync may be refused by some sandboxes; the same-directory
                    // atomic rename is still the commit point.
                }
            }
        } catch (e: java.io.IOException) {
            throw FocusLogStorageException("Failed to write ${tmpFile.absolutePath}", e)
        }

        if (file.exists()) {
            runCatching { file.copyTo(backupFile, overwrite = true) }
        }

        if (!tmpFile.renameTo(file)) {
            try {
                Files.move(
                    tmpFile.toPath(),
                    file.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            } catch (_: Exception) {
                try {
                    Files.copy(tmpFile.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
                    tmpFile.delete()
                } catch (e: Exception) {
                    throw FocusLogStorageException("Failed to persist ${file.absolutePath}", e)
                }
            }
        }
    }

    /**
     * Deletes all log data for "clear all statistics" (SPEC §7): main, tmp,
     * backup and every quarantined corrupt isolate next to them. Settings are
     * untouched by the caller.
     */
    fun deleteAll() {
        listOf(file, tmpFile, backupFile).forEach { f ->
            runCatching { if (f.exists()) f.delete() }
        }
        val parent = file.parentFile ?: return
        val prefix = "${file.nameWithoutExtension}.corrupt-"
        parent.listFiles { candidate ->
            candidate.isFile && candidate.name.startsWith(prefix) && candidate.name.endsWith(".json")
        }?.forEach { f ->
            runCatching { f.delete() }
        }
    }

    private fun readJsonObject(f: File): JSONObject? = try {
        JSONObject(f.readText(StandardCharsets.UTF_8))
    } catch (_: Exception) {
        null
    }

    companion object {
        /** W1 status-bar hint key when a backup was restored. */
        const val HINT_RESTORED: String = "store_restored"

        /** W1 top status-bar hint key when main + backup were lost (SPEC §7). */
        const val HINT_CORRUPT: String = "store_corrupt"

        /** W1 banner key when the log schema is newer than this build (read-only). */
        const val HINT_UNKNOWN_VERSION: String = "store_unknown_version"
    }
}
