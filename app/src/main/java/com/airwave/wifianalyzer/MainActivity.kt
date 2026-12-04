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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.airwave.wifianalyzer.ui.AirWaveApp
import com.airwave.wifianalyzer.ui.AirWaveEvent
import com.airwave.wifianalyzer.ui.AirWaveViewModel
import com.airwave.wifianalyzer.ui.theme.AirWaveTheme

class MainActivity : ComponentActivity() {

    private val viewModel: AirWaveViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            AirWaveTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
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
                                viewModel.onResumeRefresh()
                            }
                            Lifecycle.Event.ON_RESUME -> viewModel.onResumeRefresh()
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
                                val intent = Intent(Intent.ACTION_VIEW).apply {
                                    setDataAndType(
                                        event.uri,
                                        "application/vnd.android.package-archive"
                                    )
                                    addFlags(
                                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                            Intent.FLAG_ACTIVITY_NEW_TASK
                                    )
                                }
                                runCatching { startActivity(intent) }
                            }
                            is AirWaveEvent.ShareFile -> {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = event.mimeType
                                    putExtra(Intent.EXTRA_STREAM, event.uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching {
                                    startActivity(
                                        Intent.createChooser(send, "Bagikan laporan AirWave")
                                    )
                                }
                            }
                            is AirWaveEvent.OpenUrl -> {
                                runCatching {
                                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(event.url)))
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
}
