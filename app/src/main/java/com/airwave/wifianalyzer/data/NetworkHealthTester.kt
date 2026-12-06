package com.airwave.wifianalyzer.data

import com.airwave.wifianalyzer.domain.LatencyStatsCalculator
import com.airwave.wifianalyzer.domain.model.LatencyProbeResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket

data class LatencyTestProgress(
    val stepLabel: String,
    val completedSteps: Int,
    val totalSteps: Int
)

class NetworkHealthTester {

    private val pingTimeRegex = Regex("""time[=<]\s*([\d.]+)\s*ms""")
    private val publicTargets = listOf("1.1.1.1", "9.9.9.9")

    suspend fun runTest(
        gatewayIp: String?,
        onProgress: (LatencyTestProgress) -> Unit
    ): LatencyProbeResult = withContext(Dispatchers.IO) {
        val gwSamplesCount = if (!gatewayIp.isNullOrBlank()) 5 else 0
        val inetSamplesCount = 6
        val totalSteps = gwSamplesCount + inetSamplesCount
        var step = 0

        val gwSamples = mutableListOf<Double?>()
        if (!gatewayIp.isNullOrBlank()) {
            repeat(gwSamplesCount) { idx ->
                currentCoroutineContext().ensureActive()
                onProgress(
                    LatencyTestProgress(
                        stepLabel = "Menguji router ($gatewayIp) ${idx + 1}/$gwSamplesCount…",
                        completedSteps = step,
                        totalSteps = totalSteps
                    )
                )
                gwSamples += probeGateway(gatewayIp)
                step++
                delay(80L)
            }
        }

        // Choose responsive public DNS target (1.1.1.1 first, fallback 9.9.9.9)
        var activeTarget = publicTargets.first()
        val inetSamples = mutableListOf<Double?>()

        repeat(inetSamplesCount) { idx ->
            currentCoroutineContext().ensureActive()
            onProgress(
                LatencyTestProgress(
                    stepLabel = "Menguji internet ($activeTarget) ${idx + 1}/$inetSamplesCount…",
                    completedSteps = step,
                    totalSteps = totalSteps
                )
            )
            var rtt = tcpConnectRttMs(activeTarget, 53, timeoutMs = 1500)
            if (idx == 0 && rtt == null) {
                val fallback = publicTargets[1]
                val fallbackRtt = tcpConnectRttMs(fallback, 53, timeoutMs = 1500)
                if (fallbackRtt != null) {
                    activeTarget = fallback
                    rtt = fallbackRtt
                }
            }
            inetSamples += rtt
            step++
            delay(80L)
        }

        onProgress(
            LatencyTestProgress(
                stepLabel = "Menyusun kesimpulan…",
                completedSteps = totalSteps,
                totalSteps = totalSteps
            )
        )

        LatencyStatsCalculator.computeSummary(
            gatewaySamplesMs = gwSamples,
            internetSamplesMs = inetSamples,
            dnsTarget = activeTarget,
            timestampMillis = System.currentTimeMillis()
        )
    }

    private suspend fun probeGateway(gatewayIp: String): Double? {
        val icmp = systemPingMs(gatewayIp)
        if (icmp != null) return icmp

        for (port in listOf(80, 53, 443)) {
            currentCoroutineContext().ensureActive()
            val tcp = tcpConnectRttMs(gatewayIp, port, timeoutMs = 900)
            if (tcp != null) return tcp
        }
        return null
    }

    private suspend fun systemPingMs(host: String): Double? {
        var process: Process? = null
        var destroyOnCancel: DisposableHandle? = null
        return try {
            currentCoroutineContext().ensureActive()
            process = ProcessBuilder("/system/bin/ping", "-c", "1", "-W", "1", host)
                .redirectErrorStream(true)
                .start()
            // waitFor() is blocking; closing the process on cancellation keeps
            // the "Batalkan" button responsive.
            destroyOnCancel = currentCoroutineContext()[Job]?.invokeOnCompletion {
                runCatching { process?.destroyForcibly() }
            }
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val exitCode = process.waitFor()
            if (exitCode == 0) {
                pingTimeRegex.find(output)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            } else {
                null
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        } finally {
            destroyOnCancel?.dispose()
            runCatching { process?.destroyForcibly() }
        }
    }

    private suspend fun tcpConnectRttMs(host: String, port: Int, timeoutMs: Int): Double? {
        val socket = Socket()
        var closeOnCancel: DisposableHandle? = null
        return try {
            currentCoroutineContext().ensureActive()
            // Socket.connect is blocking and ignores coroutine cancellation;
            // closing it from the cancellation handler unblocks the call.
            closeOnCancel = currentCoroutineContext()[Job]?.invokeOnCompletion {
                runCatching { socket.close() }
            }
            val startNs = System.nanoTime()
            socket.connect(InetSocketAddress(host, port), timeoutMs)
            val elapsedNs = System.nanoTime() - startNs
            elapsedNs / 1_000_000.0
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        } finally {
            closeOnCancel?.dispose()
            runCatching { socket.close() }
        }
    }
}
