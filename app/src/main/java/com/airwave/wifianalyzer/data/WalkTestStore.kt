package com.airwave.wifianalyzer.data

import android.content.Context
import androidx.core.content.edit
import com.airwave.wifianalyzer.domain.model.WalkTestPoint
import com.airwave.wifianalyzer.domain.model.WifiBand
import org.json.JSONArray
import org.json.JSONObject

class WalkTestStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("airwave_walk_test", Context.MODE_PRIVATE)

    fun load(): List<WalkTestPoint> {
        val raw = prefs.getString(KEY_POINTS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        WalkTestPoint(
                            id = obj.optString("id"),
                            label = obj.optString("label"),
                            ssid = obj.optString("ssid"),
                            rssiDbm = obj.optInt("rssiDbm"),
                            channel = obj.optInt("channel"),
                            band = runCatching {
                                WifiBand.valueOf(obj.optString("band"))
                            }.getOrDefault(WifiBand.UNKNOWN),
                            gatewayPingMs = obj.optDouble("gatewayPingMs")
                                .takeIf { obj.has("gatewayPingMs") && !it.isNaN() },
                            timestampMillis = obj.optLong("timestampMillis")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun save(points: List<WalkTestPoint>) {
        val array = JSONArray()
        points.forEach { point ->
            array.put(
                JSONObject().apply {
                    put("id", point.id)
                    put("label", point.label)
                    put("ssid", point.ssid)
                    put("rssiDbm", point.rssiDbm)
                    put("channel", point.channel)
                    put("band", point.band.name)
                    point.gatewayPingMs?.let { put("gatewayPingMs", it) }
                    put("timestampMillis", point.timestampMillis)
                }
            )
        }
        prefs.edit { putString(KEY_POINTS, array.toString()) }
    }

    fun clear() {
        prefs.edit { remove(KEY_POINTS) }
    }

    companion object {
        private const val KEY_POINTS = "points"
    }
}
