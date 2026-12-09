package com.airwave.wifianalyzer.data

import android.content.Context
import androidx.core.content.edit
import com.airwave.wifianalyzer.domain.model.ScanHistoryEntry
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists a short rolling history of completed scans (newest last).
 * Writes are de-duplicated by scan timestamp so repeated UI snapshots do not
 * create duplicate rows.
 */
class ScanHistoryStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("airwave_scan_history", Context.MODE_PRIVATE)

    fun load(): List<ScanHistoryEntry> {
        val raw = prefs.getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        ScanHistoryEntry(
                            timestampMillis = obj.optLong("timestampMillis"),
                            apCount = obj.optInt("apCount"),
                            connectedSsid = obj.optString("connectedSsid")
                                .takeIf { it.isNotBlank() },
                            connectedRssiDbm = obj.optNullableInt("connectedRssiDbm"),
                            connectedChannel = obj.optNullableInt("connectedChannel")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun append(entry: ScanHistoryEntry): List<ScanHistoryEntry> {
        val current = load()
        if (current.lastOrNull()?.timestampMillis == entry.timestampMillis) return current
        val updated = (current + entry).takeLast(MAX_ENTRIES)
        save(updated)
        return updated
    }

    fun clear() {
        prefs.edit { remove(KEY_ENTRIES) }
    }

    private fun save(entries: List<ScanHistoryEntry>) {
        val array = JSONArray()
        entries.forEach { entry ->
            array.put(
                JSONObject().apply {
                    put("timestampMillis", entry.timestampMillis)
                    put("apCount", entry.apCount)
                    entry.connectedSsid?.let { put("connectedSsid", it) }
                    entry.connectedRssiDbm?.let { put("connectedRssiDbm", it) }
                    entry.connectedChannel?.let { put("connectedChannel", it) }
                }
            )
        }
        prefs.edit { putString(KEY_ENTRIES, array.toString()) }
    }

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (has(key)) optInt(key) else null

    private companion object {
        const val KEY_ENTRIES = "entries"
        const val MAX_ENTRIES = 50
    }
}
