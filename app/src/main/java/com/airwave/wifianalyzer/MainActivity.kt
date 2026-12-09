package com.airwave.wifianalyzer

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.airwave.wifianalyzer.domain.model.ThemePreference
import com.airwave.wifianalyzer.ui.AirWaveApp
import com.airwave.wifianalyzer.ui.AirWaveEvent
import com.airwave.wifianalyzer.ui.AirWaveViewModel
import com.airwave.wifianalyzer.ui.theme.AirWaveTheme

class MainActivity : ComponentActivity() {

    private val viewModel: AirWaveViewModel by viewModels()

    /**
     * APK waiting for the user to allow "install unknown apps". We retry the
     * install as soon as the user comes back from the system settings page.
     */
    private var pendingInstallUri: Uri? = null

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_PENDING_INSTALL, pendingInstallUri?.toString())
    }

    private fun launchInstaller(uri: Uri) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_ACTIVITY_NEW_TASK
            )
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            viewModel.notifyAction(
                "Tidak bisa membuka pemasang aplikasi. Aktifkan izin " +
                    "\"Instal aplikasi tidak dikenal\" untuk AirWave, lalu coba lagi."
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingInstallUri = savedInstanceState?.getString(KEY_PENDING_INSTALL)?.toUri()
        enableEdgeToEdge()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (state.settings.theme) {
                ThemePreference.SYSTEM -> systemDark
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
            }

            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.argb(0xe6, 0xFF, 0xFF, 0xFF),
                        android.graphics.Color.argb(0x80, 0x1b, 0x1b, 0x1b)
                    ) { darkTheme }
                )
                onDispose { }
            }

            AirWaveTheme(darkTheme = darkTheme) {
                val lifecycleOwner = LocalLifecycleOwner.current

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) {
                    viewModel.onResumeRefresh()
                    viewModel.requestWifiScan()
                }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_START -> {
                                viewModel.startWifiObservation()
                            }
                            Lifecycle.Event.ON_RESUME -> {
                                viewModel.onResumeRefresh()
                                val pending = pendingInstallUri
                                if (pending != null) {
                                    pendingInstallUri = null
                                    if (packageManager.canRequestPackageInstalls()) {
                                        launchInstaller(pending)
                                    } else {
                                        viewModel.notifyAction(
                                            "Izin pemasangan belum diberikan. Pemasangan pembaruan dibatalkan."
                                        )
                                    }
                                }
                            }
                            Lifecycle.Event.ON_STOP -> viewModel.stopWifiObservation()
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                LaunchedEffect(Unit) {
                    viewModel.events.collect { event ->
                        when (event) {
                            is AirWaveEvent.InstallApk -> {
                                if (!packageManager.canRequestPackageInstalls()) {
                                    pendingInstallUri = event.uri
                                    viewModel.notifyAction(
                                        "Izinkan AirWave memasang aplikasi, lalu kembali ke sini. " +
                                            "Pemasangan akan dilanjutkan otomatis."
                                    )
                                    try {
                                        startActivity(
                                            Intent(
                                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                                "package:$packageName".toUri()
                                            )
                                        )
                                    } catch (_: Exception) {
                                        pendingInstallUri = null
                                        viewModel.notifyAction(
                                            "Buka Pengaturan > Aplikasi > AirWave > Instal aplikasi " +
                                                "tidak dikenal, aktifkan izinnya, lalu coba lagi."
                                        )
                                    }
                                } else {
                                    launchInstaller(event.uri)
                                }
                            }
                            is AirWaveEvent.ShareFile -> {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = event.mimeType
                                    putExtra(Intent.EXTRA_STREAM, event.uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                try {
                                    startActivity(
                                        Intent.createChooser(send, "Bagikan laporan AirWave")
                                    )
                                } catch (_: Exception) {
                                    viewModel.notifyAction(
                                        "Tidak ada aplikasi yang bisa membagikan laporan CSV."
                                    )
                                }
                            }
                            is AirWaveEvent.ShareText -> {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, event.text)
                                }
                                try {
                                    startActivity(Intent.createChooser(send, event.chooserTitle))
                                } catch (_: Exception) {
                                    viewModel.notifyAction(
                                        "Tidak ada aplikasi yang bisa membagikan ringkasan teks."
                                    )
                                }
                            }
                            is AirWaveEvent.CopyToClipboard -> {
                                val clipboard = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager
                                if (clipboard != null) {
                                    clipboard.setPrimaryClip(
                                        ClipData.newPlainText(event.label, event.text)
                                    )
                                    viewModel.notifyAction("${event.label} disalin.")
                                } else {
                                    viewModel.notifyAction("Papan klip tidak tersedia di perangkat ini.")
                                }
                            }
                            is AirWaveEvent.OpenUrl -> {
                                try {
                                    startActivity(Intent(Intent.ACTION_VIEW, event.url.toUri()))
                                } catch (_: Exception) {
                                    viewModel.notifyAction(
                                        "Tidak ada aplikasi yang bisa membuka tautan ini."
                                    )
                                }
                            }
                        }
                    }
                }

                AirWaveApp(
                    state = state,
                    viewModel = viewModel,
                    onRequestPermission = {
                        permissionLauncher.launch(scanPermissions())
                    },
                    onOpenAppSettings = {
                        try {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", packageName, null)
                            )
                            startActivity(intent)
                        } catch (_: Exception) {
                            viewModel.notifyAction("Tidak bisa membuka halaman pengaturan aplikasi.")
                        }
                    },
                    onOpenLocationSettings = {
                        try {
                            startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                        } catch (_: Exception) {
                            viewModel.notifyAction("Tidak bisa membuka pengaturan lokasi.")
                        }
                    },
                    onOpenWifiSettings = {
                        try {
                            startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                        } catch (_: Exception) {
                            viewModel.notifyAction("Tidak bisa membuka pengaturan Wi-Fi.")
                        }
                    }
                )
            }
        }
    }

    /**
     * Android 13+ gates WifiManager behind NEARBY_WIFI_DEVICES in addition to
     * fine location. Older versions need the location pair only.
     */
    private fun scanPermissions(): Array<String> = if (
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    ) {
        arrayOf(
            Manifest.permission.NEARBY_WIFI_DEVICES,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    } else {
        arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    }

    private companion object {
        const val KEY_PENDING_INSTALL = "pending_install_uri"
    }
}
