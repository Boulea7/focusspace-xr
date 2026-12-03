package io.github.boulea7.focusspace.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit

/**
 * Locks the audio asset contract (SPEC §8 / §11.3):
 *  - the five CC0 OGG loops/cues and the five synthesized WAVs are present;
 *  - every WAV is 16-bit PCM mono 22050 Hz; woodfish files are < 60 KB;
 *  - the seamless noise loops have (near-)identical first/last samples;
 *  - re-running the stdlib-only generators with the fixed seeds reproduces the
 *    committed WAV bytes exactly (deterministic, one-command regeneration).
 *
 * The Python reproduction is skipped (not failed) when no Python 3 interpreter
 * is available; on the project's build machine it runs and enforces byte parity.
 */
class AudioGeneratorReproTest {

    private val audioDir: File = locateAudioDir()
    private val repoRoot: File = audioDir.toPath().resolve("../../../../..").normalize().toFile()
    private val toolsDir: File = File(repoRoot, "tools")

    @Test
    fun cc0OggAssetsArePresent() {
        listOf(
            "ambient_rain.ogg",
            "ambient_birds.ogg",
            "ambient_wind.ogg",
            "cue_bell.ogg",
            "complete_jingle.ogg",
        ).forEach { name ->
            val file = File(audioDir, name)
            assertTrue("missing CC0 asset $name", file.isFile)
            assertTrue("$name too small (${file.length()} B)", file.length() > 10_000L)
        }
    }

    @Test
    fun synthesizedWavsMeetFormatAndSizeBudgets() {
        val noiseWhite = readWav(File(audioDir, "white_noise.wav"))
        val noiseBrown = readWav(File(audioDir, "brown_noise.wav"))
        val clear = readWav(File(audioDir, "woodfish_clear.wav"))
        val deep = readWav(File(audioDir, "woodfish_deep.wav"))
        val bell = readWav(File(audioDir, "woodfish_bell.wav"))

        listOf(noiseWhite, noiseBrown, clear, deep, bell).forEach { wav ->
            assertEquals(1, wav.channels)
            assertEquals(16, wav.bitsPerSample)
            assertEquals(22_050, wav.sampleRate)
            assertTrue("WAV must contain samples", wav.samples.isNotEmpty())
        }
        listOf("woodfish_clear.wav", "woodfish_deep.wav", "woodfish_bell.wav").forEach { name ->
            assertTrue("$name must be < 60 KB, was ${File(audioDir, name).length()}", File(audioDir, name).length() < 60_000L)
        }
        // Seamless loop contract: the forced seam makes endpoints equal (allow tiny rounding).
        assertTrue("white noise seam discontinuity", kotlin.math.abs(noiseWhite.samples.first() - noiseWhite.samples.last()) <= 500)
        assertTrue("brown noise seam discontinuity", kotlin.math.abs(noiseBrown.samples.first() - noiseBrown.samples.last()) <= 500)
    }

    @Test
    fun generatorsReproduceCommittedWavBytes() {
        val python = locatePython()
        assumeTrue("Python 3 is required for the generator reproduction test", python != null)
        val py = python!!

        val out = Files.createTempDirectory("focus-audio-repro").toFile()
        runGenerator(py, File(toolsDir, "gen_audio.py"), out)
        runGenerator(py, File(toolsDir, "gen_woodfish.py"), out)

        listOf(
            "white_noise.wav",
            "brown_noise.wav",
            "woodfish_clear.wav",
            "woodfish_deep.wav",
            "woodfish_bell.wav",
        ).forEach { name ->
            val committed = File(audioDir, name).readBytes()
            val regenerated = File(out, name).readBytes()
            assertArrayEquals(
                "$name is not byte-reproducible from tools/ generators (run `python3 -I tools/<script>`)",
                committed,
                regenerated,
            )
        }
    }

    private fun runGenerator(python: String, script: File, outDir: File) {
        assertTrue("generator script missing: ${script.absolutePath}", script.isFile)
        val process = ProcessBuilder(python, "-I", script.absolutePath, "--out", outDir.absolutePath)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().readText()
        val finished = process.waitFor(120, TimeUnit.SECONDS)
        assertTrue("generator timed out: $output", finished)
        assertEquals("generator failed for ${script.name}: $output", 0, process.exitValue())
    }

    private fun locateAudioDir(): File {
        val candidates = listOf(
            File("src/main/assets/audio"),
            File("../app/src/main/assets/audio"),
            File(System.getProperty("user.dir"), "src/main/assets/audio"),
        )
        return candidates.firstOrNull { it.isDirectory && File(it, "woodfish_clear.wav").isFile }
            ?: error("Cannot locate app/src/main/assets/audio from user.dir=${System.getProperty("user.dir")}")
    }

    private fun locatePython(): String? {
        val home = System.getProperty("user.home")
        val candidates = listOf(
            "python3",
            "python",
            "$home/.local/bin/python3",
            "/opt/homebrew/bin/python3",
            "/usr/local/bin/python3",
            "/usr/bin/python3",
        )
        return candidates.firstOrNull { candidate ->
            try {
                val p = ProcessBuilder(candidate, "--version").redirectErrorStream(true).start()
                val done = p.waitFor(10, TimeUnit.SECONDS)
                done && p.exitValue() == 0
            } catch (_: Throwable) {
                false
            }
        }
    }

    private data class Wav(val channels: Int, val bitsPerSample: Int, val sampleRate: Int, val samples: ShortArray)

    private fun readWav(file: File): Wav {
        val bytes = file.readBytes()
        assertEquals("RIFF", String(bytes, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(bytes, 8, 4, Charsets.US_ASCII))
        var pos = 12
        var channels = 0
        var bits = 0
        var rate = 0
        var dataOffset = -1
        var dataLength = 0
        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4, Charsets.US_ASCII)
            val size = leInt(bytes, pos + 4)
            val dataStart = pos + 8
            when (id) {
                "fmt " -> {
                    channels = leShort(bytes, dataStart + 2)
                    rate = leInt(bytes, dataStart + 4)
                    bits = leShort(bytes, dataStart + 14)
                }

                "data" -> {
                    dataOffset = dataStart
                    dataLength = size
                }
            }
            pos = dataStart + size + (size and 1)
            if (id == "data") break
        }
        assertTrue("no data chunk in ${file.name}", dataOffset >= 0)
        val sampleCount = dataLength / 2
        val samples = ShortArray(sampleCount) { i -> leShort(bytes, dataOffset + i * 2).toShort() }
        return Wav(channels, bits, rate, samples)
    }

    private fun leInt(b: ByteArray, offset: Int): Int =
        (b[offset].toInt() and 0xFF) or
            ((b[offset + 1].toInt() and 0xFF) shl 8) or
            ((b[offset + 2].toInt() and 0xFF) shl 16) or
            ((b[offset + 3].toInt() and 0xFF) shl 24)

    private fun leShort(b: ByteArray, offset: Int): Int =
        (b[offset].toInt() and 0xFF) or ((b[offset + 1].toInt() and 0xFF) shl 8)
}
