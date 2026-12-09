package com.airwave.wifianalyzer

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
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
import com.airwave.wifianalyzer.domain.model.ThemeMode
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
            AirWaveTheme(
                darkTheme = when (state.themeMode) {
                    ThemeMode.SYSTEM -> isSystemInDarkTheme()
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }
            ) {
                val lifecycleOwner = LocalLifecycleOwner.current

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { grants ->
                    viewModel.onResumeRefresh()
                    // Only ask for a scan when fine location was actually
                    // granted; otherwise the scan would be rejected again and
                    // the user would see a pointless "scanning" flicker.
                    if (grants[Manifest.permission.ACCESS_FINE_LOCATION] == true) {
                        viewModel.requestWifiScan()
                    }
                }

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_START -> {
                                viewModel.startWifiObservation()
                                viewModel.onResumeRefresh()
                            }
                            Lifecycle.Event.ON_RESUME -> {
                                viewModel.onResumeRefresh()
                                val pending = pendingInstallUri
                                if (pending != null && packageManager.canRequestPackageInstalls()) {
                                    pendingInstallUri = null
                                    launchInstaller(pending)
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
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    },
                    onOpenAppSettings = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", packageName, null)
                        )
                        startActivity(intent)
                    },
                    onOpenLocationSettings = {
                        startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    },
                    onOpenWifiSettings = {
                        startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                    }
                )
            }
        }
    }

    private companion object {
        const val KEY_PENDING_INSTALL = "pending_install_uri"
    }
}
