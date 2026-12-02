package com.airwave.wifianalyzer.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.airwave.wifianalyzer.domain.model.PlainExplanation
import com.airwave.wifianalyzer.ui.components.AirWaveIcons
import com.airwave.wifianalyzer.ui.screens.ChannelScreen
import com.airwave.wifianalyzer.ui.screens.GlossaryScreen
import com.airwave.wifianalyzer.ui.screens.StatusScreen

private enum class AirWaveTab(val label: String) {
    STATUS("Status"),
    CHANNEL("Channel"),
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
    var currentTab by remember { mutableStateOf(AirWaveTab.STATUS) }
    var activeExplanation by remember { mutableStateOf<PlainExplanation?>(null) }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = "AirWave",
                            style = MaterialTheme.typography.headlineSmall
                        )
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
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(
                        selected = currentTab == AirWaveTab.STATUS,
                        onClick = { currentTab = AirWaveTab.STATUS },
                        icon = { Icon(AirWaveIcons.Wifi, contentDescription = "Status") },
                        label = { Text("Status") }
                    )
                    NavigationBarItem(
                        selected = currentTab == AirWaveTab.CHANNEL,
                        onClick = { currentTab = AirWaveTab.CHANNEL },
                        icon = { Icon(AirWaveIcons.ChannelBars, contentDescription = "Channel") },
                        label = { Text("Channel") }
                    )
                    NavigationBarItem(
                        selected = currentTab == AirWaveTab.GLOSSARY,
                        onClick = { currentTab = AirWaveTab.GLOSSARY },
                        icon = { Icon(AirWaveIcons.BookGlossary, contentDescription = "Kamus") },
                        label = { Text("Kamus") }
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
                onExplain = { activeExplanation = it },
                onRequestPermission = onRequestPermission,
                onOpenAppSettings = onOpenAppSettings,
                onOpenLocationSettings = onOpenLocationSettings,
                onOpenWifiSettings = onOpenWifiSettings,
                modifier = contentModifier
            )
            AirWaveTab.CHANNEL -> ChannelScreen(
                state = state,
                onSelectBand = viewModel::selectBand,
                onRefreshScan = viewModel::requestWifiScan,
                onExplain = { activeExplanation = it },
                onRequestPermission = onRequestPermission,
                onOpenAppSettings = onOpenAppSettings,
                onOpenLocationSettings = onOpenLocationSettings,
                modifier = contentModifier
            )
            AirWaveTab.GLOSSARY -> GlossaryScreen(
                gatewayIp = state.connected?.gatewayIp,
                modifier = contentModifier
            )
        }
    }

    activeExplanation?.let { explanation ->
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
                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Penjelasan Gampang",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = explanation.analogy,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (explanation.actionTips.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Saran Praktis",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    explanation.actionTips.forEach { tip ->
                        Text(
                            text = "• $tip",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
