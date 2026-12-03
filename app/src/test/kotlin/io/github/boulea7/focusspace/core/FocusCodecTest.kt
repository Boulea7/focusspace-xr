package io.github.boulea7.focusspace.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * FocusCodec: full document round-trip (including sound channel map and fish
 * aggregates), missing-field defaults, tolerant skipping of malformed
 * entries and invalid dates (SPEC §7 / §11.3).
 */
class FocusCodecTest {

    private val fixedNow = 1_796_349_600_000L

    private fun sampleSession(
        id: String = "fs-20261204-1796349600000",
        date: String = "2026-12-04",
        kind: SessionKind = SessionKind.FOCUS,
    ) = FocusSession(
        id = id,
        date = date,
        kind = kind,
        roundIndex = 1,
        cycleIndex = 1,
        plannedMinutes = 25,
        actualSeconds = 1500,
        completed = true,
        startedAtEpochMs = 1_796_348_100_000L,
        endedAtEpochMs = fixedNow,
        soundChannels = mapOf("rain" to 0.4, "birds" to 0.0, "wind" to 0.0, "white" to 0.0, "brown" to 0.0),
        fishTaps = 12,
    )

    @Test
    fun fullDocumentRoundTripsAllFields() {
        val data = FocusLogData(
            updatedAtEpochMs = fixedNow,
            sessions = listOf(
                sampleSession(),
                sampleSession("fs-20261204-1796350000000").copy(
                    kind = SessionKind.SHORT_BREAK,
                    plannedMinutes = 5,
                    actualSeconds = 300,
                    completed = true,
                    fishTaps = 3,
                ),
            ),
            fishTapsByDate = mapOf("2026-12-04" to 128),
            bestComboByDate = mapOf("2026-12-04" to 17),
        )

        val json = FocusCodec.toJson(data)
        val restored = FocusCodec.fromJson(json)

        assertEquals(FocusLogData.CURRENT_SCHEMA, restored.schemaVersion)
        assertEquals(fixedNow, restored.updatedAtEpochMs)
        assertEquals(2, restored.sessions.size)
        assertEquals(data.sessions[0], restored.sessions[0])
        assertEquals(data.sessions[1], restored.sessions[1])
        assertEquals(mapOf("2026-12-04" to 128), restored.fishTapsByDate)
        assertEquals(mapOf("2026-12-04" to 17), restored.bestComboByDate)

        // The on-disk shape matches the SPEC example key names.
        val root = JSONObject(json.toString())
        assertEquals(1, root.getInt("schemaVersion"))
        assertTrue(root.has("sessions"))
        assertEquals("focus", root.getJSONArray("sessions").getJSONObject(0).getString("kind"))
        assertEquals(0.4, root.getJSONArray("sessions").getJSONObject(0)
            .getJSONObject("soundChannels").getDouble("rain"), 1e-12)
        assertEquals(12, root.getJSONArray("sessions").getJSONObject(0).getInt("fishTaps"))
        assertEquals(128, root.getJSONObject("fishTapsByDate").getInt("2026-12-04"))
    }

    @Test
    fun minimalSessionAppliesDefaults() {
        val json = JSONObject(
            """
            {"sessions":[{"id":"x","date":"2026-12-04","endedAtEpochMs":123}]}
            """.trimIndent(),
        )
        val data = FocusCodec.fromJson(json)
        assertEquals(1, data.sessions.size)
        val s = data.sessions.single()
        assertEquals("x", s.id)
        assertEquals("2026-12-04", s.date)
        assertEquals(SessionKind.FOCUS, s.kind) // unknown/missing kind defaults to focus
        assertEquals(1, s.roundIndex)
        assertEquals(1, s.cycleIndex)
        assertEquals(0, s.plannedMinutes)
        assertEquals(0, s.actualSeconds)
        assertFalse(s.completed)
        assertEquals(0L, s.startedAtEpochMs)
        assertEquals(123L, s.endedAtEpochMs)
        assertTrue(s.soundChannels.isEmpty())
        assertEquals(0, s.fishTaps)
        // Envelope defaults schema version to current.
        assertEquals(FocusLogData.CURRENT_SCHEMA, data.schemaVersion)
        assertTrue(data.fishTapsByDate.isEmpty())
    }

    @Test
    fun malformedEntriesAreSkippedButValidOnesKept() {
        val json = JSONObject(
            """
            {
              "schemaVersion": 1,
              "sessions": [
                {"id":"good","date":"2026-12-04","endedAtEpochMs":2,"kind":"focus"},
                {"id":"missing-required-fields"},
                "not-an-object",
                {"id":"bad-date","date":"2026/12/04","endedAtEpochMs":3},
                {"id":"bad-calendar-date","date":"2026-13-40","endedAtEpochMs":4}
              ],
              "fishTapsByDate": {"2026-12-04": 5, "bad": "x"}
            }
            """.trimIndent(),
        )
        val data = FocusCodec.fromJson(json)
        assertEquals(listOf("good"), data.sessions.map { it.id })
        // Non-numeric map values read as 0 via optInt.
        assertEquals(5, data.fishTapsByDate["2026-12-04"])
        assertEquals(0, data.fishTapsByDate["bad"])
    }

    @Test
    fun unknownKindAndFutureSchemaAreToleratedByCodec() {
        val json = JSONObject(
            """
            {"schemaVersion": 99, "sessions": [
              {"id":"k","date":"2026-12-04","endedAtEpochMs":1,"kind":"ritual"}
            ]}
            """.trimIndent(),
        )
        val data = FocusCodec.fromJson(json)
        assertEquals(99, data.schemaVersion) // store layer guards the version
        assertEquals(SessionKind.FOCUS, data.sessions.single().kind)
    }

    @Test
    fun emptyDocumentRoundTrips() {
        val json = FocusCodec.toJson(FocusLogData())
        val restored = FocusCodec.fromJson(json)
        assertTrue(restored.sessions.isEmpty())
        assertTrue(restored.fishTapsByDate.isEmpty())
        assertTrue(restored.bestComboByDate.isEmpty())
    }
}
