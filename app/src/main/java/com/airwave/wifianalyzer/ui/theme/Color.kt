package com.airwave.wifianalyzer.ui.theme

import androidx.compose.ui.graphics.Color
import com.airwave.wifianalyzer.domain.model.CongestionLevel
import com.airwave.wifianalyzer.domain.model.SignalQuality

// Neutral Clean Telemetry Surface Tokens
val LightBackground = Color(0xFFF8FAFC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF1F5F9)
val LightOutlineVariant = Color(0xFFE2E8F0)
val LightOnSurface = Color(0xFF0F172A)
val LightOnSurfaceVariant = Color(0xFF475569)
val LightPrimary = Color(0xFF0284C7)
val LightPrimaryContainer = Color(0xFFE0F2FE)

val DarkBackground = Color(0xFF0B1120)
val DarkSurface = Color(0xFF111827)
val DarkSurfaceVariant = Color(0xFF1E293B)
val DarkOutlineVariant = Color(0xFF334155)
val DarkOnSurface = Color(0xFFF1F5F9)
val DarkOnSurfaceVariant = Color(0xFF94A3B8)
val DarkPrimary = Color(0xFF38BDF8)
val DarkPrimaryContainer = Color(0xFF0C4A6E)

// Semantic Network Status Colors
val SignalGoodLight = Color(0xFF15803D)
val SignalGoodBgLight = Color(0xFFDCFCE7)
val SignalGoodDark = Color(0xFF4ADE80)
val SignalGoodBgDark = Color(0xFF14532D)

val SignalModerateLight = Color(0xFFB45309)
val SignalModerateBgLight = Color(0xFFFEF3C7)
val SignalModerateDark = Color(0xFFFBBF24)
val SignalModerateBgDark = Color(0xFF78350F)

val SignalWeakLight = Color(0xFFB91C1C)
val SignalWeakBgLight = Color(0xFFFEE2E2)
val SignalWeakDark = Color(0xFFF87171)
val SignalWeakBgDark = Color(0xFF7F1D1D)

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
