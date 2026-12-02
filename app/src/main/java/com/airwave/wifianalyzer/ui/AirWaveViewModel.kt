package com.airwave.wifianalyzer.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.airwave.wifianalyzer.data.LatencyTestProgress
import com.airwave.wifianalyzer.data.NetworkHealthTester
import com.airwave.wifianalyzer.data.ScanTriggerResult
import com.airwave.wifianalyzer.data.WifiRepository
import com.airwave.wifianalyzer.data.WifiSnapshot
import com.airwave.wifianalyzer.domain.ChannelAnalyzer
import com.airwave.wifianalyzer.domain.model.ChannelAnalysisResult
import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.LatencyProbeResult
import com.airwave.wifianalyzer.domain.model.ScannedWifiAp
import com.airwave.wifianalyzer.domain.model.WifiBand
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AirWaveUiState(
    val hasLocationPermission: Boolean = false,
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
    val throttleMessage: String? = null,
    val isTestingLatency: Boolean = false,
    val latencyProgress: LatencyTestProgress? = null,
    val latencyResult: LatencyProbeResult? = null
)

class AirWaveViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = WifiRepository(application.applicationContext)
    private val healthTester = NetworkHealthTester()

    private val _uiState = MutableStateFlow(AirWaveUiState())
    val uiState: StateFlow<AirWaveUiState> = _uiState.asStateFlow()

    private var latencyJob: Job? = null
    private var initialBandSynced = false

    init {
        viewModelScope.launch {
            repository.observeWifiUpdates().collect { snapshot ->
                applySnapshot(snapshot)
            }
        }
        // Refresh relative "last updated" label every 5 seconds cleanly
        viewModelScope.launch {
            while (true) {
                delay(5_000L)
                _uiState.update { state ->
                    state.copy(lastUpdatedLabel = formatLastUpdated(state.lastScanUpdatedMillis))
                }
            }
        }
    }

    fun onResumeRefresh() {
        val current = _uiState.value
        val snapshot = repository.getCurrentSnapshot(
            lastUpdatedMillis = current.lastScanUpdatedMillis,
            isThrottled = current.isThrottled
        )
        applySnapshot(snapshot)
    }

    fun requestWifiScan() {
        when (repository.triggerScan()) {
            ScanTriggerResult.STARTED -> {
                _uiState.update {
                    it.copy(
                        isThrottled = false,
                        throttleMessage = "Sedang memindai Wi-Fi sekitar…"
                    )
                }
            }
            ScanTriggerResult.THROTTLED -> {
                _uiState.update {
                    it.copy(
                        isThrottled = true,
                        throttleMessage = "Pemindaian ditahan oleh Android (batas sistem 4x per 2 menit). Menampilkan hasil terbaru yang tersedia."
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

    fun selectBand(band: WifiBand) {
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

        latencyJob?.cancel()
        latencyJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isTestingLatency = true,
                    latencyProgress = LatencyTestProgress("Menyiapkan tes…", 0, 11)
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
                        latencyResult = result
                    )
                }
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(
                        isTestingLatency = false,
                        latencyProgress = null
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

    private fun applySnapshot(snapshot: WifiSnapshot) {
        _uiState.update { prev ->
            val connectedBand = snapshot.connected?.band
            val bandToUse = if (!initialBandSynced && connectedBand in listOf(WifiBand.BAND_24_GHZ, WifiBand.BAND_5_GHZ)) {
                initialBandSynced = true
                connectedBand!!
            } else {
                prev.selectedBand
            }

            val updatedMillis = snapshot.lastScanUpdatedMillis ?: prev.lastScanUpdatedMillis
            val clearTransientNotice = snapshot.lastScanUpdatedMillis != null &&
                snapshot.lastScanUpdatedMillis != prev.lastScanUpdatedMillis &&
                !snapshot.isThrottled

            prev.copy(
                hasLocationPermission = snapshot.hasLocationPermission,
                isLocationEnabled = snapshot.isLocationEnabled,
                isWifiEnabled = snapshot.isWifiEnabled,
                connected = snapshot.connected,
                scanResults = snapshot.scanResults,
                selectedBand = bandToUse,
                selectedBandAnalysis = ChannelAnalyzer.analyze(
                    networks = snapshot.scanResults,
                    band = bandToUse,
                    connected = snapshot.connected
                ),
                lastScanUpdatedMillis = updatedMillis,
                lastUpdatedLabel = formatLastUpdated(updatedMillis),
                isThrottled = snapshot.isThrottled,
                throttleMessage = if (clearTransientNotice) null else prev.throttleMessage
            )
        }
    }

    private fun formatLastUpdated(timestampMillis: Long?): String {
        if (timestampMillis == null) return "Terakhir diperbarui: belum ada"
        val elapsedSec = ((System.currentTimeMillis() - timestampMillis) / 1000L).coerceAtLeast(0L)
        return when {
            elapsedSec < 5 -> "Terakhir diperbarui: baru saja"
            elapsedSec < 60 -> "Terakhir diperbarui: $elapsedSec detik lalu"
            else -> "Terakhir diperbarui: ${elapsedSec / 60} menit lalu"
        }
    }
}
