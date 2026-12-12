package com.airwave.wifianalyzer.data

import android.content.Context
import androidx.core.content.edit
import com.airwave.wifianalyzer.domain.model.ScanHistoryEntry
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors

/**
 * Persists a short rolling history of completed scans (newest last).
 *
 * The list is held in memory and written to disk on a single background
 * thread, so callers never block the UI thread with JSON encoding or
 * SharedPreferences work. Writes are de-duplicated by scan timestamp so
 * repeated UI snapshots do not create duplicate rows.
 */
class ScanHistoryStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("airwave_scan_history", Context.MODE_PRIVATE)

    private val cache = mutableListOf<ScanHistoryEntry>()
    private var loadedFromDisk = false

    private val ioExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "airwave-scan-history").apply { isDaemon = true }
    }

    @Synchronized
    fun load(): List<ScanHistoryEntry> {
        ensureLoaded()
        return cache.toList()
    }

    @Synchronized
    fun append(entry: ScanHistoryEntry): List<ScanHistoryEntry> {
        ensureLoaded()
        if (cache.lastOrNull()?.timestampMillis != entry.timestampMillis) {
            cache.add(entry)
            while (cache.size > MAX_ENTRIES) {
                cache.removeAt(0)
            }
            persistAsync(cache.toList())
        }
        return cache.toList()
    }

    @Synchronized
    fun clear() {
        ensureLoaded()
        cache.clear()
        ioExecutor.execute { runCatching { prefs.edit { remove(KEY_ENTRIES) } } }
    }

    private fun ensureLoaded() {
        if (loadedFromDisk) return
        cache.addAll(readFromDisk())
        loadedFromDisk = true
    }

    private fun readFromDisk(): List<ScanHistoryEntry> {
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

    private fun persistAsync(entries: List<ScanHistoryEntry>) {
        val payload = encode(entries)
        ioExecutor.execute {
            runCatching { prefs.edit { putString(KEY_ENTRIES, payload) } }
        }
    }

    private fun encode(entries: List<ScanHistoryEntry>): String {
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
        return array.toString()
    }

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (has(key)) optInt(key) else null

    private companion object {
        const val KEY_ENTRIES = "entries"
        const val MAX_ENTRIES = 50
    }
}
