package com.airwave.wifianalyzer.data

import android.net.Network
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
import kotlinx.coroutines.withTimeoutOrNull
import java.net.ConnectException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale

data class LatencyTestProgress(
    val stepLabel: String,
    val completedSteps: Int,
    val totalSteps: Int
)

private enum class GatewayProbeMode {
    AUTO,
    ICMP,
    TCP_80,
    TCP_53,
    TCP_443,
    BLOCKED
}

class NetworkHealthTester {

    private val pingTimeRegex = Regex("""time[=<]\s*([\d.,]+)\s*ms""")
    private val publicTargets = listOf("1.1.1.1", "9.9.9.9")

    suspend fun runTest(
        gatewayIp: String?,
        wifiNetwork: Network? = null,
        customTarget: String? = null,
        onProgress: (LatencyTestProgress) -> Unit
    ): LatencyProbeResult = withContext(Dispatchers.IO) {
        val gwSamplesCount = if (!gatewayIp.isNullOrBlank()) 5 else 0
        val inetSamplesCount = 6
        val totalSteps = gwSamplesCount + inetSamplesCount
        var step = 0

        val gwSamples = mutableListOf<Double?>()
        if (!gatewayIp.isNullOrBlank()) {
            var mode = GatewayProbeMode.AUTO
            var consecutiveFailures = 0
            repeat(gwSamplesCount) { idx ->
                currentCoroutineContext().ensureActive()
                if (mode == GatewayProbeMode.BLOCKED) {
                    gwSamples += null
                    step++
                    return@repeat
                }
                onProgress(
                    LatencyTestProgress(
                        stepLabel = "Menguji router ($gatewayIp) ${idx + 1}/$gwSamplesCount…",
                        completedSteps = step,
                        totalSteps = totalSteps
                    )
                )
                val (rtt, nextMode) = probeGatewayWithMode(gatewayIp, wifiNetwork, mode)
                if (rtt != null) {
                    consecutiveFailures = 0
                    mode = nextMode
                } else {
                    consecutiveFailures++
                    if (consecutiveFailures >= 2) {
                        mode = GatewayProbeMode.BLOCKED
                    }
                }
                gwSamples += rtt
                step++
                if (mode != GatewayProbeMode.BLOCKED) {
                    delay(80L)
                }
            }
        }

        val sanitizedCustom = customTarget?.trim()?.takeIf { it.isNotBlank() }
        val candidateHosts = buildList {
            if (sanitizedCustom != null) add(sanitizedCustom)
            publicTargets.forEach { if (it != sanitizedCustom) add(it) }
        }

        var activeTarget = candidateHosts.first()
        var activePort = 443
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
            var rtt: Double?
            if (idx == 0) {
                rtt = null
                outer@ for (host in candidateHosts) {
                    for (port in listOf(443, 53)) {
                        currentCoroutineContext().ensureActive()
                        val attempt = tcpConnectRttMs(
                            host = host,
                            port = port,
                            timeoutMs = 1500,
                            wifiNetwork = wifiNetwork,
                            acceptConnectionRefused = false
                        )
                        if (attempt != null) {
                            activeTarget = host
                            activePort = port
                            rtt = attempt
                            break@outer
                        }
                    }
                }
            } else {
                rtt = tcpConnectRttMs(
                    host = activeTarget,
                    port = activePort,
                    timeoutMs = 1500,
                    wifiNetwork = wifiNetwork,
                    acceptConnectionRefused = false
                )
            }
            inetSamples += rtt
            step++
            delay(80L)
        }

        val dnsLookupMs = if (inetSamples.any { it != null }) {
            onProgress(
                LatencyTestProgress(
                    stepLabel = "Mengukur kecepatan DNS…",
                    completedSteps = totalSteps,
                    totalSteps = totalSteps
                )
            )
            measureDnsLookupMs(wifiNetwork)
        } else {
            null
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
            timestampMillis = System.currentTimeMillis(),
            dnsLookupMs = dnsLookupMs
        )
    }

    suspend fun quickGatewayPing(
        gatewayIp: String,
        wifiNetwork: Network? = null
    ): Double? = withContext(Dispatchers.IO) {
        val samples = mutableListOf<Double?>()
        var mode = GatewayProbeMode.AUTO
        var consecutiveFailures = 0
        repeat(3) {
            currentCoroutineContext().ensureActive()
            if (mode == GatewayProbeMode.BLOCKED) return@repeat
            val (rtt, nextMode) = probeGatewayWithMode(gatewayIp, wifiNetwork, mode)
            if (rtt != null) {
                consecutiveFailures = 0
                mode = nextMode
            } else {
                consecutiveFailures++
                if (consecutiveFailures >= 2) {
                    mode = GatewayProbeMode.BLOCKED
                }
            }
            samples += rtt
            if (mode != GatewayProbeMode.BLOCKED) delay(60L)
        }
        samples.filterNotNull().takeIf { it.isNotEmpty() }?.average()
    }

    private suspend fun probeGatewayWithMode(
        gatewayIp: String,
        wifiNetwork: Network?,
        mode: GatewayProbeMode
    ): Pair<Double?, GatewayProbeMode> {
        return when (mode) {
            GatewayProbeMode.BLOCKED -> null to GatewayProbeMode.BLOCKED
            GatewayProbeMode.ICMP -> systemPingMs(gatewayIp) to GatewayProbeMode.ICMP
            GatewayProbeMode.TCP_80 -> tcpConnectRttMs(gatewayIp, 80, 600, wifiNetwork, acceptConnectionRefused = true) to GatewayProbeMode.TCP_80
            GatewayProbeMode.TCP_53 -> tcpConnectRttMs(gatewayIp, 53, 600, wifiNetwork, acceptConnectionRefused = true) to GatewayProbeMode.TCP_53
            GatewayProbeMode.TCP_443 -> tcpConnectRttMs(gatewayIp, 443, 600, wifiNetwork, acceptConnectionRefused = true) to GatewayProbeMode.TCP_443
            GatewayProbeMode.AUTO -> {
                val icmp = systemPingMs(gatewayIp)
                if (icmp != null) return icmp to GatewayProbeMode.ICMP

                val ports = listOf(
                    80 to GatewayProbeMode.TCP_80,
                    53 to GatewayProbeMode.TCP_53,
                    443 to GatewayProbeMode.TCP_443
                )
                for ((port, portMode) in ports) {
                    currentCoroutineContext().ensureActive()
                    val tcp = tcpConnectRttMs(gatewayIp, port, 600, wifiNetwork, acceptConnectionRefused = true)
                    if (tcp != null) return tcp to portMode
                }
                null to GatewayProbeMode.AUTO
            }
        }
    }

    private suspend fun measureDnsLookupMs(wifiNetwork: Network?): Double? =
        withTimeoutOrNull(2_000L) {
            runCatching {
                val startNs = System.nanoTime()
                if (wifiNetwork != null) {
                    wifiNetwork.getByName("cloudflare.com")
                } else {
                    InetAddress.getByName("cloudflare.com")
                }
                (System.nanoTime() - startNs) / 1_000_000.0
            }.getOrNull()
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
                pingTimeRegex.find(output)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.replace(',', '.')
                    ?.toDoubleOrNull()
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

    private suspend fun tcpConnectRttMs(
        host: String,
        port: Int,
        timeoutMs: Int,
        wifiNetwork: Network?,
        acceptConnectionRefused: Boolean
    ): Double? {
        val socket = runCatching {
            wifiNetwork?.socketFactory?.createSocket() ?: Socket()
        }.getOrElse { Socket() }
        var closeOnCancel: DisposableHandle? = null
        val startNs = System.nanoTime()
        return try {
            currentCoroutineContext().ensureActive()
            // Socket.connect is blocking and ignores coroutine cancellation;
            // closing it from the cancellation handler unblocks the call.
            closeOnCancel = currentCoroutineContext()[Job]?.invokeOnCompletion {
                runCatching { socket.close() }
            }
            socket.connect(InetSocketAddress(host, port), timeoutMs)
            val elapsedNs = System.nanoTime() - startNs
            elapsedNs / 1_000_000.0
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: ConnectException) {
            val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
            val msg = e.message?.lowercase(Locale.ROOT).orEmpty()
            val unreachable = msg.contains("unreachable") ||
                msg.contains("no route") ||
                msg.contains("enetunreach") ||
                msg.contains("ehostunreach")
            if (acceptConnectionRefused && !unreachable && elapsedMs < 150.0) {
                elapsedMs
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        } finally {
            closeOnCancel?.dispose()
            runCatching { socket.close() }
        }
    }
}
