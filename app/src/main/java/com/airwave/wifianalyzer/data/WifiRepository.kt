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
import android.net.NetworkRequest
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.airwave.wifianalyzer.domain.ChannelUtils
import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.LocationPermissionLevel
import com.airwave.wifianalyzer.domain.model.ScannedWifiAp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicLong

enum class ScanTriggerResult {
    STARTED,
    THROTTLED,
    NO_PERMISSION,
    LOCATION_OFF,
    WIFI_DISABLED
}

data class WifiSnapshot(
    val locationPermissionLevel: LocationPermissionLevel,
    val isLocationEnabled: Boolean,
    val isWifiEnabled: Boolean,
    val connected: ConnectedWifiInfo?,
    val scanResults: List<ScannedWifiAp>,
    val lastScanUpdatedMillis: Long?,
    val isThrottled: Boolean,
    val isScanning: Boolean,
    /**
     * Monotonic id assigned by the repository. The ViewModel uses it to drop
     * stale snapshots that arrive after a newer one.
     */
    val sequence: Long = 0L
)

private data class ScanRead(
    val aps: List<ScannedWifiAp>,
    val updatedMillis: Long?
)

class WifiRepository(private val context: Context) {

    private val wifiManager: WifiManager? =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val connectivityManager: ConnectivityManager? =
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val locationManager: LocationManager? =
        context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    private val recentScanTimestamps = ArrayDeque<Long>()
    private val scanThrottleLock = Any()

    @Volatile
    private var throttledUntilElapsedMillis: Long = 0L

    @Volatile
    private var latestCallbackWifiInfo: WifiInfo? = null

    @Volatile
    private var scanInProgress: Boolean = false

    @Volatile
    private var scanStartedElapsedMillis: Long = 0L

    private val snapshotSequence = AtomicLong(0L)

    private fun isScanningNow(): Boolean {
        if (!scanInProgress) return false
        val started = scanStartedElapsedMillis
        if (started > 0L && SystemClock.elapsedRealtime() - started > SCAN_TIMEOUT_MS) {
            scanInProgress = false
            scanStartedElapsedMillis = 0L
            return false
        }
        return true
    }

    private fun isCurrentlyThrottled(): Boolean {
        val until = throttledUntilElapsedMillis
        if (until <= 0L) return false
        return SystemClock.elapsedRealtime() < until
    }

    fun locationPermissionLevel(): LocationPermissionLevel {
        val fineGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!fineGranted) {
            return if (coarseGranted) {
                LocationPermissionLevel.COARSE_ONLY
            } else {
                LocationPermissionLevel.NONE
            }
        }

        // Android 13+ additionally gates WifiManager behind the nearby-devices
        // permission. Treat a missing grant as "not ready" so the UI asks for
        // it instead of silently returning an empty scan list.
        if (requiresNearbyWifiDevices() && !hasNearbyWifiDevicesPermission()) {
            return LocationPermissionLevel.NONE
        }

        return LocationPermissionLevel.FINE
    }

    /** Android 13+ needs NEARBY_WIFI_DEVICES before any WifiManager call. */
    fun requiresNearbyWifiDevices(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun hasNearbyWifiDevicesPermission(): Boolean =
        !requiresNearbyWifiDevices() || ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.NEARBY_WIFI_DEVICES
        ) == PackageManager.PERMISSION_GRANTED

    fun isLocationEnabled(): Boolean {
        val lm = locationManager ?: return false
        return LocationManagerCompat.isLocationEnabled(lm)
    }

    fun isWifiEnabled(): Boolean = wifiManager?.isWifiEnabled == true

    fun is6GhzSupported(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            runCatching { wifiManager?.is6GHzBandSupported == true }.getOrDefault(false)

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    fun activeWifiNetwork(): Network? {
        val wm = wifiManager ?: return null
        val cm = connectivityManager ?: return null
        val wifiNetworks = collectWifiNetworks(cm)
        val wifiInfo = selectPrimaryWifiInfo(wm, wifiNetworks)
        return findMatchedWifiNetworkAndCaps(wifiNetworks, wifiInfo)?.first
    }

    suspend fun readConnectedOnly(): ConnectedWifiInfo? = withContext(Dispatchers.IO) {
        if (!isWifiEnabled()) return@withContext null
        readConnectedWifiInfo(locationPermissionLevel())
    }

    fun observeWifiUpdates(): Flow<WifiSnapshot> = callbackFlow {
        var lastUpdatedMillis: Long? = null
        var cachedScanResults: List<ScannedWifiAp> = emptyList()
        var cachedScanTimestamp: Long? = null
        var pendingEmit: Job? = null
        val emitMutex = Mutex()

        suspend fun emitCurrent(readScan: Boolean = false) = emitMutex.withLock {
            if (readScan) {
                val scan = withContext(Dispatchers.IO) { readScanResults() }
                cachedScanResults = scan.aps
                if (scan.updatedMillis != null) {
                    cachedScanTimestamp = scan.updatedMillis
                }
                lastUpdatedMillis = cachedScanTimestamp
            }
            val snapshot = withContext(Dispatchers.IO) {
                buildSnapshot(
                    scanResults = cachedScanResults,
                    lastUpdatedMillis = lastUpdatedMillis,
                    isThrottled = isCurrentlyThrottled(),
                    isScanning = isScanningNow()
                )
            }
            trySend(snapshot)
        }

        fun scheduleEmit(delayMs: Long = 300L) {
            pendingEmit?.cancel()
            pendingEmit = launch {
                delay(delayMs)
                emitCurrent(readScan = false)
            }
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    WifiManager.SCAN_RESULTS_AVAILABLE_ACTION -> {
                        val updated = intent.getBooleanExtra(
                            WifiManager.EXTRA_RESULTS_UPDATED,
                            true
                        )
                        scanInProgress = false
                        scanStartedElapsedMillis = 0L
                        if (updated) {
                            throttledUntilElapsedMillis = 0L
                            pendingEmit?.cancel()
                            launch { emitCurrent(readScan = true) }
                        } else {
                            throttledUntilElapsedMillis =
                                SystemClock.elapsedRealtime() + THROTTLE_BANNER_TTL_MS
                            launch { emitCurrent(readScan = false) }
                        }
                    }
                    WifiManager.WIFI_STATE_CHANGED_ACTION -> {
                        val wifiState = intent.getIntExtra(
                            WifiManager.EXTRA_WIFI_STATE,
                            WifiManager.WIFI_STATE_UNKNOWN
                        )
                        if (wifiState != WifiManager.WIFI_STATE_ENABLED) {
                            scanInProgress = false
                            scanStartedElapsedMillis = 0L
                        }
                        scheduleEmit()
                    }
                    WifiManager.NETWORK_STATE_CHANGED_ACTION,
                    WifiManager.RSSI_CHANGED_ACTION,
                    LocationManager.PROVIDERS_CHANGED_ACTION -> {
                        scheduleEmit()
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

        // A lost SCAN_RESULTS_AVAILABLE broadcast must not leave the UI stuck on
        // "scanning" forever. Clear the flag after a bounded timeout and emit a
        // fresh snapshot so the button becomes usable again.
        val scanWatchdog = launch {
            while (isActive) {
                delay(1_000L)
                if (!scanInProgress) continue
                val started = scanStartedElapsedMillis
                if (started > 0L &&
                    SystemClock.elapsedRealtime() - started > SCAN_TIMEOUT_MS
                ) {
                    scanInProgress = false
                    scanStartedElapsedMillis = 0L
                    emitCurrent(readScan = false)
                }
            }
        }

        val wifiNetworkCallback = createWifiNetworkCallback(
            onWifiCapabilities = { info ->
                latestCallbackWifiInfo = info
                scheduleEmit()
            },
            onNetworkChanged = {
                scheduleEmit()
            },
            onNetworkLost = {
                latestCallbackWifiInfo = null
                scheduleEmit()
            }
        )
        val wifiRequest = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        runCatching {
            connectivityManager?.registerNetworkCallback(wifiRequest, wifiNetworkCallback)
        }

        // Read the cached scan once at start, but keep its real timestamp instead of
        // pretending the results were produced "just now".
        if (locationPermissionLevel() == LocationPermissionLevel.FINE && isWifiEnabled()) {
            val cached = withContext(Dispatchers.IO) { readScanResults() }
            cachedScanResults = cached.aps
            cachedScanTimestamp = cached.updatedMillis
            lastUpdatedMillis = cachedScanTimestamp
        }
        emitCurrent(readScan = false)

        awaitClose {
            pendingEmit?.cancel()
            scanWatchdog.cancel()
            latestCallbackWifiInfo = null
            runCatching { context.unregisterReceiver(receiver) }
            runCatching { connectivityManager?.unregisterNetworkCallback(wifiNetworkCallback) }
        }
    }

    suspend fun getCurrentSnapshot(lastUpdatedMillis: Long?): WifiSnapshot =
        withContext(Dispatchers.IO) {
            val scan = readScanResults()
            buildSnapshot(
                scanResults = scan.aps,
                lastUpdatedMillis = scan.updatedMillis ?: lastUpdatedMillis,
                // Report the live throttle window only. Reusing a previously
                // throttled state kept the banner alive after the window ended.
                isThrottled = isCurrentlyThrottled(),
                isScanning = isScanningNow()
            )
        }

    @Suppress("DEPRECATION")
    fun triggerScan(): ScanTriggerResult {
        if (locationPermissionLevel() != LocationPermissionLevel.FINE) {
            return ScanTriggerResult.NO_PERMISSION
        }
        if (!isLocationEnabled()) return ScanTriggerResult.LOCATION_OFF
        val wm = wifiManager ?: return ScanTriggerResult.WIFI_DISABLED
        if (!wm.isWifiEnabled) return ScanTriggerResult.WIFI_DISABLED

        val nowElapsed = SystemClock.elapsedRealtime()
        synchronized(scanThrottleLock) {
            while (recentScanTimestamps.isNotEmpty() && nowElapsed - recentScanTimestamps.first() > 120_000L) {
                recentScanTimestamps.removeFirst()
            }

            // Respect Android's 4 scans per 2 minutes foreground throttle
            if (recentScanTimestamps.size >= 4) {
                throttledUntilElapsedMillis = nowElapsed + THROTTLE_BANNER_TTL_MS
                return ScanTriggerResult.THROTTLED
            }
        }

        val started = runCatching { wm.startScan() }.getOrDefault(false)
        return if (started) {
            synchronized(scanThrottleLock) {
                recentScanTimestamps.addLast(nowElapsed)
            }
            throttledUntilElapsedMillis = 0L
            scanStartedElapsedMillis = nowElapsed
            scanInProgress = true
            ScanTriggerResult.STARTED
        } else {
            scanInProgress = false
            scanStartedElapsedMillis = 0L
            throttledUntilElapsedMillis = nowElapsed + THROTTLE_BANNER_TTL_MS
            ScanTriggerResult.THROTTLED
        }
    }

    private fun createWifiNetworkCallback(
        onWifiCapabilities: (WifiInfo?) -> Unit,
        onNetworkChanged: () -> Unit,
        onNetworkLost: () -> Unit
    ): ConnectivityManager.NetworkCallback {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ConnectivityManager.NetworkCallback.FLAG_INCLUDE_LOCATION_INFO
        } else {
            0
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            object : ConnectivityManager.NetworkCallback(flags) {
                override fun onAvailable(network: Network) = onNetworkChanged()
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
                override fun onAvailable(network: Network) = onNetworkChanged()
                override fun onLost(network: Network) = onNetworkLost()
                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val info = networkCapabilities.transportInfo as? WifiInfo
                        onWifiCapabilities(info)
                    } else {
                        onNetworkChanged()
                    }
                }
            }
        }
    }

    private fun buildSnapshot(
        scanResults: List<ScannedWifiAp>,
        lastUpdatedMillis: Long?,
        isThrottled: Boolean,
        isScanning: Boolean
    ): WifiSnapshot {
        val permissionLevel = locationPermissionLevel()
        val locOn = isLocationEnabled()
        val wifiOn = isWifiEnabled()

        val rawConnected = if (wifiOn) readConnectedWifiInfo(permissionLevel) else null
        val scannedAps = if (permissionLevel == LocationPermissionLevel.FINE && locOn && wifiOn) {
            applyConnectedFlags(scanResults, rawConnected)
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
            locationPermissionLevel = permissionLevel,
            isLocationEnabled = locOn,
            isWifiEnabled = wifiOn,
            connected = enrichedConnected,
            scanResults = scannedAps,
            lastScanUpdatedMillis = lastUpdatedMillis,
            isThrottled = isThrottled,
            isScanning = isScanning,
            sequence = snapshotSequence.incrementAndGet()
        )
    }

    private fun applyConnectedFlags(
        networks: List<ScannedWifiAp>,
        connected: ConnectedWifiInfo?
    ): List<ScannedWifiAp> {
        if (connected == null) {
            return networks.map { it.copy(isConnected = false) }
        }

        val connectedBssid = connected.bssid
        if (connectedBssid != null) {
            return networks.map { ap ->
                ap.copy(isConnected = ap.bssid.equals(connectedBssid, ignoreCase = true))
            }
        }

        if (!connected.ssid.startsWith("Wi-Fi Terhubung") && networks.none { it.isConnected }) {
            val fallbackIndex = networks.indices
                .filter { idx ->
                    val ap = networks[idx]
                    ap.ssid.equals(connected.ssid, ignoreCase = true) &&
                        ap.band == connected.band &&
                        ap.channel == connected.channel
                }
                .minByOrNull { idx -> kotlin.math.abs(networks[idx].rssiDbm - connected.rssiDbm) }

            if (fallbackIndex != null) {
                return networks.mapIndexed { idx, ap ->
                    if (idx == fallbackIndex) ap.copy(isConnected = true) else ap
                }
            }
        }

        return networks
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
    private fun collectWifiNetworks(cm: ConnectivityManager?): List<Pair<Network, NetworkCapabilities>> =
        cm?.allNetworks
            ?.mapNotNull { network ->
                cm.getNetworkCapabilities(network)?.let { caps -> network to caps }
            }
            ?.filter { (_, caps) ->
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            }
            .orEmpty()

    @Suppress("DEPRECATION")
    private fun selectPrimaryWifiInfo(
        wm: WifiManager,
        wifiNetworks: List<Pair<Network, NetworkCapabilities>>
    ): WifiInfo? {
        val legacyWifiInfo = wm.connectionInfo
        val callbackInfo = latestCallbackWifiInfo
        val capabilitiesInfos = wifiNetworks.mapNotNull { (_, caps) ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                caps.transportInfo as? WifiInfo
            } else {
                null
            }
        }

        // Legacy connectionInfo is the most authoritative identity source; fall back to
        // callback/capabilities info when Android redacts it without location access.
        return (listOf(legacyWifiInfo, callbackInfo) + capabilitiesInfos)
            .firstOrNull { !isRedactedWifiInfo(it) }
            ?: legacyWifiInfo
            ?: capabilitiesInfos.firstOrNull()
    }

    @Suppress("DEPRECATION")
    private fun findMatchedWifiNetworkAndCaps(
        wifiNetworks: List<Pair<Network, NetworkCapabilities>>,
        wifiInfo: WifiInfo?
    ): Pair<Network, NetworkCapabilities>? {
        if (wifiNetworks.isEmpty()) return null
        val matched = if (wifiInfo != null) {
            wifiNetworks.firstOrNull { (_, caps) ->
                val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    caps.transportInfo as? WifiInfo
                } else {
                    null
                }
                info != null && (
                    (wifiInfo.networkId != -1 && info.networkId == wifiInfo.networkId) ||
                        (!isRedactedWifiInfo(info) &&
                            !isRedactedWifiInfo(wifiInfo) &&
                            info.ssid == wifiInfo.ssid &&
                            info.bssid == wifiInfo.bssid)
                    )
            }
        } else {
            null
        }

        return matched
            ?: wifiNetworks.firstOrNull { (_, caps) ->
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            }
            ?: wifiNetworks.firstOrNull { (_, caps) ->
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            }
            ?: wifiNetworks.firstOrNull()
    }

    @Suppress("DEPRECATION")
    @SuppressLint("MissingPermission")
    private fun readConnectedWifiInfo(permissionLevel: LocationPermissionLevel): ConnectedWifiInfo? {
        val wm = wifiManager ?: return null
        val cm = connectivityManager

        val wifiNetworks = collectWifiNetworks(cm)
        val wifiInfo = selectPrimaryWifiInfo(wm, wifiNetworks) ?: return null

        val matchedPair = findMatchedWifiNetworkAndCaps(wifiNetworks, wifiInfo)
        val wifiNetwork = matchedPair?.first
        val wifiCaps = matchedPair?.second
        val isWifiTransport = wifiNetwork != null

        if (wifiInfo.networkId == -1 && !isWifiTransport) {
            return null
        }

        val rawSsid = wifiInfo.ssid
        val cleanSsid = cleanSsid(rawSsid, permissionLevel == LocationPermissionLevel.FINE)
        val bssid = wifiInfo.bssid?.takeIf {
            it.isNotBlank() && it != "02:00:00:00:00:00"
        }
        val rssi = wifiInfo.rssi.takeIf { it in -127..-1 } ?: -100
        val freq = wifiInfo.frequency.takeIf { it > 0 } ?: 0
        val channel = ChannelUtils.frequencyToChannel(freq)
        val band = ChannelUtils.frequencyToBand(freq)
        val linkSpeed = wifiInfo.linkSpeed.takeIf { it > 0 } ?: 0

        if (freq == 0 && rssi <= -100) return null

        val txSpeed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            wifiInfo.txLinkSpeedMbps.takeIf { it > 0 }
        } else {
            null
        }
        val rxSpeed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            wifiInfo.rxLinkSpeedMbps.takeIf { it > 0 }
        } else {
            null
        }
        val wifiStandard = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            mapWifiStandard(wifiInfo.wifiStandard, band)
        } else {
            null
        }

        val securityType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            mapWifiInfoSecurityType(wifiInfo.currentSecurityType)
        } else {
            "Terhubung"
        }

        val linkProps = wifiNetwork?.let { cm?.getLinkProperties(it) }
        val dhcpInfo = runCatching { wm.dhcpInfo }.getOrNull()
        val gatewayIp = linkProps?.routes
            ?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway?.hostAddress
            ?: intToIp(dhcpInfo?.gateway ?: 0)

        val localIp = linkProps?.linkAddresses
            ?.firstOrNull { it.address is Inet4Address }
            ?.address?.hostAddress
            ?: intToIp(dhcpInfo?.ipAddress ?: 0)

        val dnsServers = linkProps?.dnsServers
            ?.mapNotNull { it.hostAddress }
            ?.distinct()
            .orEmpty()
        val hasCaptivePortal = wifiCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) == true
        val hasValidatedInternet = wifiCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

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
            ipAddress = localIp,
            txLinkSpeedMbps = txSpeed,
            rxLinkSpeedMbps = rxSpeed,
            wifiStandard = wifiStandard,
            dnsServers = dnsServers,
            hasCaptivePortal = hasCaptivePortal,
            hasValidatedInternet = hasValidatedInternet
        )
    }

    @SuppressLint("MissingPermission")
    private fun readScanResults(): ScanRead {
        val wm = wifiManager ?: return ScanRead(emptyList(), null)
        val results: List<ScanResult> = runCatching { wm.scanResults }.getOrDefault(emptyList())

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
                    isConnected = false,
                    centerFreq0Mhz = sr.centerFreq0
                )
            }
            .sortedByDescending { it.rssiDbm }

        val latestTimestampUs = results.maxOfOrNull { it.timestamp } ?: 0L
        val nowElapsedUs = SystemClock.elapsedRealtime() * 1000L
        val ageUs = nowElapsedUs - latestTimestampUs
        val updatedMillis = if (latestTimestampUs > 0 && ageUs in 0..86_400_000_000L) {
            System.currentTimeMillis() - ageUs / 1000L
        } else {
            null
        }

        return ScanRead(mapped, updatedMillis)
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

    private fun cleanSsid(rawSsid: String?, hasFinePermission: Boolean): String {
        val trimmed = rawSsid?.removeSurrounding("\"")?.trim().orEmpty()
        return when {
            trimmed.isEmpty() || trimmed == "<unknown ssid>" -> {
                if (!hasFinePermission) {
                    "Wi-Fi Terhubung (Izin lokasi presisi diperlukan)"
                } else {
                    "Wi-Fi Terhubung"
                }
            }
            else -> trimmed
        }
    }

    private fun mapChannelWidth(widthCode: Int): Int {
        val width320 = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ScanResult.CHANNEL_WIDTH_320MHZ
        } else {
            -1
        }
        return when (widthCode) {
            ScanResult.CHANNEL_WIDTH_40MHZ -> 40
            ScanResult.CHANNEL_WIDTH_80MHZ -> 80
            ScanResult.CHANNEL_WIDTH_160MHZ,
            ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> 160
            width320 -> 320
            else -> 20
        }
    }

    private fun mapWifiStandard(standard: Int, band: com.airwave.wifianalyzer.domain.model.WifiBand): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            standard == ScanResult.WIFI_STANDARD_11BE
        ) {
            return "Wi-Fi 7"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return when (standard) {
                ScanResult.WIFI_STANDARD_LEGACY -> "Wi-Fi Legacy"
                ScanResult.WIFI_STANDARD_11N -> "Wi-Fi 4"
                ScanResult.WIFI_STANDARD_11AC -> "Wi-Fi 5"
                ScanResult.WIFI_STANDARD_11AX -> {
                    if (band == com.airwave.wifianalyzer.domain.model.WifiBand.BAND_6_GHZ) {
                        "Wi-Fi 6E"
                    } else {
                        "Wi-Fi 6"
                    }
                }
                else -> null
            }
        }
        return null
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

    private companion object {
        const val SCAN_TIMEOUT_MS = 20_000L
        const val THROTTLE_BANNER_TTL_MS = 20_000L
    }
}
