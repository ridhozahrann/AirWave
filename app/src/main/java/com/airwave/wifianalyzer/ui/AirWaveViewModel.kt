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
import com.airwave.wifianalyzer.domain.Troubleshooter
import com.airwave.wifianalyzer.domain.model.AppSettings
import com.airwave.wifianalyzer.domain.model.AppUpdateInfo
import com.airwave.wifianalyzer.domain.model.ChannelAnalysisResult
import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.LatencyProbeResult
import com.airwave.wifianalyzer.domain.model.LocationPermissionLevel
import com.airwave.wifianalyzer.domain.model.OptimizationSnapshot
import com.airwave.wifianalyzer.domain.model.ScanHistoryEntry
import com.airwave.wifianalyzer.domain.model.ScannedWifiAp
import com.airwave.wifianalyzer.domain.model.SignalSample
import com.airwave.wifianalyzer.domain.model.SpeedTestProgress
import com.airwave.wifianalyzer.domain.model.SpeedTestResult
import com.airwave.wifianalyzer.domain.model.ThemePreference
import com.airwave.wifianalyzer.domain.model.UnifiedDiagnosis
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class AirWaveUiState(
    val locationPermissionLevel: LocationPermissionLevel = LocationPermissionLevel.NONE,
    val isLocationEnabled: Boolean = false,
    val isWifiEnabled: Boolean = false,
    val is6GhzHardwareSupported: Boolean = false,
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
    /** Human-readable age of [latencyResult], refreshed by the 5 s label ticker. */
    val latencyResultAge: String? = null,
    val isTestingSpeed: Boolean = false,
    val speedProgress: SpeedTestProgress? = null,
    val speedResult: SpeedTestResult? = null,
    val speedTestedAtMillis: Long? = null,
    val speedResultAge: String? = null,
    val signalHistory: List<SignalSample> = emptyList(),
    val scanHistory: List<ScanHistoryEntry> = emptyList(),
    val walkTestPoints: List<WalkTestPoint> = emptyList(),
    val isRecordingWalkPoint: Boolean = false,
    val updateInfo: AppUpdateInfo? = null,
    val isCheckingUpdate: Boolean = false,
    val isDownloadingUpdate: Boolean = false,
    val downloadProgressPercent: Int? = null,
    val updateMessage: String? = null,
    val actionMessage: String? = null,
    val unifiedDiagnosis: UnifiedDiagnosis? = null,
    val beforeSnapshot: OptimizationSnapshot? = null,
    val settings: AppSettings = AppSettings()
)

sealed interface AirWaveEvent {
    data class InstallApk(val uri: Uri) : AirWaveEvent
    data class ShareFile(val uri: Uri, val mimeType: String) : AirWaveEvent
    data class ShareText(val text: String, val chooserTitle: String) : AirWaveEvent
    data class CopyToClipboard(val label: String, val text: String) : AirWaveEvent
    data class OpenUrl(val url: String) : AirWaveEvent
}

class AirWaveViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = WifiRepository(application.applicationContext)
    private val healthTester = NetworkHealthTester()
    private val updateChecker = UpdateChecker(application.applicationContext)
    private val walkTestStore = WalkTestStore(application.applicationContext)
    private val settingsStore = SettingsStore(application.applicationContext)
    private val scanHistoryStore = ScanHistoryStore(application.applicationContext)
    private val speedTester = SpeedTester()

    private val _uiState = MutableStateFlow(AirWaveUiState())
    val uiState: StateFlow<AirWaveUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AirWaveEvent>(extraBufferCapacity = 4)
    val events = _events.asSharedFlow()

    private var latencyJob: Job? = null
    private var speedJob: Job? = null
    private var autoRefreshJob: Job? = null
    private var observeJob: Job? = null
    private var signalPollJob: Job? = null
    private var downloadJob: Job? = null
    private var initialBandSynced = false
    private var lastAppliedSequence = 0L
    private var latencyConnectionSig: String? = null

    init {
        viewModelScope.launch {
            val (points, settings, before, supports6Ghz, history) = withContext(Dispatchers.IO) {
                InitialLoad(
                    points = walkTestStore.load(),
                    settings = settingsStore.loadSettings(),
                    before = settingsStore.loadBeforeSnapshot(),
                    supports6Ghz = repository.is6GhzSupported(),
                    scanHistory = scanHistoryStore.load()
                )
            }
            _uiState.update {
                it.copy(
                    walkTestPoints = points,
                    settings = settings,
                    beforeSnapshot = before,
                    is6GhzHardwareSupported = supports6Ghz,
                    scanHistory = history
                )
            }
        }
        // Refresh the relative "last updated" label every 5 seconds cleanly
        viewModelScope.launch {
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
                        latencyResultAge = RelativeTime.age(
                            System.currentTimeMillis(),
                            state.latencyTestedAtMillis
                        ),
                        speedResultAge = RelativeTime.age(
                            System.currentTimeMillis(),
                            state.speedTestedAtMillis
                        )
                    )
                }
            }
        }
    }

    fun startWifiObservation() {
        if (observeJob?.isActive != true) {
            observeJob = viewModelScope.launch {
                repository.observeWifiUpdates().collect { snapshot ->
                    applySnapshot(snapshot)
                }
            }
        }
        if (signalPollJob?.isActive != true) {
            signalPollJob = viewModelScope.launch {
                while (isActive) {
                    delay(SIGNAL_POLL_INTERVAL_MS)
                    val current = _uiState.value
                    val prevConnected = current.connected ?: continue
                    val liveConnected = repository.readConnectedOnly() ?: continue
                    if (connectionSignature(liveConnected) != connectionSignature(prevConnected)) {
                        continue
                    }
                    val now = System.currentTimeMillis()
                    val cutoff = now - SIGNAL_HISTORY_WINDOW_MS
                    val mergedConnected = prevConnected.copy(
                        rssiDbm = liveConnected.rssiDbm,
                        linkSpeedMbps = liveConnected.linkSpeedMbps.takeIf { it > 0 }
                            ?: prevConnected.linkSpeedMbps,
                        txLinkSpeedMbps = liveConnected.txLinkSpeedMbps
                            ?: prevConnected.txLinkSpeedMbps,
                        rxLinkSpeedMbps = liveConnected.rxLinkSpeedMbps
                            ?: prevConnected.rxLinkSpeedMbps
                    )
                    _uiState.update { state ->
                        val pruned = state.signalHistory.filter { it.timestampMillis >= cutoff }
                        val last = pruned.lastOrNull()
                        val updatedHistory = if (last == null || now - last.timestampMillis >= 2_500L) {
                            (pruned + SignalSample(now, mergedConnected.rssiDbm)).takeLast(72)
                        } else {
                            pruned
                        }
                        val connectedBandAnalysis = analysisForConnectedBand(
                            scanResults = state.scanResults,
                            selectedBand = state.selectedBand,
                            selectedBandAnalysis = state.selectedBandAnalysis,
                            connected = mergedConnected
                        )
                        state.copy(
                            connected = mergedConnected,
                            signalHistory = updatedHistory,
                            unifiedDiagnosis = Troubleshooter.diagnose(
                                connected = mergedConnected,
                                analysis = connectedBandAnalysis,
                                latencyResult = state.latencyResult
                            )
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
        signalPollJob?.cancel()
        signalPollJob = null
        autoRefreshJob?.cancel()
        autoRefreshJob = null
    }

    fun onResumeRefresh() {
        viewModelScope.launch {
            val current = _uiState.value
            val snapshot = repository.getCurrentSnapshot(
                lastUpdatedMillis = current.lastScanUpdatedMillis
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
                    _uiState.update {
                        it.copy(
                            isThrottled = false,
                            isScanning = true,
                            throttleMessage = "Sedang memindai Wi-Fi sekitar…"
                        )
                    }
                }
                ScanTriggerResult.THROTTLED -> {
                    _uiState.update {
                        it.copy(
                            isThrottled = true,
                            isScanning = false,
                            throttleMessage = "Pemindaian ditahan sementara oleh Android (batas sistem 4x per 2 menit). Menampilkan hasil terbaru yang tersedia."
                        )
                    }
                }
                ScanTriggerResult.NO_PERMISSION,
                ScanTriggerResult.LOCATION_OFF,
                ScanTriggerResult.WIFI_DISABLED -> {
                    onResumeRefresh()
                }
            }
        }
    }

    fun selectBand(band: WifiBand) {
        initialBandSynced = true
        _uiState.update { state ->
            val analysis = ChannelAnalyzer.analyze(
                networks = state.scanResults,
                band = band,
                connected = state.connected
            )
            val connectedBandAnalysis = analysisForConnectedBand(
                scanResults = state.scanResults,
                selectedBand = band,
                selectedBandAnalysis = analysis,
                connected = state.connected
            )
            state.copy(
                selectedBand = band,
                selectedBandAnalysis = analysis,
                unifiedDiagnosis = Troubleshooter.diagnose(
                    connected = state.connected,
                    analysis = connectedBandAnalysis,
                    latencyResult = state.latencyResult
                )
            )
        }
    }

    fun runLatencyTest() {
        if (_uiState.value.isTestingLatency) return
        val currentState = _uiState.value
        val gatewayIp = currentState.connected?.gatewayIp
        val totalSteps = if (gatewayIp.isNullOrBlank()) 6 else 11
        val connSig = connectionSignature(currentState.connected)

        latencyJob?.cancel()
        latencyJob = viewModelScope.launch {
            val wifiNetwork = withContext(Dispatchers.IO) { repository.activeWifiNetwork() }
            val customTarget = _uiState.value.settings.customPingHost.trim().ifBlank { null }
            _uiState.update {
                it.copy(
                    isTestingLatency = true,
                    latencyProgress = LatencyTestProgress("Menyiapkan tes…", 0, totalSteps),
                    latencyGatewayIp = gatewayIp
                )
            }
            try {
                val result = healthTester.runTest(
                    gatewayIp = gatewayIp,
                    wifiNetwork = wifiNetwork,
                    customTarget = customTarget
                ) { progress ->
                    _uiState.update { it.copy(latencyProgress = progress) }
                }
                latencyConnectionSig = connSig
                _uiState.update { state ->
                    val connectedBandAnalysis = analysisForConnectedBand(
                        scanResults = state.scanResults,
                        selectedBand = state.selectedBand,
                        selectedBandAnalysis = state.selectedBandAnalysis,
                        connected = state.connected
                    )
                    state.copy(
                        isTestingLatency = false,
                        latencyProgress = null,
                        latencyResult = result,
                        latencyGatewayIp = gatewayIp,
                        latencyTestedAtMillis = System.currentTimeMillis(),
                        latencyResultAge = "baru saja",
                        unifiedDiagnosis = Troubleshooter.diagnose(
                            connected = state.connected,
                            analysis = connectedBandAnalysis,
                            latencyResult = result
                        )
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

    /** Persists and applies the opt-in periodic scan. */
    fun setAutoRefreshEnabled(enabled: Boolean) {
        val updated = _uiState.value.settings.copy(autoRefreshEnabled = enabled)
        viewModelScope.launch(Dispatchers.IO) { settingsStore.saveSettings(updated) }
        _uiState.update { it.copy(settings = updated) }
        syncAutoRefreshJob()
    }

    /**
     * Starts/stops the periodic scan. One scan per minute stays under Android's
     * 4-per-2-minutes foreground throttle; a rejection stays silent because the
     * regular banners already explain why.
     */
    private fun syncAutoRefreshJob() {
        if (!_uiState.value.settings.autoRefreshEnabled || observeJob?.isActive != true) {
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

    fun clearScanHistory() {
        scanHistoryStore.clear()
        _uiState.update { it.copy(scanHistory = emptyList()) }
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
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isDownloadingUpdate = true,
                    downloadProgressPercent = 0,
                    updateMessage = "Mengunduh pembaruan v${info.versionName}…"
                )
            }
            try {
                val uri = updateChecker.downloadApk(info) { percent ->
                    _uiState.update {
                        it.copy(
                            downloadProgressPercent = percent,
                            updateMessage = "Mengunduh pembaruan v${info.versionName}… $percent%"
                        )
                    }
                }
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        downloadProgressPercent = null,
                        updateMessage = "Unduhan selesai. Android akan membuka pemasang aplikasi."
                    )
                }
                _events.emit(AirWaveEvent.InstallApk(uri))
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        downloadProgressPercent = null,
                        updateMessage = "Unduhan pembaruan dibatalkan."
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isDownloadingUpdate = false,
                        downloadProgressPercent = null,
                        updateMessage = "Unduhan gagal: ${e.message ?: "jaringan tidak stabil"}"
                    )
                }
            }
        }
    }

    fun cancelUpdateDownload() {
        downloadJob?.cancel()
        downloadJob = null
    }

    fun openReleasePage() {
        val url = _uiState.value.updateInfo?.releaseUrl
            ?: "https://github.com/ridhozahrann/AirWave/releases/latest"
        _events.tryEmit(AirWaveEvent.OpenUrl(url))
    }

    fun openRouterAdmin(gatewayIp: String?) {
        val host = gatewayIp?.takeIf { it.isNotBlank() }
        if (host == null) {
            notifyAction("Alamat IP router belum terdeteksi.")
            return
        }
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
                        latencyResult = current.latencyResult,
                        speedTestResult = current.speedResult,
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

    fun shareTextSummary() {
        val current = _uiState.value
        val connectedBandAnalysis = analysisForConnectedBand(
            scanResults = current.scanResults,
            selectedBand = current.selectedBand,
            selectedBandAnalysis = current.selectedBandAnalysis,
            connected = current.connected
        )
        val summary = Troubleshooter.formatShareableText(
            appVersion = BuildConfig.VERSION_NAME,
            connected = current.connected,
            analysis = connectedBandAnalysis,
            latencyResult = current.latencyResult,
            walkTestPoints = current.walkTestPoints
        )
        _events.tryEmit(AirWaveEvent.ShareText(summary, "Bagikan ringkasan AirWave"))
    }

    fun copyText(label: String, value: String) {
        if (value.isBlank()) return
        _events.tryEmit(AirWaveEvent.CopyToClipboard(label, value))
    }

    fun recordWalkTestPoint(label: String, withQuickPing: Boolean = false) {
        val current = _uiState.value
        if (current.isRecordingWalkPoint) return
        val connected = current.connected ?: return
        val cleanLabel = label.trim().ifBlank { "Titik ${current.walkTestPoints.size + 1}" }

        if (withQuickPing && !connected.gatewayIp.isNullOrBlank()) {
            viewModelScope.launch {
                _uiState.update { it.copy(isRecordingWalkPoint = true) }
                try {
                    val wifiNet = withContext(Dispatchers.IO) { repository.activeWifiNetwork() }
                    val quickPing = healthTester.quickGatewayPing(connected.gatewayIp, wifiNet)
                    val point = WalkTestPoint(
                        id = UUID.randomUUID().toString(),
                        label = cleanLabel,
                        ssid = connected.ssid,
                        rssiDbm = connected.rssiDbm,
                        channel = connected.channel,
                        band = connected.band,
                        gatewayPingMs = quickPing,
                        timestampMillis = System.currentTimeMillis()
                    )
                    val updated = _uiState.value.walkTestPoints + point
                    withContext(Dispatchers.IO) { walkTestStore.save(updated) }
                    _uiState.update {
                        it.copy(
                            walkTestPoints = updated,
                            isRecordingWalkPoint = false,
                            actionMessage = if (quickPing == null) {
                                "Titik '$cleanLabel' dicatat, tetapi router tidak menjawab uji ping cepat."
                            } else {
                                "Titik '$cleanLabel' dicatat dengan ping lokal ${String.format(java.util.Locale.ROOT, "%.1f", quickPing)} ms."
                            }
                        )
                    }
                } catch (_: CancellationException) {
                    _uiState.update { it.copy(isRecordingWalkPoint = false) }
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(
                            isRecordingWalkPoint = false,
                            actionMessage = "Gagal mencatat titik walk-test: ${e.message ?: "kesalahan tidak diketahui"}"
                        )
                    }
                }
            }
            return
        }

        val now = System.currentTimeMillis()
        val currentSig = connectionSignature(connected)
        val freshPing = current.latencyResult?.gatewayPingMs?.takeIf {
            current.latencyGatewayIp == connected.gatewayIp &&
                latencyConnectionSig == currentSig &&
                (now - current.latencyResult.timestampMillis) <= WALK_PING_FRESHNESS_MS
        }
        val stalePing = current.latencyResult?.gatewayPingMs != null && freshPing == null
        val point = WalkTestPoint(
            id = UUID.randomUUID().toString(),
            label = cleanLabel,
            ssid = connected.ssid,
            rssiDbm = connected.rssiDbm,
            channel = connected.channel,
            band = connected.band,
            gatewayPingMs = freshPing,
            timestampMillis = now
        )
        val updated = current.walkTestPoints + point
        viewModelScope.launch(Dispatchers.IO) { walkTestStore.save(updated) }
        _uiState.update {
            it.copy(
                walkTestPoints = updated,
                actionMessage = if (stalePing) {
                    "Ping dari tes sebelumnya sudah lewat >20 detik atau dari jaringan lain, jadi tidak disertakan. Gunakan 'Catat + Ping' untuk mengukur ping titik ini."
                } else {
                    null
                }
            )
        }
    }

    fun removeWalkTestPoint(id: String) {
        val updated = _uiState.value.walkTestPoints.filterNot { it.id == id }
        viewModelScope.launch(Dispatchers.IO) { walkTestStore.save(updated) }
        _uiState.update { it.copy(walkTestPoints = updated) }
    }

    fun clearWalkTest() {
        viewModelScope.launch(Dispatchers.IO) { walkTestStore.clear() }
        _uiState.update { it.copy(walkTestPoints = emptyList()) }
    }

    fun saveBeforeSnapshot() {
        val current = _uiState.value
        val connected = current.connected ?: return
        val connectedBandAnalysis = analysisForConnectedBand(
            scanResults = current.scanResults,
            selectedBand = current.selectedBand,
            selectedBandAnalysis = current.selectedBandAnalysis,
            connected = connected
        )
        val currentChannelScore = connectedBandAnalysis.scores
            .firstOrNull { it.channel == connected.channel }
            ?.congestionScore
        val freshLatency = current.latencyResult?.takeIf {
            latencyConnectionSig == connectionSignature(connected)
        }
        val snapshot = OptimizationSnapshot(
            label = "Sebelum Optimasi",
            ssid = connected.ssid,
            rssiDbm = connected.rssiDbm,
            band = connected.band,
            channel = connected.channel,
            congestionScore = currentChannelScore,
            gatewayPingMs = freshLatency?.gatewayPingMs,
            internetPingMs = freshLatency?.internetPingMs,
            internetJitterMs = freshLatency?.internetJitterMs,
            timestampMillis = System.currentTimeMillis()
        )
        viewModelScope.launch(Dispatchers.IO) { settingsStore.saveBeforeSnapshot(snapshot) }
        _uiState.update {
            it.copy(
                beforeSnapshot = snapshot,
                actionMessage = "Kondisi awal disimpan. Ubah channel atau posisi router, lalu bandingkan hasilnya."
            )
        }
    }

    fun clearBeforeSnapshot() {
        viewModelScope.launch(Dispatchers.IO) { settingsStore.saveBeforeSnapshot(null) }
        _uiState.update { it.copy(beforeSnapshot = null) }
    }

    fun setThemePreference(preference: ThemePreference) {
        val updated = _uiState.value.settings.copy(theme = preference)
        viewModelScope.launch(Dispatchers.IO) { settingsStore.saveSettings(updated) }
        _uiState.update { it.copy(settings = updated) }
    }

    fun setCustomPingHost(host: String) {
        val updated = _uiState.value.settings.copy(customPingHost = host.trim())
        viewModelScope.launch(Dispatchers.IO) { settingsStore.saveSettings(updated) }
        _uiState.update {
            it.copy(
                settings = updated,
                actionMessage = if (updated.customPingHost.isBlank()) {
                    "Target tes internet dikembalikan ke default (1.1.1.1 / 9.9.9.9)."
                } else {
                    "Target tes kustom disimpan: ${updated.customPingHost}."
                }
            )
        }
    }

    fun setHideUnsupported6Ghz(hide: Boolean) {
        val updated = _uiState.value.settings.copy(hideUnsupported6Ghz = hide)
        viewModelScope.launch(Dispatchers.IO) { settingsStore.saveSettings(updated) }
        _uiState.update { it.copy(settings = updated) }
    }

    fun dismissActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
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
            latencyConnectionSig = null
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
        val connectedBandAnalysis = analysisForConnectedBand(
            scanResults = snapshot.scanResults,
            selectedBand = bandToUse,
            selectedBandAnalysis = analysis,
            connected = snapshot.connected
        )
        val newLatencyResult = if (networkChanged) null else previous.latencyResult

        val now = System.currentTimeMillis()
        val cutoff = now - SIGNAL_HISTORY_WINDOW_MS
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
        val history = when {
            snapshot.connected == null -> emptyList()
            networkChanged -> listOf(SignalSample(now, snapshot.connected.rssiDbm))
            else -> {
                val pruned = previous.signalHistory.filter { it.timestampMillis >= cutoff }
                val last = pruned.lastOrNull()
                if (last == null || now - last.timestampMillis >= 2_500L) {
                    (pruned + SignalSample(now, snapshot.connected.rssiDbm)).takeLast(72)
                } else {
                    pruned
                }
            }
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
                isThrottled = snapshot.isThrottled,
                isScanning = snapshot.isScanning,
                throttleMessage = when {
                    snapshot.isThrottled -> state.throttleMessage
                        ?: "Android membatasi pemindaian otomatis (maks. 4x per 2 menit) untuk hemat baterai."
                    snapshot.isScanning -> "Sedang memindai Wi-Fi sekitar…"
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
                scanHistory = scanHistory,
                unifiedDiagnosis = Troubleshooter.diagnose(
                    connected = snapshot.connected,
                    analysis = connectedBandAnalysis,
                    latencyResult = newLatencyResult
                )
            )
        }
    }

    private fun analysisForConnectedBand(
        scanResults: List<ScannedWifiAp>,
        selectedBand: WifiBand,
        selectedBandAnalysis: ChannelAnalysisResult,
        connected: ConnectedWifiInfo?
    ): ChannelAnalysisResult {
        val connectedBand = connected?.band
        return if (connectedBand != null &&
            connectedBand != WifiBand.UNKNOWN &&
            connectedBand != selectedBand
        ) {
            ChannelAnalyzer.analyze(
                networks = scanResults,
                band = connectedBand,
                connected = connected
            )
        } else {
            selectedBandAnalysis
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

    private data class InitialLoad(
        val points: List<WalkTestPoint>,
        val settings: AppSettings,
        val before: OptimizationSnapshot?,
        val supports6Ghz: Boolean,
        val scanHistory: List<ScanHistoryEntry>
    )

    private companion object {
        const val SIGNAL_POLL_INTERVAL_MS = 3_000L
        const val SIGNAL_HISTORY_WINDOW_MS = 180_000L
        const val WALK_PING_FRESHNESS_MS = 20_000L
        /** Periodic scan interval while auto-refresh is enabled. */
        const val AUTO_REFRESH_INTERVAL_MS = 60_000L
    }
}
