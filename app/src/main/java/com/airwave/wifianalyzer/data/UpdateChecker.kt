package com.airwave.wifianalyzer.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.airwave.wifianalyzer.domain.model.AppUpdateInfo
import com.airwave.wifianalyzer.domain.model.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

class UpdateChecker(private val context: Context) {

    suspend fun check(currentVersionCode: Int): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val connection = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "AirWave-Android")
            }
            val body = try {
                if (connection.responseCode !in 200..299) {
                    return@withContext UpdateCheckResult.Error(
                        "GitHub membalas ${connection.responseCode}. Coba lagi nanti."
                    )
                }
                connection.inputStream.bufferedReader().use { it.readText() }
            } finally {
                connection.disconnect()
            }

            val root = JSONObject(body)
            val tagName = root.optString("tag_name").trim()
            val versionName = tagName.removePrefix("v").removePrefix("V")
            val versionCode = versionCodeFromName(versionName)
            if (versionCode <= 0) {
                return@withContext UpdateCheckResult.Error("Format versi rilis tidak dikenali.")
            }
            if (versionCode <= currentVersionCode) {
                return@withContext UpdateCheckResult.UpToDate
            }

            val assets = root.optJSONArray("assets")
            var apkUrl: String? = null
            var apkSha256: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    if (name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url").takeIf { it.isNotBlank() }
                        apkSha256 = asset.optString("digest")
                            .takeIf { it.startsWith("sha256:", ignoreCase = true) }
                            ?.substringAfter(':')
                            ?.trim()
                            ?.takeIf { it.isNotBlank() }
                        break
                    }
                }
            }
            if (apkUrl.isNullOrBlank()) {
                return@withContext UpdateCheckResult.Error("Rilis terbaru tidak menyertakan file APK.")
            }

            UpdateCheckResult.Available(
                AppUpdateInfo(
                    versionName = versionName,
                    versionCode = versionCode,
                    releaseUrl = root.optString("html_url"),
                    apkUrl = apkUrl,
                    notes = root.optString("body"),
                    sha256 = apkSha256
                )
            )
        } catch (e: Exception) {
            UpdateCheckResult.Error(
                "Tidak bisa memeriksa pembaruan: ${e.message ?: "jaringan tidak tersedia"}"
            )
        }
    }

    suspend fun downloadApk(
        info: AppUpdateInfo,
        onProgress: (Int) -> Unit
    ): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val safeName = info.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(dir, "AirWave-$safeName.apk")
        if (target.exists()) target.delete()

        val connection = (URL(info.apkUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "AirWave-Android")
        }
        try {
            if (connection.responseCode !in 200..299) {
                throw IllegalStateException("Unduhan gagal (HTTP ${connection.responseCode}).")
            }
            val total = connection.contentLengthLong
            var copied = 0L
            val digest = MessageDigest.getInstance("SHA-256")
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var read: Int
                    var lastPercent = -1
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        copied += read
                        if (total > 0) {
                            val percent = ((copied * 100) / total).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                }
            }
            if (total > 0 && copied < total) {
                throw IllegalStateException("Unduhan terputus sebelum selesai.")
            }

            val expectedDigest = info.sha256?.lowercase(Locale.ROOT)
            if (!expectedDigest.isNullOrBlank()) {
                val actualDigest = digest.digest().joinToString("") { byte ->
                    String.format(Locale.ROOT, "%02x", byte)
                }
                if (actualDigest != expectedDigest) {
                    target.delete()
                    throw IllegalStateException(
                        "Checksum APK tidak cocok. Unduhan dibatalkan demi keamanan."
                    )
                }
            }
        } catch (e: Exception) {
            runCatching { target.delete() }
            throw e
        } finally {
            connection.disconnect()
        }

        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            target
        )
    }

    companion object {
        private const val LATEST_RELEASE_API =
            "https://api.github.com/repos/ridhozahrann/AirWave/releases/latest"

        fun versionCodeFromName(versionName: String): Int {
            val semver = versionName.removePrefix("v").removePrefix("V").substringBefore('-')
            val parts = semver.split('.')
            val major = parts.getOrNull(0)?.toIntOrNull() ?: return 0
            val minor = parts.getOrNull(1)?.toIntOrNull() ?: 0
            val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
            return major * 10_000 + minor * 100 + patch
        }

        fun formatVersionLabel(versionCode: Int, versionName: String): String =
            String.format(Locale.ROOT, "v%s (%d)", versionName, versionCode)
    }
}
