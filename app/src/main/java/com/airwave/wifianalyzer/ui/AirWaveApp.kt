package com.airwave.wifianalyzer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airwave.wifianalyzer.BuildConfig
import com.airwave.wifianalyzer.domain.ChannelUtils
import com.airwave.wifianalyzer.domain.model.PlainExplanation
import com.airwave.wifianalyzer.domain.model.ThemeMode
import com.airwave.wifianalyzer.domain.model.WifiBand
import com.airwave.wifianalyzer.ui.components.AirWaveIcons
import com.airwave.wifianalyzer.ui.components.SectionEyebrow
import com.airwave.wifianalyzer.ui.screens.ChannelScreen
import com.airwave.wifianalyzer.ui.screens.GlossaryScreen
import com.airwave.wifianalyzer.ui.screens.StatusScreen
import com.airwave.wifianalyzer.ui.screens.WalkTestScreen
import com.airwave.wifianalyzer.ui.theme.LocalSemanticColors
import com.airwave.wifianalyzer.ui.theme.monoTabular

private enum class AirWaveTab(val label: String) {
    STATUS("Status"),
    CHANNEL("Channel"),
    WALK("Walk-Test"),
    GLOSSARY("Kamus")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AirWaveApp(
    state: AirWaveUiState,
    viewModel: AirWaveViewModel,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenWifiSettings: () -> Unit
) {
    var currentTab by rememberSaveable { mutableStateOf(AirWaveTab.STATUS) }

    // Survives rotation: the sheet used to vanish on config change because
    // PlainExplanation itself is not Bundle-storable, so it is flattened to a
    // list of strings (an empty list means "no sheet open").
    var activeExplanation by rememberSaveable(
        stateSaver = Saver(
            save = { explanation ->
                if (explanation == null) {
                    emptyList<String>()
                } else {
                    listOf(explanation.title, explanation.shortSummary, explanation.analogy) +
                        explanation.actionTips
                }
            },
            restore = { parts ->
                if (parts.size < 3) {
                    null
                } else {
                    PlainExplanation(
                        title = parts[0],
                        shortSummary = parts[1],
                        analogy = parts[2],
                        actionTips = parts.drop(3)
                    )
                }
            }
        )
    ) { mutableStateOf<PlainExplanation?>(null) }

    // Settings sheet (theme + about); survives rotation like the tabs do.
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val semantic = LocalSemanticColors.current

    // One shared snackbar for every tab: a failed CSV export from the Channel
    // tab or a stale-ping notice from Walk-Test used to be stored in
    // actionMessage but only ever rendered on the Status tab.
    val snackbarHostState = remember { SnackbarHostState() }
    val actionMessage = state.actionMessage
    LaunchedEffect(actionMessage) {
        if (actionMessage != null) {
            snackbarHostState.showSnackbar(
                message = actionMessage,
                duration = SnackbarDuration.Long
            )
            viewModel.dismissActionMessage()
        }
    }

    BackHandler(enabled = currentTab != AirWaveTab.STATUS) {
        currentTab = AirWaveTab.STATUS
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = AirWaveIcons.Wifi,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "AirWave",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.5).sp
                                )
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { showSettings = true }) {
                            Icon(
                                imageVector = AirWaveIcons.Settings,
                                contentDescription = "Pengaturan",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        val connected = state.connected
                        if (state.isWifiEnabled && connected != null) {
                            val quality = ChannelUtils.rssiToQuality(connected.rssiDbm)
                            val dotColor = semantic.colorFor(quality)
                            val bandShort = ChannelUtils.bandShortLabel(connected.band)
                            Surface(
                                modifier = Modifier.padding(end = 12.dp),
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.background,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Canvas(modifier = Modifier.size(6.dp)) {
                                        drawCircle(color = dotColor)
                                    }
                                    Text(
                                        text = if (connected.channel > 0) {
                                            "Ch ${connected.channel} · $bandShort"
                                        } else {
                                            bandShort
                                        },
                                        style = MaterialTheme.typography.bodySmall.monoTabular().copy(
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    val navItemColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onSurface,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        indicatorColor = MaterialTheme.colorScheme.surfaceVariant,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    NavigationBarItem(
                        selected = currentTab == AirWaveTab.STATUS,
                        onClick = { currentTab = AirWaveTab.STATUS },
                        icon = { Icon(AirWaveIcons.Wifi, contentDescription = "Status", modifier = Modifier.size(20.dp)) },
                        label = { Text("Status") },
                        colors = navItemColors
                    )
                    NavigationBarItem(
                        selected = currentTab == AirWaveTab.CHANNEL,
                        onClick = { currentTab = AirWaveTab.CHANNEL },
                        icon = { Icon(AirWaveIcons.ChannelBars, contentDescription = "Channel", modifier = Modifier.size(20.dp)) },
                        label = { Text("Channel") },
                        colors = navItemColors
                    )
                    NavigationBarItem(
                        selected = currentTab == AirWaveTab.WALK,
                        onClick = { currentTab = AirWaveTab.WALK },
                        icon = { Icon(AirWaveIcons.Route, contentDescription = "Walk-Test", modifier = Modifier.size(20.dp)) },
                        label = { Text("Walk-Test") },
                        colors = navItemColors
                    )
                    NavigationBarItem(
                        selected = currentTab == AirWaveTab.GLOSSARY,
                        onClick = { currentTab = AirWaveTab.GLOSSARY },
                        icon = { Icon(AirWaveIcons.BookGlossary, contentDescription = "Kamus", modifier = Modifier.size(20.dp)) },
                        label = { Text("Kamus") },
                        colors = navItemColors
                    )
                }
            }
        }
    ) { innerPadding ->
        val contentModifier = Modifier.padding(innerPadding)
        when (currentTab) {
            AirWaveTab.STATUS -> StatusScreen(
                state = state,
                onRunLatencyTest = viewModel::runLatencyTest,
                onCancelLatencyTest = viewModel::cancelLatencyTest,
                onRunSpeedTest = viewModel::runSpeedTest,
                onCancelSpeedTest = viewModel::cancelSpeedTest,
                onExplain = { activeExplanation = it },
                onRequestPermission = onRequestPermission,
                onOpenAppSettings = onOpenAppSettings,
                onOpenLocationSettings = onOpenLocationSettings,
                onOpenWifiSettings = onOpenWifiSettings,
                onOpenRouterAdmin = { viewModel.openRouterAdmin(state.connected?.gatewayIp) },
                onExportCsv = viewModel::exportCsv,
                onOpenWalkTest = { currentTab = AirWaveTab.WALK },
                onCheckForUpdates = viewModel::checkForUpdates,
                onDownloadUpdate = viewModel::downloadUpdate,
                onOpenReleasePage = viewModel::openReleasePage,
                onRefresh = viewModel::refreshAll,
                modifier = contentModifier
            )
            AirWaveTab.CHANNEL -> ChannelScreen(
                state = state,
                onSelectBand = viewModel::selectBand,
                onRefreshScan = viewModel::requestWifiScan,
                onExportCsv = viewModel::exportCsv,
                onExplain = { activeExplanation = it },
                onRequestPermission = onRequestPermission,
                onOpenAppSettings = onOpenAppSettings,
                onOpenLocationSettings = onOpenLocationSettings,
                onClearScanHistory = viewModel::clearScanHistory,
                modifier = contentModifier
            )
            AirWaveTab.WALK -> WalkTestScreen(
                state = state,
                onAddPoint = viewModel::recordWalkTestPoint,
                onRemovePoint = viewModel::removeWalkTestPoint,
                onClear = viewModel::clearWalkTest,
                onExportCsv = viewModel::exportCsv,
                modifier = contentModifier
            )
            AirWaveTab.GLOSSARY -> GlossaryScreen(
                gatewayIp = state.connected?.gatewayIp,
                onOpenRouterAdmin = { viewModel.openRouterAdmin(state.connected?.gatewayIp) },
                modifier = contentModifier
            )
        }
    }

    activeExplanation?.let { explanation ->
        val accentRail = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
        ModalBottomSheet(
            onDismissRequest = { activeExplanation = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = explanation.title,
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = explanation.shortSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(14.dp))

                // Editorial left-accented analogy quote (zero grey card box)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            drawRect(
                                color = accentRail,
                                topLeft = Offset.Zero,
                                size = Size(2.5.dp.toPx(), size.height)
                            )
                        }
                        .padding(start = 12.dp, top = 2.dp, bottom = 2.dp)
                ) {
                    SectionEyebrow(text = "Penjelasan Gampang")
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = explanation.analogy,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (explanation.actionTips.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(12.dp))
                    SectionEyebrow(text = "Langkah Praktis")
                    Spacer(modifier = Modifier.height(6.dp))
                    explanation.actionTips.forEachIndexed { idx, tip ->
                        Row(
                            modifier = Modifier.padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${idx + 1}.",
                                style = MaterialTheme.typography.bodySmall.monoTabular().copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = tip,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Pengaturan",
                    style = MaterialTheme.typography.headlineSmall
                )

                SectionEyebrow(text = "Tema Aplikasi")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        ThemeMode.SYSTEM to "Ikut Sistem",
                        ThemeMode.LIGHT to "Terang",
                        ThemeMode.DARK to "Gelap"
                    ).forEach { (mode, label) ->
                        val selected = state.themeMode == mode
                        if (selected) {
                            Button(
                                onClick = { viewModel.setThemeMode(mode) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(label)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { viewModel.setThemeMode(mode) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(label)
                            }
                        }
                    }
                }

                SectionEyebrow(text = "Pemindaian")
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pindai otomatis tiap 60 detik",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Hanya saat aplikasi terbuka. Membantu memantau perubahan " +
                                    "lingkungan tanpa menekan tombol Pindai.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = state.isAutoRefreshEnabled,
                            onCheckedChange = { viewModel.setAutoRefreshEnabled(it) }
                        )
                    }
                }

                SectionEyebrow(text = "Tentang")
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Versi",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.labelSmall.monoTabular(),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "AirWave menganalisis Wi-Fi sepenuhnya di perangkat — " +
                                "tanpa server, tanpa akun, dan tanpa iklan. Data Anda " +
                                "tidak pernah dikirim keluar.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        showSettings = false
                        onOpenAppSettings()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Buka Pengaturan Aplikasi")
                }
            }
        }
    }
}
