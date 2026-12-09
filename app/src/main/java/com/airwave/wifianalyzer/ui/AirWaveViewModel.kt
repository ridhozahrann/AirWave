package com.airwave.wifianalyzer.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.airwave.wifianalyzer.BuildConfig
import com.airwave.wifianalyzer.data.LatencyTestProgress
import com.airwave.wifianalyzer.data.NetworkHealthTester
import com.airwave.wifianalyzer.data.ReportExporter
import com.airwave.wifianalyzer.data.ScanHistoryStore
import com.airwave.wifianalyzer.data.ScanTriggerResult
import com.airwave.wifianalyzer.data.SettingsStore
import com.airwave.wifianalyzer.data.SpeedTester
import com.airwave.wifianalyzer.data.UpdateChecker
import com.airwave.wifianalyzer.data.WalkTestStore
import com.airwave.wifianalyzer.data.WifiRepository
import com.airwave.wifianalyzer.data.WifiSnapshot
import com.airwave.wifianalyzer.domain.ChannelAnalyzer
import com.airwave.wifianalyzer.domain.RelativeTime
import com.airwave.wifianalyzer.domain.model.AppUpdateInfo
import com.airwave.wifianalyzer.domain.model.ChannelAnalysisResult
import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.LatencyProbeResult
import com.airwave.wifianalyzer.domain.model.LocationPermissionLevel
import com.airwave.wifianalyzer.domain.model.ScanHistoryEntry
import com.airwave.wifianalyzer.domain.model.ScannedWifiAp
import com.airwave.wifianalyzer.domain.model.SignalSample
import com.airwave.wifianalyzer.domain.model.SpeedTestProgress
import com.airwave.wifianalyzer.domain.model.SpeedTestResult
import com.airwave.wifianalyzer.domain.model.ThemeMode
import com.airwave.wifianalyzer.domain.model.UpdateCheckResult
import com.airwave.wifianalyzer.domain.model.WalkTestPoint
import com.airwave.wifianalyzer.domain.model.WifiBand
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class AirWaveUiState(
    val locationPermissionLevel: LocationPermissionLevel = LocationPermissionLevel.NONE,
    val isLocationEnabled: Boolean = false,
    val isWifiEnabled: Boolean = false,
    val connected: ConnectedWifiInfo? = null,
    val scanResults: List<ScannedWifiAp> = emptyList(),
    val selectedBand: WifiBand = WifiBand.BAND_24_GHZ,
    val selectedBandAnalysis: ChannelAnalysisResult = ChannelAnalyzer.analyze(
        networks = emptyList(),
        band = WifiBand.BAND_24_GHZ,
        connected = null
    ),
    val lastScanUpdatedMillis: Long? = null,
    val lastUpdatedLabel: String = "Belum pernah dipindai",
    val isThrottled: Boolean = false,
    val isScanning: Boolean = false,
    val throttleMessage: String? = null,
    val isTestingLatency: Boolean = false,
    val latencyProgress: LatencyTestProgress? = null,
    val latencyResult: LatencyProbeResult? = null,
    /** Gateway the current latency result belongs to, so stale pings are not reused. */
    val latencyGatewayIp: String? = null,
    val latencyTestedAtMillis: Long? = null,
    /** Human-readable age of [latencyResult], refreshed by the 5s label ticker. */
    val latencyResultAge: String? = null,
    val isTestingSpeed: Boolean = false,
    val speedProgress: SpeedTestProgress? = null,
    val speedResult: SpeedTestResult? = null,
    val speedTestedAtMillis: Long? = null,
    /** Human-readable age of [speedResult], refreshed by the 5s label ticker. */
    val speedResultAge: String? = null,
    val signalHistory: List<SignalSample> = emptyList(),
    val walkTestPoints: List<WalkTestPoint> = emptyList(),
    val scanHistory: List<ScanHistoryEntry> = emptyList(),
    val updateInfo: AppUpdateInfo? = null,
    val isCheckingUpdate: Boolean = false,
    val isDownloadingUpdate: Boolean = false,
    val updateMessage: String? = null,
    val actionMessage: String? = null,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Periodic scan every minute while the app is visible (opt-in). */
    val isAutoRefreshEnabled: Boolean = false
)

sealed interface AirWaveEvent {
    data class InstallApk(val uri: Uri) : AirWaveEvent
    data class ShareFile(val uri: Uri, val mimeType: String) : AirWaveEvent
    data class OpenUrl(val url: String) : AirWaveEvent
}

class AirWaveViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = WifiRepository(application.applicationContext)
    private val healthTester = NetworkHealthTester()
    private val speedTester = SpeedTester()
    private val updateChecker = UpdateChecker(application.applicationContext)
    private val walkTestStore = WalkTestStore(application.applicationContext)
    private val scanHistoryStore = ScanHistoryStore(application.applicationContext)
    private val settingsStore = SettingsStore(application.applicationContext)

    private val _uiState = MutableStateFlow(
        AirWaveUiState(
            walkTestPoints = walkTestStore.load(),
            scanHistory = scanHistoryStore.load(),
            themeMode = settingsStore.loadThemeMode(),
            isAutoRefreshEnabled = settingsStore.loadAutoRefresh()
        )
    )
    val uiState: StateFlow<AirWaveUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AirWaveEvent>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    private var latencyJob: Job? = null
    private var speedJob: Job? = null
    private var observeJob: Job? = null
    private var labelTickerJob: Job? = null
    private var autoRefreshJob: Job? = null
    private var initialBandSynced = false
    private var lastAppliedSequence = 0L

    /**
     * When the user pressed "Pindai" and our own 4-scans-per-2-minutes window
     * rejected it. The next snapshot would otherwise clear the notice within a
     * second (RSSI broadcasts arrive about once per second) before the user
     * could read it, so the notice is kept alive for a short TTL.
     */
    private var localThrottleAtMillis = 0L

    init {
        startWifiObservation()
    }

    fun startWifiObservation() {
        if (observeJob?.isActive == true) return
        observeJob = viewModelScope.launch {
            repository.observeWifiUpdates().collect { snapshot ->
                applySnapshot(snapshot)
            }
        }
        // Refresh the relative "last updated" label every 5 seconds, but only
        // while the app is visible: stopWifiObservation() cancels the ticker.
        if (labelTickerJob?.isActive != true) {
            labelTickerJob = viewModelScope.launch {
                while (true) {
                    delay(5_000L)
                    _uiState.update { state ->
                        state.copy(
                            lastUpdatedLabel = formatLastUpdated(
                                state.lastScanUpdatedMillis,
                                state.scanResults.isNotEmpty()
                            ),
                            // Result ages tick along with the "last updated" label so
                            // "Tes 3 menit lalu" stays truthful without extra timers.
                            latencyResultAge = formatAge(state.latencyTestedAtMillis),
                            speedResultAge = formatAge(state.speedTestedAtMillis)
                        )
                    }
                }
            }
        }
        // Opt-in periodic scan; starts only while observation is active.
        syncAutoRefreshJob()
    }

    fun stopWifiObservation() {
        observeJob?.cancel()
        observeJob = null
        labelTickerJob?.cancel()
        labelTickerJob = null
        autoRefreshJob?.cancel()
        autoRefreshJob = null
    }

    fun onResumeRefresh() {
        viewModelScope.launch {
            val current = _uiState.value
            val snapshot = repository.getCurrentSnapshot(
                lastUpdatedMillis = current.lastScanUpdatedMillis,
                isThrottled = current.isThrottled
            )
            applySnapshot(snapshot)
        }
    }

    /** Pull-to-refresh: re-read connection state and ask Android for a scan. */
    fun refreshAll() {
        onResumeRefresh()
        requestWifiScan()
    }

    fun requestWifiScan() {
        viewModelScope.launch {
            when (withContext(Dispatchers.IO) { repository.triggerScan() }) {
                ScanTriggerResult.STARTED -> {
                    localThrottleAtMillis = 0L
                    _uiState.update {
                        it.copy(
                            isThrottled = false,
                            isScanning = true,
                            throttleMessage = "Sedang memindai Wi-Fi sekitar…"
                        )
                    }
                }
                ScanTriggerResult.THROTTLED -> {
                    localThrottleAtMillis = System.currentTimeMillis()
                    _uiState.update {
                        it.copy(
                            isThrottled = true,
                            isScanning = false,
                            throttleMessage = THROTTLE_MESSAGE
                        )
                    }
                }
                // A pull-to-refresh that silently does nothing feels broken, so
                // every rejected scan now explains itself through the shared
                // action message (shown as a snackbar on any tab).
                ScanTriggerResult.NO_PERMISSION -> {
                    onResumeRefresh()
                    _uiState.update {
                        it.copy(
                            actionMessage = "Pemindaian dibatalkan: izin lokasi presisi " +
                                "belum diberikan. Berikan izin lalu coba lagi."
                        )
                    }
                }
                ScanTriggerResult.LOCATION_OFF -> {
                    onResumeRefresh()
                    _uiState.update {
                        it.copy(
                            actionMessage = "Pemindaian dibatalkan: lokasi sistem masih mati. " +
                                "Aktifkan lokasi lalu coba lagi."
                        )
                    }
                }
                ScanTriggerResult.WIFI_DISABLED -> {
                    onResumeRefresh()
                    _uiState.update {
                        it.copy(
                            actionMessage = "Pemindaian dibatalkan: Wi-Fi belum aktif. " +
                                "Nyalakan Wi-Fi lalu coba lagi."
                        )
                    }
                }
            }
        }
    }

    fun selectBand(band: WifiBand) {
        initialBandSynced = true
        _uiState.update { state ->
            state.copy(
                selectedBand = band,
                selectedBandAnalysis = ChannelAnalyzer.analyze(
                    networks = state.scanResults,
                    band = band,
                    connected = state.connected
                )
            )
        }
    }

    fun runLatencyTest() {
        if (_uiState.value.isTestingLatency) return
        val gatewayIp = _uiState.value.connected?.gatewayIp
        val totalSteps = if (gatewayIp.isNullOrBlank()) 6 else 11

        latencyJob?.cancel()
        latencyJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isTestingLatency = true,
                    latencyProgress = LatencyTestProgress("Menyiapkan tes…", 0, totalSteps),
                    latencyGatewayIp = gatewayIp
                )
            }
            try {
                val result = healthTester.runTest(gatewayIp = gatewayIp) { progress ->
                    _uiState.update { it.copy(latencyProgress = progress) }
                }
                _uiState.update {
                    it.copy(
                        isTestingLatency = false,
                        latencyProgress = null,
                        latencyResult = result,
                        latencyGatewayIp = gatewayIp,
                        latencyTestedAtMillis = System.currentTimeMillis(),
                        latencyResultAge = "baru saja"
                    )
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        isTestingLatency = false,
                        latencyProgress = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isTestingLatency = false,
                        latencyProgress = null,
                        actionMessage = "Tes koneksi gagal: ${e.message ?: "kesalahan tidak diketahui"}"
                    )
                }
            }
        }
    }

    fun cancelLatencyTest() {
        latencyJob?.cancel()
        latencyJob = null
        _uiState.update {
            it.copy(
                isTestingLatency = false,
                latencyProgress = null
            )
        }
    }

    fun runSpeedTest() {
        if (_uiState.value.isTestingSpeed) return
        speedJob?.cancel()
        speedJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isTestingSpeed = true,
                    speedProgress = SpeedTestProgress("Menyiapkan tes…", 0f)
                )
            }
            try {
                val result = speedTester.run { progress ->
                    _uiState.update { it.copy(speedProgress = progress) }
                }
                _uiState.update {
                    it.copy(
                        isTestingSpeed = false,
                        speedProgress = null,
                        speedResult = result,
                        speedTestedAtMillis = System.currentTimeMillis(),
                        speedResultAge = "baru saja"
                    )
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(isTestingSpeed = false, speedProgress = null)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isTestingSpeed = false,
                        speedProgress = null,
                        actionMessage = "Tes kecepatan gagal: " +
                            (e.message ?: "tidak bisa menghubungi server tes.")
                    )
                }
            }
        }
    }

    fun cancelSpeedTest() {
        speedJob?.cancel()
        speedJob = null
        _uiState.update {
            it.copy(isTestingSpeed = false, speedProgress = null)
        }
    }

    fun checkForUpdates() {
        if (_uiState.value.isCheckingUpdate) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isCheckingUpdate = true, updateMessage = null)
            }
            when (val result = updateChecker.check(BuildConfig.VERSION_CODE)) {
                is UpdateCheckResult.Available -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            updateInfo = result.info,
                            updateMessage = "Versi v${result.info.versionName} tersedia dan bisa dipasang tanpa menghapus aplikasi."
                        )
                    }
                }
                UpdateCheckResult.UpToDate -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            updateInfo = null,
                            updateMessage = "AirWave sudah memakai versi terbaru (v${BuildConfig.VERSION_NAME})."
                        )
                    }
                }
                is UpdateCheckResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            updateMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun downloadUpdate() {
        val info = _uiState.value.updateInfo ?: return
        if (_uiState.value.isDownloadingUpdate) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDownloadingUpdate = true,
                    updateMessage = "Mengunduh pembaruan v${info.versionName}…"
                )
            }
            try {
                val uri = updateChecker.downloadApk(info) { percent ->
                    _uiState.update {
                        it.copy(updateMessage = "Mengunduh pembaruan v${info.versionName}… $percent%")
                    }
                }
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateMessage = "Unduhan selesai. Android akan membuka pemasang aplikasi."
                    )
                }
                _events.emit(AirWaveEvent.InstallApk(uri))
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        updateMessage = "Unduhan gagal: ${e.message ?: "jaringan tidak stabil"}"
                    )
                }
            }
        }
    }

    fun openReleasePage() {
        val url = _uiState.value.updateInfo?.releaseUrl
            ?: "https://github.com/ridhozahrann/AirWave/releases/latest"
        _events.tryEmit(AirWaveEvent.OpenUrl(url))
    }

    fun openRouterAdmin(gatewayIp: String?) {
        val host = gatewayIp?.takeIf { it.isNotBlank() } ?: return
        _events.tryEmit(AirWaveEvent.OpenUrl("http://$host"))
    }

    fun exportCsv() {
        viewModelScope.launch {
            try {
                val current = _uiState.value
                val uri = withContext(Dispatchers.IO) {
                    ReportExporter.exportCsv(
                        context = getApplication(),
                        appVersion = BuildConfig.VERSION_NAME,
                        connected = current.connected,
                        scanResults = current.scanResults,
                        analysis = current.selectedBandAnalysis,
                        walkTestPoints = current.walkTestPoints,
                        scanHistory = current.scanHistory
                    )
                }
                _events.emit(AirWaveEvent.ShareFile(uri, "text/csv"))
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(actionMessage = "Gagal membuat laporan CSV: ${e.message ?: "penyimpanan tidak tersedia"}")
                }
            }
        }
    }

    fun recordWalkTestPoint(label: String) {
        val current = _uiState.value
        val connected = current.connected ?: return
        val cleanLabel = label.trim().ifBlank { "Titik ${current.walkTestPoints.size + 1}" }
        val freshPing = current.latencyResult?.gatewayPingMs
            ?.takeIf { current.latencyGatewayIp == connected.gatewayIp }
        val stalePing = current.latencyResult != null && freshPing == null
        val point = WalkTestPoint(
            id = UUID.randomUUID().toString(),
            label = cleanLabel,
            ssid = connected.ssid,
            rssiDbm = connected.rssiDbm,
            channel = connected.channel,
            band = connected.band,
            gatewayPingMs = freshPing,
            timestampMillis = System.currentTimeMillis()
        )
        val updated = current.walkTestPoints + point
        walkTestStore.save(updated)
        _uiState.update {
            it.copy(
                walkTestPoints = updated,
                actionMessage = if (stalePing) {
                    "Ping router berasal dari jaringan lain, jadi tidak disertakan. Jalankan Tes Koneksi lagi bila ingin mencatat ping untuk titik ini."
                } else {
                    null
                }
            )
        }
    }

    fun removeWalkTestPoint(id: String) {
        val updated = _uiState.value.walkTestPoints.filterNot { it.id == id }
        walkTestStore.save(updated)
        _uiState.update { it.copy(walkTestPoints = updated) }
    }

    fun clearWalkTest() {
        walkTestStore.clear()
        _uiState.update { it.copy(walkTestPoints = emptyList()) }
    }

    fun clearScanHistory() {
        scanHistoryStore.clear()
        _uiState.update { it.copy(scanHistory = emptyList()) }
    }

    fun dismissActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    /** Persists and applies the light/dark theme choice. */
    fun setThemeMode(mode: ThemeMode) {
        settingsStore.saveThemeMode(mode)
        _uiState.update { it.copy(themeMode = mode) }
    }

    /** Persists and applies the opt-in periodic scan. */
    fun setAutoRefreshEnabled(enabled: Boolean) {
        settingsStore.saveAutoRefresh(enabled)
        _uiState.update { it.copy(isAutoRefreshEnabled = enabled) }
        syncAutoRefreshJob()
    }

    /**
     * Starts/stops the periodic scan. One scan per minute stays well under
     * Android's 4-per-2-minutes foreground throttle; any rejection stays
     * silent because the regular banners already explain the reason.
     */
    private fun syncAutoRefreshJob() {
        if (!_uiState.value.isAutoRefreshEnabled || observeJob?.isActive != true) {
            autoRefreshJob?.cancel()
            autoRefreshJob = null
            return
        }
        if (autoRefreshJob?.isActive == true) return
        autoRefreshJob = viewModelScope.launch {
            while (true) {
                delay(AUTO_REFRESH_INTERVAL_MS)
                runCatching {
                    withContext(Dispatchers.IO) { repository.triggerScan() }
                }
            }
        }
    }

    /** Surfaces a one-off message (for example, a failed system intent). */
    fun notifyAction(message: String) {
        _uiState.update { it.copy(actionMessage = message) }
    }

    private fun applySnapshot(snapshot: WifiSnapshot) {
        if (snapshot.sequence > 0L && snapshot.sequence <= lastAppliedSequence) {
            // A delayed emit from the broadcast flow must never overwrite a
            // fresher snapshot produced by onResumeRefresh / pull-to-refresh.
            return
        }
        if (snapshot.sequence > 0L) {
            lastAppliedSequence = snapshot.sequence
        }
        val previous = _uiState.value
        val networkChanged = connectionSignature(previous.connected) !=
            connectionSignature(snapshot.connected)
        if (networkChanged) {
            latencyJob?.cancel()
            latencyJob = null
            // A speed test measures the *current* link; results from the old
            // network must not linger after switching Wi-Fi networks.
            speedJob?.cancel()
            speedJob = null
        }

        val connectedBand = snapshot.connected?.band
        val bandToUse = if (!initialBandSynced &&
            connectedBand != null &&
            connectedBand != WifiBand.UNKNOWN
        ) {
            initialBandSynced = true
            connectedBand
        } else {
            previous.selectedBand
        }

        val updatedMillis = snapshot.lastScanUpdatedMillis ?: previous.lastScanUpdatedMillis
        val analysis = ChannelAnalyzer.analyze(
            networks = snapshot.scanResults,
            band = bandToUse,
            connected = snapshot.connected
        )

        val now = System.currentTimeMillis()
        val localThrottleActive = localThrottleAtMillis > 0L &&
            now - localThrottleAtMillis < LOCAL_THROTTLE_TTL_MS
        val newScanMillis = updatedMillis?.takeIf { millis ->
            millis != previous.lastScanUpdatedMillis && snapshot.scanResults.isNotEmpty()
        }
        val scanHistory = if (newScanMillis != null) {
            scanHistoryStore.append(
                ScanHistoryEntry(
                    timestampMillis = newScanMillis,
                    apCount = snapshot.scanResults.size,
                    connectedSsid = snapshot.connected?.ssid,
                    connectedRssiDbm = snapshot.connected?.rssiDbm,
                    connectedChannel = snapshot.connected?.channel
                )
            )
        } else {
            previous.scanHistory
        }
        val history = if (snapshot.connected != null) {
            val last = previous.signalHistory.lastOrNull()
            if (last == null || now - last.timestampMillis >= 5_000L) {
                (previous.signalHistory + SignalSample(now, snapshot.connected.rssiDbm)).takeLast(36)
            } else {
                previous.signalHistory
            }
        } else if (previous.connected != null) {
            emptyList()
        } else {
            previous.signalHistory
        }

        _uiState.update { state ->
            state.copy(
                locationPermissionLevel = snapshot.locationPermissionLevel,
                isLocationEnabled = snapshot.isLocationEnabled,
                isWifiEnabled = snapshot.isWifiEnabled,
                connected = snapshot.connected,
                scanResults = snapshot.scanResults,
                selectedBand = bandToUse,
                selectedBandAnalysis = analysis,
                lastScanUpdatedMillis = updatedMillis,
                lastUpdatedLabel = formatLastUpdated(updatedMillis, snapshot.scanResults.isNotEmpty()),
                isThrottled = localThrottleActive || snapshot.isThrottled,
                isScanning = snapshot.isScanning,
                throttleMessage = when {
                    snapshot.isScanning -> "Sedang memindai Wi-Fi sekitar…"
                    localThrottleActive -> state.throttleMessage ?: THROTTLE_MESSAGE
                    snapshot.isThrottled -> state.throttleMessage
                        ?: "Android membatasi pemindaian otomatis (maks. 4x per 2 menit) untuk hemat baterai."
                    else -> null
                },
                isTestingLatency = if (networkChanged) false else state.isTestingLatency,
                latencyProgress = if (networkChanged) null else state.latencyProgress,
                latencyResult = if (networkChanged) null else state.latencyResult,
                latencyGatewayIp = if (networkChanged) null else state.latencyGatewayIp,
                latencyTestedAtMillis = if (networkChanged) null else state.latencyTestedAtMillis,
                latencyResultAge = if (networkChanged) null else state.latencyResultAge,
                isTestingSpeed = if (networkChanged) false else state.isTestingSpeed,
                speedProgress = if (networkChanged) null else state.speedProgress,
                speedResult = if (networkChanged) null else state.speedResult,
                speedTestedAtMillis = if (networkChanged) null else state.speedTestedAtMillis,
                speedResultAge = if (networkChanged) null else state.speedResultAge,
                signalHistory = history,
                scanHistory = scanHistory
            )
        }
    }

    private fun connectionSignature(info: ConnectedWifiInfo?): String {
        if (info == null) return "none"
        return listOf(
            info.ssid,
            info.bssid.orEmpty(),
            info.gatewayIp.orEmpty(),
            info.channel,
            info.band.name
        ).joinToString("|")
    }

    private fun formatLastUpdated(timestampMillis: Long?, hasScanData: Boolean): String =
        RelativeTime.lastUpdated(System.currentTimeMillis(), timestampMillis, hasScanData)

    /** Age of a finished latency/speed test, refreshed by the label ticker. */
    private fun formatAge(timestampMillis: Long?): String? =
        RelativeTime.age(System.currentTimeMillis(), timestampMillis)

    private companion object {
        const val THROTTLE_MESSAGE =
            "Pemindaian ditahan sementara oleh Android (batas sistem 4x per 2 menit). " +
                "Menampilkan hasil terbaru yang tersedia."

        /** How long the local "scan throttled" notice stays visible. */
        const val LOCAL_THROTTLE_TTL_MS = 60_000L

        /** Periodic scan interval while auto-refresh is enabled. */
        const val AUTO_REFRESH_INTERVAL_MS = 60_000L
    }
}
