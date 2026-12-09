package com.airwave.wifianalyzer.data

import com.airwave.wifianalyzer.domain.model.SpeedTestProgress
import com.airwave.wifianalyzer.domain.model.SpeedTestResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL

/**
 * Small throughput probe that measures download and upload speed against
 * Cloudflare's public speed-test endpoints. The test is time-boxed so it does
 * not burn a mobile data allowance, and every blocking call can be cancelled.
 */
class SpeedTester {

    suspend fun run(onProgress: (SpeedTestProgress) -> Unit): SpeedTestResult =
        withContext(Dispatchers.IO) {
            onProgress(SpeedTestProgress("Mengukur latensi…", 0.02f))
            val latency = measureLatency()
            onProgress(SpeedTestProgress("Mengukur kecepatan unduh…", 0.1f))
            val download = measureDownload { fraction ->
                onProgress(
                    SpeedTestProgress(
                        phase = "Mengukur kecepatan unduh…",
                        fraction = 0.1f + fraction * 0.45f
                    )
                )
            }
            onProgress(SpeedTestProgress("Mengukur kecepatan unggah…", 0.6f))
            val upload = measureUpload { fraction ->
                onProgress(
                    SpeedTestProgress(
                        phase = "Mengukur kecepatan unggah…",
                        fraction = 0.6f + fraction * 0.38f
                    )
                )
            }
            onProgress(SpeedTestProgress("Selesai", 1f))
            SpeedTestResult(
                downloadMbps = download,
                uploadMbps = upload,
                latencyMs = latency
            )
        }

    private suspend fun measureLatency(): Double? {
        val socket = Socket()
        var closeOnCancel: DisposableHandle? = null
        return try {
            currentCoroutineContext().ensureActive()
            closeOnCancel = currentCoroutineContext()[Job]?.invokeOnCompletion {
                runCatching { socket.close() }
            }
            val start = System.nanoTime()
            socket.connect(InetSocketAddress(PUBLIC_HOST, 443), 2_000)
            val elapsed = (System.nanoTime() - start) / 1_000_000.0
            elapsed
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        } finally {
            closeOnCancel?.dispose()
            runCatching { socket.close() }
        }
    }

    private suspend fun measureDownload(onProgress: (Float) -> Unit): Double {
        val connection = open("$BASE_URL/__down?bytes=$DOWNLOAD_BYTES")
        var disconnectOnCancel: DisposableHandle? = null
        return try {
            disconnectOnCancel = currentCoroutineContext()[Job]?.invokeOnCompletion {
                runCatching { connection.disconnect() }
            }
            connection.connect()
            val start = System.nanoTime()
            var total = 0L
            val buffer = ByteArray(32 * 1024)
            connection.inputStream.use { input ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    val elapsedSec = (System.nanoTime() - start) / 1_000_000_000.0
                    onProgress((elapsedSec / MAX_SECONDS).toFloat().coerceIn(0f, 1f))
                    if (elapsedSec >= MAX_SECONDS) break
                }
            }
            val elapsedSec = (System.nanoTime() - start) / 1_000_000_000.0
            if (total <= 0L || elapsedSec <= 0.0) 0.0
            else total * 8.0 / elapsedSec / 1_000_000.0
        } catch (ce: CancellationException) {
            throw ce
        } finally {
            disconnectOnCancel?.dispose()
            runCatching { connection.disconnect() }
        }
    }

    private suspend fun measureUpload(onProgress: (Float) -> Unit): Double {
        val connection = open("$BASE_URL/__up").apply {
            requestMethod = "POST"
            doOutput = true
            setFixedLengthStreamingMode(UPLOAD_BYTES)
            setRequestProperty("Content-Type", "application/octet-stream")
        }
        var disconnectOnCancel: DisposableHandle? = null
        return try {
            disconnectOnCancel = currentCoroutineContext()[Job]?.invokeOnCompletion {
                runCatching { connection.disconnect() }
            }
            val start = System.nanoTime()
            val chunk = ByteArray(64 * 1024)
            connection.outputStream.use { output ->
                var sent = 0L
                while (sent < UPLOAD_BYTES) {
                    currentCoroutineContext().ensureActive()
                    val size = minOf(chunk.size.toLong(), UPLOAD_BYTES - sent).toInt()
                    output.write(chunk, 0, size)
                    sent += size
                    onProgress((sent.toDouble() / UPLOAD_BYTES).toFloat())
                }
                output.flush()
            }
            val code = connection.responseCode
            val elapsedSec = (System.nanoTime() - start) / 1_000_000_000.0
            if (code !in 200..299 || elapsedSec <= 0.0) 0.0
            else UPLOAD_BYTES * 8.0 / elapsedSec / 1_000_000.0
        } catch (ce: CancellationException) {
            throw ce
        } finally {
            disconnectOnCancel?.dispose()
            runCatching { connection.disconnect() }
        }
    }

    private fun open(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            useCaches = false
            setRequestProperty("Cache-Control", "no-cache")
        }

    private companion object {
        const val BASE_URL = "https://speed.cloudflare.com"
        const val PUBLIC_HOST = "1.1.1.1"
        const val DOWNLOAD_BYTES = 25_000_000L
        const val UPLOAD_BYTES = 4_000_000L
        const val MAX_SECONDS = 6.0
    }
}
