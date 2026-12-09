package com.airwave.wifianalyzer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airwave.wifianalyzer.BuildConfig
import com.airwave.wifianalyzer.domain.ChannelUtils
import com.airwave.wifianalyzer.domain.model.PlainExplanation
import com.airwave.wifianalyzer.domain.model.ThemePreference
import com.airwave.wifianalyzer.ui.components.AirWaveIcons
import com.airwave.wifianalyzer.ui.components.SectionEyebrow
import com.airwave.wifianalyzer.ui.components.UpdateCheckCard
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
    var activeExplanation by remember { mutableStateOf<PlainExplanation?>(null) }
    var showExportMenu by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var pendingGlossaryId by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val semantic = LocalSemanticColors.current

    LaunchedEffect(state.actionMessage) {
        val message = state.actionMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.dismissActionMessage()
    }

    BackHandler(enabled = currentTab != AirWaveTab.STATUS) {
        currentTab = AirWaveTab.STATUS
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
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
                        val connected = state.connected
                        if (state.isWifiEnabled && connected != null) {
                            val quality = ChannelUtils.rssiToQuality(connected.rssiDbm)
                            val dotColor = semantic.colorFor(quality)
                            val bandShort = ChannelUtils.bandShortLabel(connected.band)
                            Surface(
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

                        Box {
                            IconButton(onClick = { showExportMenu = true }) {
                                Icon(
                                    imageVector = AirWaveIcons.Share,
                                    contentDescription = "Bagikan atau Ekspor",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            DropdownMenu(
                                expanded = showExportMenu,
                                onDismissRequest = { showExportMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Bagikan Ringkasan Teks (WA)") },
                                    onClick = {
                                        showExportMenu = false
                                        viewModel.shareTextSummary()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Ekspor Laporan CSV") },
                                    onClick = {
                                        showExportMenu = false
                                        viewModel.exportCsv()
                                    }
                                )
                            }
                        }

                        IconButton(onClick = { showSettingsSheet = true }) {
                            Icon(
                                imageVector = AirWaveIcons.Settings,
                                contentDescription = "Pengaturan & Tentang",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(19.dp)
                            )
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
                onCopyText = viewModel::copyText,
                onShareTextSummary = viewModel::shareTextSummary,
                onSaveBeforeSnapshot = viewModel::saveBeforeSnapshot,
                onClearBeforeSnapshot = viewModel::clearBeforeSnapshot,
                onDownloadUpdate = viewModel::downloadUpdate,
                onCancelUpdateDownload = viewModel::cancelUpdateDownload,
                onOpenReleasePage = viewModel::openReleasePage,
                onRefresh = viewModel::refreshAll,
                modifier = contentModifier
            )
            AirWaveTab.CHANNEL -> ChannelScreen(
                state = state,
                onSelectBand = viewModel::selectBand,
                onRefreshScan = viewModel::requestWifiScan,
                onExportCsv = viewModel::exportCsv,
                onClearScanHistory = viewModel::clearScanHistory,
                onExplain = { activeExplanation = it },
                onRequestPermission = onRequestPermission,
                onOpenAppSettings = onOpenAppSettings,
                onOpenLocationSettings = onOpenLocationSettings,
                onOpenWifiSettings = onOpenWifiSettings,
                onCopyText = viewModel::copyText,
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
                initialExpandedId = pendingGlossaryId,
                onInitialExpandedConsumed = { pendingGlossaryId = null },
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

                // Editorial left-accented analogy quote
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

                explanation.glossaryId?.let { targetGlossaryId ->
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = {
                            pendingGlossaryId = targetGlossaryId
                            activeExplanation = null
                            currentTab = AirWaveTab.GLOSSARY
                        },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = AirWaveIcons.BookGlossary,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Baca di Kamus")
                    }
                }
            }
        }
    }

    if (showSettingsSheet) {
        SettingsAndAboutSheet(
            state = state,
            onSelectTheme = viewModel::setThemePreference,
            onSaveCustomHost = viewModel::setCustomPingHost,
            onToggleHideUnsupported6Ghz = viewModel::setHideUnsupported6Ghz,
            onToggleAutoRefresh = viewModel::setAutoRefreshEnabled,
            onCheckForUpdates = viewModel::checkForUpdates,
            onDismiss = { showSettingsSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsAndAboutSheet(
    state: AirWaveUiState,
    onSelectTheme: (ThemePreference) -> Unit,
    onSaveCustomHost: (String) -> Unit,
    onToggleHideUnsupported6Ghz: (Boolean) -> Unit,
    onToggleAutoRefresh: (Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDismiss: () -> Unit
) {
    var hostInput by remember(state.settings.customPingHost) {
        mutableStateOf(state.settings.customPingHost)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Pengaturan & Tentang",
                style = MaterialTheme.typography.headlineSmall
            )

            // Theme selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionEyebrow(text = "Tampilan Tema")
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            ThemePreference.SYSTEM to "Sistem",
                            ThemePreference.LIGHT to "Terang",
                            ThemePreference.DARK to "Gelap"
                        ).forEach { (pref, title) ->
                            val selected = state.settings.theme == pref
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onSelectTheme(pref) },
                                shape = RoundedCornerShape(6.dp),
                                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                border = if (selected) {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                } else {
                                    null
                                }
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                        ),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Custom ping target
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionEyebrow(text = "Target Tes Internet Kustom")
                Text(
                    text = "Opsional. Kosongkan untuk memakai default Cloudflare (1.1.1.1) dan Quad9 (9.9.9.9).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = hostInput,
                        onValueChange = { hostInput = it.take(64) },
                        label = { Text("Host / IP (mis. 8.8.8.8)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onSaveCustomHost(hostInput) },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                    ) {
                        Text("Simpan")
                    }
                }
            }

            // 6 GHz tab visibility
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sembunyikan Tab 6 GHz",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (state.is6GhzHardwareSupported) {
                            "Perangkat ini mendukung pita 6 GHz (Wi-Fi 6E/7)."
                        } else {
                            "Perangkat ini belum mendukung 6 GHz secara perangkat keras."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Switch(
                    checked = state.settings.hideUnsupported6Ghz,
                    onCheckedChange = onToggleHideUnsupported6Ghz
                )
            }

            // Opt-in periodic scan (one scan per minute while the app is open)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Pindai Otomatis",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Perbarui daftar Wi-Fi sekitar setiap menit saat aplikasi terbuka.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Switch(
                    checked = state.settings.autoRefreshEnabled,
                    onCheckedChange = onToggleAutoRefresh
                )
            }

            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

            UpdateCheckCard(
                versionName = BuildConfig.VERSION_NAME,
                message = state.updateMessage,
                isChecking = state.isCheckingUpdate,
                onCheck = onCheckForUpdates
            )
        }
    }
}
