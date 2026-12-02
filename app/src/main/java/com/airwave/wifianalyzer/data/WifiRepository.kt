package com.airwave.wifianalyzer.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.airwave.wifianalyzer.domain.ChannelUtils
import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.ScannedWifiAp
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.net.Inet4Address
import java.nio.ByteBuffer
import java.nio.ByteOrder

enum class ScanTriggerResult {
    STARTED,
    THROTTLED,
    NO_PERMISSION,
    LOCATION_OFF,
    WIFI_DISABLED
}

data class WifiSnapshot(
    val hasLocationPermission: Boolean,
    val isLocationEnabled: Boolean,
    val isWifiEnabled: Boolean,
    val connected: ConnectedWifiInfo?,
    val scanResults: List<ScannedWifiAp>,
    val lastScanUpdatedMillis: Long?,
    val isThrottled: Boolean
)

class WifiRepository(private val context: Context) {

    private val wifiManager: WifiManager? =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val connectivityManager: ConnectivityManager? =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val locationManager: LocationManager? =
        context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private val recentScanTimestamps = ArrayDeque<Long>()

    @Volatile
    private var latestCallbackWifiInfo: WifiInfo? = null

    fun hasLocationPermission(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fineGranted || coarseGranted
    }

    fun isLocationEnabled(): Boolean {
        val lm = locationManager ?: return false
        return LocationManagerCompat.isLocationEnabled(lm)
    }

    fun isWifiEnabled(): Boolean = wifiManager?.isWifiEnabled == true

    fun observeWifiUpdates(): Flow<WifiSnapshot> = callbackFlow {
        var lastUpdatedMillis: Long? = null
        var lastThrottled = false

        fun emitCurrent() {
            trySend(
                buildSnapshot(
                    lastUpdatedMillis = lastUpdatedMillis,
                    isThrottled = lastThrottled
                )
            )
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    WifiManager.SCAN_RESULTS_AVAILABLE_ACTION -> {
                        val updated = intent.getBooleanExtra(
                            WifiManager.EXTRA_RESULTS_UPDATED,
                            true
                        )
                        if (updated) {
                            lastUpdatedMillis = System.currentTimeMillis()
                            lastThrottled = false
                        } else {
                            lastThrottled = true
                        }
                        emitCurrent()
                    }
                    WifiManager.WIFI_STATE_CHANGED_ACTION,
                    WifiManager.NETWORK_STATE_CHANGED_ACTION,
                    WifiManager.RSSI_CHANGED_ACTION,
                    LocationManager.PROVIDERS_CHANGED_ACTION -> {
                        emitCurrent()
                    }
                }
            }
        }

        val filter = IntentFilter().apply {
            addAction(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
            addAction(WifiManager.RSSI_CHANGED_ACTION)
            addAction(LocationManager.PROVIDERS_CHANGED_ACTION)
        }

        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        val networkCallback = createNetworkCallback(
            onWifiCapabilities = { info ->
                latestCallbackWifiInfo = info
                emitCurrent()
            },
            onNetworkUpdated = {
                emitCurrent()
            },
            onNetworkLost = {
                latestCallbackWifiInfo = null
                emitCurrent()
            }
        )

        runCatching {
            connectivityManager?.registerDefaultNetworkCallback(networkCallback)
        }

        // Initial snapshot immediately upon collection
        if (hasLocationPermission() && isWifiEnabled()) {
            val cached = readScanResultsSafe(null)
            if (cached.isNotEmpty()) {
                lastUpdatedMillis = System.currentTimeMillis()
            }
        }
        emitCurrent()

        awaitClose {
            latestCallbackWifiInfo = null
            runCatching { context.unregisterReceiver(receiver) }
            runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
        }
    }

    fun getCurrentSnapshot(lastUpdatedMillis: Long?, isThrottled: Boolean): WifiSnapshot =
        buildSnapshot(lastUpdatedMillis, isThrottled)

    @Suppress("DEPRECATION")
    fun triggerScan(): ScanTriggerResult {
        if (!hasLocationPermission()) return ScanTriggerResult.NO_PERMISSION
        if (!isLocationEnabled()) return ScanTriggerResult.LOCATION_OFF
        val wm = wifiManager ?: return ScanTriggerResult.WIFI_DISABLED
        if (!wm.isWifiEnabled) return ScanTriggerResult.WIFI_DISABLED

        val now = System.currentTimeMillis()
        while (recentScanTimestamps.isNotEmpty() && now - recentScanTimestamps.first() > 120_000L) {
            recentScanTimestamps.removeFirst()
        }

        // Respect Android's 4 scans per 2 minutes foreground throttle
        if (recentScanTimestamps.size >= 4) {
            return ScanTriggerResult.THROTTLED
        }

        val started = runCatching { wm.startScan() }.getOrDefault(false)
        return if (started) {
            recentScanTimestamps.addLast(now)
            ScanTriggerResult.STARTED
        } else {
            ScanTriggerResult.THROTTLED
        }
    }

    private fun createNetworkCallback(
        onWifiCapabilities: (WifiInfo?) -> Unit,
        onNetworkUpdated: () -> Unit,
        onNetworkLost: () -> Unit
    ): ConnectivityManager.NetworkCallback {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ConnectivityManager.NetworkCallback.FLAG_INCLUDE_LOCATION_INFO
        } else {
            0
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            object : ConnectivityManager.NetworkCallback(flags) {
                override fun onAvailable(network: Network) = onNetworkUpdated()
                override fun onLost(network: Network) = onNetworkLost()
                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    val info = networkCapabilities.transportInfo as? WifiInfo
                    onWifiCapabilities(info)
                }
            }
        } else {
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = onNetworkUpdated()
                override fun onLost(network: Network) = onNetworkLost()
                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val info = networkCapabilities.transportInfo as? WifiInfo
                        onWifiCapabilities(info)
                    } else {
                        onNetworkUpdated()
                    }
                }
            }
        }
    }

    private fun buildSnapshot(lastUpdatedMillis: Long?, isThrottled: Boolean): WifiSnapshot {
        val perm = hasLocationPermission()
        val locOn = isLocationEnabled()
        val wifiOn = isWifiEnabled()

        val rawConnected = if (wifiOn) readConnectedWifiInfo(perm) else null
        val scannedAps = if (perm && locOn && wifiOn) {
            readScanResultsSafe(rawConnected)
        } else {
            emptyList()
        }

        val enrichedConnected = rawConnected?.let { info ->
            val matchingAp = scannedAps.firstOrNull { it.isConnected }
                ?: scannedAps.firstOrNull {
                    info.bssid != null && it.bssid.equals(info.bssid, ignoreCase = true)
                }
            if (matchingAp != null) {
                info.copy(
                    bssid = info.bssid ?: matchingAp.bssid.takeIf { it.isNotBlank() },
                    channelWidthMhz = info.channelWidthMhz ?: matchingAp.channelWidthMhz,
                    securityType = if (info.securityType == "Terhubung") matchingAp.securityType else info.securityType
                )
            } else {
                info
            }
        }

        return WifiSnapshot(
            hasLocationPermission = perm,
            isLocationEnabled = locOn,
            isWifiEnabled = wifiOn,
            connected = enrichedConnected,
            scanResults = scannedAps,
            lastScanUpdatedMillis = lastUpdatedMillis,
            isThrottled = isThrottled
        )
    }

    private fun isRedactedWifiInfo(info: WifiInfo?): Boolean {
        if (info == null) return true
        val bssid = info.bssid
        val ssid = info.ssid
        return bssid.isNullOrBlank() ||
            bssid == "02:00:00:00:00:00" ||
            ssid.isNullOrBlank() ||
            ssid == "<unknown ssid>"
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun readConnectedWifiInfo(hasPermission: Boolean): ConnectedWifiInfo? {
        val wm = wifiManager ?: return null
        val cm = connectivityManager

        val activeNetwork = cm?.activeNetwork
        val capabilities = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val isWifiTransport = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

        val capWifiInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            capabilities?.transportInfo as? WifiInfo
        } else {
            null
        }
        val legacyWifiInfo = wm.connectionInfo
        val callbackInfo = latestCallbackWifiInfo

        val wifiInfo: WifiInfo? = listOf(callbackInfo, capWifiInfo, legacyWifiInfo)
            .firstOrNull { !isRedactedWifiInfo(it) }
            ?: capWifiInfo
            ?: legacyWifiInfo

        if (wifiInfo == null || (wifiInfo.networkId == -1 && !isWifiTransport)) {
            return null
        }

        val rawSsid = wifiInfo.ssid
        val cleanSsid = cleanSsid(rawSsid, hasPermission)
        val bssid = wifiInfo.bssid?.takeIf {
            it.isNotBlank() && it != "02:00:00:00:00:00"
        }
        val rssi = wifiInfo.rssi.takeIf { it in -127..-1 } ?: -100
        val freq = wifiInfo.frequency.takeIf { it > 0 } ?: 0
        val channel = ChannelUtils.frequencyToChannel(freq)
        val band = ChannelUtils.frequencyToBand(freq)
        val linkSpeed = wifiInfo.linkSpeed.takeIf { it > 0 } ?: 0

        if (freq == 0 && rssi <= -100) return null

        val securityType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            mapWifiInfoSecurityType(wifiInfo.currentSecurityType)
        } else {
            "Terhubung"
        }

        val linkProps = activeNetwork?.let { cm.getLinkProperties(it) }
        val gatewayIp = linkProps?.routes
            ?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway?.hostAddress
            ?: intToIp(wm.dhcpInfo?.gateway ?: 0)

        val localIp = linkProps?.linkAddresses
            ?.firstOrNull { it.address is Inet4Address }
            ?.address?.hostAddress
            ?: intToIp(wm.dhcpInfo?.ipAddress ?: 0)

        return ConnectedWifiInfo(
            ssid = cleanSsid,
            bssid = bssid,
            rssiDbm = rssi,
            linkSpeedMbps = linkSpeed,
            frequencyMhz = freq,
            channel = channel,
            band = band,
            channelWidthMhz = null,
            securityType = securityType,
            gatewayIp = gatewayIp,
            ipAddress = localIp
        )
    }

    @SuppressLint("MissingPermission")
    private fun readScanResultsSafe(connected: ConnectedWifiInfo?): List<ScannedWifiAp> {
        val wm = wifiManager ?: return emptyList()
        val results: List<ScanResult> = runCatching { wm.scanResults }.getOrDefault(emptyList())
        val connectedBssid = connected?.bssid

        val mapped = results
            .filter { it.frequency > 0 && it.level in -120..-1 }
            .map { sr ->
                val ssid = extractScanSsid(sr)
                val bssid = sr.BSSID ?: ""
                val band = ChannelUtils.frequencyToBand(sr.frequency)
                val channel = ChannelUtils.frequencyToChannel(sr.frequency)
                ScannedWifiAp(
                    ssid = ssid,
                    bssid = bssid,
                    rssiDbm = sr.level,
                    frequencyMhz = sr.frequency,
                    channel = channel,
                    band = band,
                    channelWidthMhz = mapChannelWidth(sr.channelWidth),
                    securityType = ChannelUtils.parseSecurityFromCapabilities(sr.capabilities ?: ""),
                    isConnected = connectedBssid != null && bssid.equals(connectedBssid, ignoreCase = true)
                )
            }
            .sortedByDescending { it.rssiDbm }

        // Fallback if BSSID was redacted: match single closest-RSSI AP with same SSID, band & channel
        if (connected != null && connectedBssid == null &&
            !connected.ssid.startsWith("Wi-Fi Terhubung") &&
            mapped.none { it.isConnected }
        ) {
            val fallbackIndex = mapped.indices
                .filter { idx ->
                    val ap = mapped[idx]
                    ap.ssid.equals(connected.ssid, ignoreCase = true) &&
                        ap.band == connected.band &&
                        ap.channel == connected.channel
                }
                .minByOrNull { idx -> kotlin.math.abs(mapped[idx].rssiDbm - connected.rssiDbm) }

            if (fallbackIndex != null) {
                return mapped.mapIndexed { idx, ap ->
                    if (idx == fallbackIndex) ap.copy(isConnected = true) else ap
                }
            }
        }

        return mapped
    }

    @Suppress("DEPRECATION")
    private fun extractScanSsid(sr: ScanResult): String {
        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            sr.wifiSsid?.toString()?.removeSurrounding("\"")
        } else {
            sr.SSID
        }
        return raw?.takeIf { it.isNotBlank() } ?: "(SSID Tersembunyi)"
    }

    private fun cleanSsid(rawSsid: String?, hasPermission: Boolean): String {
        val trimmed = rawSsid?.removeSurrounding("\"")?.trim().orEmpty()
        return when {
            trimmed.isEmpty() || trimmed == "<unknown ssid>" -> {
                if (!hasPermission) "Wi-Fi Terhubung (Izin lokasi diperlukan)" else "Wi-Fi Terhubung"
            }
            else -> trimmed
        }
    }

    private fun mapChannelWidth(widthCode: Int): Int = when (widthCode) {
        ScanResult.CHANNEL_WIDTH_40MHZ -> 40
        ScanResult.CHANNEL_WIDTH_80MHZ -> 80
        ScanResult.CHANNEL_WIDTH_160MHZ,
        ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> 160
        else -> 20
    }

    private fun mapWifiInfoSecurityType(code: Int): String = when (code) {
        WifiInfo.SECURITY_TYPE_OPEN -> "Open"
        WifiInfo.SECURITY_TYPE_WEP -> "WEP"
        WifiInfo.SECURITY_TYPE_PSK -> "WPA2"
        WifiInfo.SECURITY_TYPE_SAE -> "WPA3"
        WifiInfo.SECURITY_TYPE_EAP,
        WifiInfo.SECURITY_TYPE_EAP_WPA3_ENTERPRISE,
        WifiInfo.SECURITY_TYPE_EAP_WPA3_ENTERPRISE_192_BIT -> "WPA2/WPA3 Enterprise"
        WifiInfo.SECURITY_TYPE_OWE -> "OWE (Enhanced Open)"
        else -> "Terhubung"
    }

    private fun intToIp(ipInt: Int): String? {
        if (ipInt == 0) return null
        val bytes = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(ipInt).array()
        return bytes.joinToString(".") { (it.toInt() and 0xFF).toString() }
    }
}
