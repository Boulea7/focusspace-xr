package io.github.boulea7.focusspace.core

import org.json.JSONArray
import org.json.JSONObject

/**
 * org.json codec for the `focus-log.json` document (SPEC §7).
 *
 * No serialization plugin / Room by contract (offline build). Parsing is
 * tolerant: unknown top-level fields are ignored, missing fields get SPEC
 * defaults, and a single malformed session entry is skipped instead of
 * discarding the whole log (structural file corruption is handled by
 * [FocusLogStore] via `.bak` / quarantine).
 */
object FocusCodec {

    fun toJson(data: FocusLogData): JSONObject {
        val sessions = JSONArray()
        data.sessions.forEach { sessions.put(sessionToJson(it)) }
        return JSONObject()
            .put("schemaVersion", data.schemaVersion)
            .put("updatedAtEpochMs", data.updatedAtEpochMs)
            .put("sessions", sessions)
            .put("fishTapsByDate", stringIntMapToJson(data.fishTapsByDate))
            .put("bestComboByDate", stringIntMapToJson(data.bestComboByDate))
    }

    fun fromJson(root: JSONObject): FocusLogData {
        val version = root.optInt("schemaVersion", FocusLogData.CURRENT_SCHEMA)
        val array = root.optJSONArray("sessions")
        val sessions = if (array == null) {
            emptyList()
        } else {
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                runCatching { sessionFromJson(item) }.getOrNull()
            }
        }
        return FocusLogData(
            schemaVersion = version,
            updatedAtEpochMs = root.optLong("updatedAtEpochMs", 0L),
            sessions = sessions,
            fishTapsByDate = jsonStringIntMap(root.optJSONObject("fishTapsByDate")),
            bestComboByDate = jsonStringIntMap(root.optJSONObject("bestComboByDate")),
        )
    }

    fun sessionToJson(s: FocusSession): JSONObject {
        val channels = JSONObject()
        s.soundChannels.forEach { (channelId, volume) -> channels.put(channelId, volume) }
        return JSONObject()
            .put("id", s.id)
            .put("date", s.date)
            .put("kind", s.kind.id)
            .put("roundIndex", s.roundIndex)
            .put("cycleIndex", s.cycleIndex)
            .put("plannedMinutes", s.plannedMinutes)
            .put("actualSeconds", s.actualSeconds)
            .put("completed", s.completed)
            .put("startedAtEpochMs", s.startedAtEpochMs)
            .put("endedAtEpochMs", s.endedAtEpochMs)
            .put("soundChannels", channels)
            .put("fishTaps", s.fishTaps)
    }

    /**
     * Strict on identity / timing fields (missing required fields throws so the
     * caller skips the record); lenient on the rest with defaults. The `date`
     * key must be a parseable ISO `yyyy-MM-dd` so recovered bad data can never
     * crash stats or the recent-records list.
     */
    fun sessionFromJson(o: JSONObject): FocusSession {
        val date = o.getString("date")
        require(DateKeys.parseDayKey(date) != null) { "invalid session date: $date" }
        val channelsObject = o.optJSONObject("soundChannels")
        val channels = if (channelsObject == null) {
            emptyMap()
        } else {
            channelsObject.keys().asSequence().associateWith { key ->
                channelsObject.optDouble(key, 0.0)
            }
        }
        return FocusSession(
            id = o.getString("id"),
            date = date,
            kind = SessionKind.fromId(o.optString("kind", SessionKind.FOCUS.id)),
            roundIndex = o.optInt("roundIndex", 1),
            cycleIndex = o.optInt("cycleIndex", 1),
            plannedMinutes = o.optInt("plannedMinutes", 0),
            actualSeconds = o.optInt("actualSeconds", 0),
            completed = o.optBoolean("completed", false),
            startedAtEpochMs = o.optLong("startedAtEpochMs", 0L),
            endedAtEpochMs = o.getLong("endedAtEpochMs"),
            soundChannels = channels,
            fishTaps = o.optInt("fishTaps", 0),
        )
    }

    private fun stringIntMapToJson(map: Map<String, Int>): JSONObject {
        val root = JSONObject()
        map.forEach { (key, value) -> root.put(key, value) }
        return root
    }

    private fun jsonStringIntMap(o: JSONObject?): Map<String, Int> {
        if (o == null) return emptyMap()
        return o.keys().asSequence().associateWith { key -> o.optInt(key, 0) }
    }
}
