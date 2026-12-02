package com.airwave.wifianalyzer.ui.theme

import androidx.compose.ui.graphics.Color
import com.airwave.wifianalyzer.domain.model.CongestionLevel
import com.airwave.wifianalyzer.domain.model.SignalQuality

// Stone-Paper (Light) & Obsidian-Carbon (Dark) Precision Utility Palette
val LightBackground = Color(0xFFF6F6F3)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEEEEEC)
val LightOutlineVariant = Color(0xFFE2E2DE)
val LightOnSurface = Color(0xFF141413)
val LightOnSurfaceVariant = Color(0xFF64645F)
val LightPrimary = Color(0xFF141413)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFEAEAE6)
val LightOnPrimaryContainer = Color(0xFF141413)

val DarkBackground = Color(0xFF0A0A0B)
val DarkSurface = Color(0xFF131315)
val DarkSurfaceVariant = Color(0xFF1E1E22)
val DarkOutlineVariant = Color(0xFF28282D)
val DarkOnSurface = Color(0xFFF5F5F4)
val DarkOnSurfaceVariant = Color(0xFF9898A0)
val DarkPrimary = Color(0xFFF5F5F4)
val DarkOnPrimary = Color(0xFF0A0A0B)
val DarkPrimaryContainer = Color(0xFF232328)
val DarkOnPrimaryContainer = Color(0xFFF5F5F4)

// Calibrated Semantic RF Status Colors (used strictly for live signal, congestion, latency)
val SignalGoodLight = Color(0xFF15803D)
val SignalGoodBgLight = Color(0xFFECFDF3)
val SignalGoodDark = Color(0xFF34D399)
val SignalGoodBgDark = Color(0xFF064E3B)

val SignalModerateLight = Color(0xFFC2410C)
val SignalModerateBgLight = Color(0xFFFFF7ED)
val SignalModerateDark = Color(0xFFFBBF24)
val SignalModerateBgDark = Color(0xFF451A03)

val SignalWeakLight = Color(0xFFDC2626)
val SignalWeakBgLight = Color(0xFFFEF2F2)
val SignalWeakDark = Color(0xFFF87171)
val SignalWeakBgDark = Color(0xFF450A0A)

data class SemanticColors(
    val good: Color,
    val goodContainer: Color,
    val moderate: Color,
    val moderateContainer: Color,
    val weak: Color,
    val weakContainer: Color
) {
    fun colorFor(quality: SignalQuality): Color = when (quality) {
        SignalQuality.GOOD -> good
        SignalQuality.MODERATE -> moderate
        SignalQuality.WEAK -> weak
    }

    fun containerFor(quality: SignalQuality): Color = when (quality) {
        SignalQuality.GOOD -> goodContainer
        SignalQuality.MODERATE -> moderateContainer
        SignalQuality.WEAK -> weakContainer
    }

    fun colorFor(level: CongestionLevel): Color = when (level) {
        CongestionLevel.QUIET -> good
        CongestionLevel.MODERATE -> moderate
        CongestionLevel.CROWDED -> weak
    }

    fun containerFor(level: CongestionLevel): Color = when (level) {
        CongestionLevel.QUIET -> goodContainer
        CongestionLevel.MODERATE -> moderateContainer
        CongestionLevel.CROWDED -> weakContainer
    }
}
