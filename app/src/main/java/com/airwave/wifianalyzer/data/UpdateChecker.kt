package com.airwave.wifianalyzer.data

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import com.airwave.wifianalyzer.domain.model.AppUpdateInfo
import com.airwave.wifianalyzer.domain.model.UpdateCheckResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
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
            var apkName: String? = null
            var apkSha256: String? = null
            var shaSidecarUrl: String? = null
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    if (apkUrl == null && name.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url").takeIf { it.isNotBlank() }
                        apkName = name
                        apkSha256 = asset.optString("digest")
                            .takeIf { it.startsWith("sha256:", ignoreCase = true) }
                            ?.substringAfter(':')
                            ?.trim()
                            ?.takeIf { it.isNotBlank() }
                    }
                }
                // Older releases publish a sibling `<apk>.sha256` file instead of
                // the GitHub asset `digest` field. Use it as a fallback so the
                // update can still be verified instead of being trusted blindly.
                if (apkSha256.isNullOrBlank() && apkName != null) {
                    val sidecarName = "$apkName.sha256"
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        if (asset.optString("name").equals(sidecarName, ignoreCase = true)) {
                            shaSidecarUrl = asset.optString("browser_download_url")
                                .takeIf { it.isNotBlank() }
                            break
                        }
                    }
                }
            }
            if (apkUrl.isNullOrBlank()) {
                return@withContext UpdateCheckResult.Error("Rilis terbaru tidak menyertakan file APK.")
            }
            if (apkSha256.isNullOrBlank() && shaSidecarUrl != null) {
                apkSha256 = fetchSha256Sidecar(shaSidecarUrl)
            }
            if (apkSha256.isNullOrBlank()) {
                return@withContext UpdateCheckResult.Error(
                    "Rilis ini tidak menyertakan checksum SHA-256 yang bisa diverifikasi. " +
                        "Pembaruan dalam aplikasi dibatalkan demi keamanan; unduh manual dari halaman rilis."
                )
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
        if (context.packageName.endsWith(".debug")) {
            throw IllegalStateException(
                "Build debug tidak bisa ditimpa pembaruan rilis resmi. Unduh dan pasang APK langsung dari halaman rilis."
            )
        }
        val expectedDigest = info.sha256?.trim()?.lowercase(Locale.ROOT)
            ?.takeIf { it.matches(Regex("[0-9a-f]{64}")) }
            ?: throw IllegalStateException(
                "Checksum SHA-256 tidak tersedia. Unduhan dibatalkan demi keamanan."
            )
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()
            ?.filter { it.isFile && it.extension.equals("apk", ignoreCase = true) }
            ?.forEach { runCatching { it.delete() } }

        val safeName = info.versionName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(dir, "AirWave-$safeName.apk")

        val connection = (URL(info.apkUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "AirWave-Android")
        }
        var cancelHandle: kotlinx.coroutines.DisposableHandle? = null
        try {
            cancelHandle = kotlinx.coroutines.currentCoroutineContext()[kotlinx.coroutines.Job]
                ?.invokeOnCompletion { runCatching { connection.disconnect() } }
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
                        kotlinx.coroutines.currentCoroutineContext().ensureActive()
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

            val actualDigest = digest.digest().joinToString("") { byte ->
                String.format(Locale.ROOT, "%02x", byte)
            }
            if (actualDigest != expectedDigest) {
                target.delete()
                throw IllegalStateException(
                    "Checksum APK tidak cocok. Unduhan dibatalkan demi keamanan."
                )
            }

            verifyApkSignature(target, info)
        } catch (ce: kotlinx.coroutines.CancellationException) {
            runCatching { target.delete() }
            throw ce
        } catch (e: Exception) {
            runCatching { target.delete() }
            throw e
        } finally {
            cancelHandle?.dispose()
            connection.disconnect()
        }

        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            target
        )
    }

    /**
     * Reads the published `<apk>.sha256` sidecar. Accepts both the bare hex
     * digest and the `sha256sum` output format (`<hex>  <filename>`).
     */
    private fun fetchSha256Sidecar(url: String): String? {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "AirWave-Android")
        }
        return try {
            if (connection.responseCode !in 200..299) return null
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            Regex("[0-9a-fA-F]{64}").find(text)?.value?.lowercase(Locale.ROOT)
        } catch (_: Exception) {
            null
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Rejects an APK that is not signed by the same certificate as the
     * installed app. Android enforces this at install time too, but checking
     * before handing the file to the installer avoids prompting the user for a
     * package that can never install over the current app.
     */
    private fun verifyApkSignature(file: File, info: AppUpdateInfo) {
        val pm = context.packageManager
        val archive = getPackageInfoCompat(pm, file.absolutePath, archive = true)
            ?: throw IllegalStateException("File APK tidak valid atau tidak bisa dibaca.")
        if (archive.packageName != context.packageName) {
            throw IllegalStateException("APK berasal dari aplikasi lain. Unduhan dibatalkan.")
        }
        @Suppress("DEPRECATION")
        val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archive.longVersionCode
        } else {
            archive.versionCode.toLong()
        }
        if (archiveVersionCode < info.versionCode.toLong()) {
            throw IllegalStateException("Versi APK tidak sesuai dengan rilis. Unduhan dibatalkan.")
        }
        val installed = getPackageInfoCompat(pm, context.packageName, archive = false)
            ?: throw IllegalStateException("Tidak bisa membaca identitas aplikasi terpasang.")
        val archiveSigners = signerHashes(archive)
        val installedSigners = signerHashes(installed)
        if (archiveSigners.isEmpty() || installedSigners.isEmpty() || archiveSigners != installedSigners) {
            throw IllegalStateException(
                "Tanda tangan APK tidak cocok dengan aplikasi terpasang. Unduhan dibatalkan."
            )
        }
    }

    private fun getPackageInfoCompat(
        pm: PackageManager,
        path: String,
        archive: Boolean
    ): android.content.pm.PackageInfo? {
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (archive) {
                pm.getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                pm.getPackageInfo(path, PackageManager.PackageInfoFlags.of(flags.toLong()))
            }
        } else {
            @Suppress("DEPRECATION")
            if (archive) {
                pm.getPackageArchiveInfo(path, flags)
            } else {
                pm.getPackageInfo(path, flags)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun signerHashes(info: android.content.pm.PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            info.signatures
        }
        return signatures
            ?.map { signature -> sha256Hex(signature.toByteArray()) }
            ?.toSet()
            .orEmpty()
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { byte -> String.format(Locale.ROOT, "%02x", byte) }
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
    }
}
