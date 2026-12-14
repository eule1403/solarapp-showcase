package io.github.solarappshowcase.app.ui.theme

import androidx.compose.ui.graphics.Color

// Semantic threshold colors
val SolarGreen = Color(0xFF22C55E)
val SolarAmber = Color(0xFFF59E0B)
val SolarOrange = Color(0xFFF97316)
val SolarGold = Color(0xFFD97706)
val SolarCoolBlue = Color(0xFF38BDF8)
val SolarRed = Color(0xFFEF4444)
val SolarMagenta = Color(0xFFD946EF) // Bold accent for >= 300 W

/**
 * Schwellenwert-Farblogik für Stromeingang laut IMPROVEMENTS.md:
 * - 0 bis 50 W: kühlblau, schwache Leistung
 * - 50 bis 200 W: grün / Primary
 * - 200 bis 300 W: orange / amber
 * - 300 W oder darüber: magenta / kräftiger Akzent
 */
fun getPowerColor(power: Double?): Color {
    val currentPower = power ?: 0.0
    return when {
        currentPower < 50.0 -> SolarCoolBlue
        currentPower < 200.0 -> SolarGreen
        currentPower < 300.0 -> SolarAmber
        else -> SolarMagenta
    }
}

// Dark Mode palette
val DarkBackground = Color(0xFF151618)
val DarkSurfaceCard = Color(0xFF1E2024)
val DarkElevatedContainer = Color(0xFF26292E)
val DarkCardBorder = Color.White.copy(alpha = 0.06f)
val DarkTextPrimary = Color(0xFFF1F5F9)
val DarkTextSecondary = Color(0xFF94A3B8)
val DarkOutline = Color(0xFF2E3440)

// Named colors used by the balcony illustration.
val HeroPanelBlue = Color(0xFF071A2C)
val HeroWindowLight = Color(0xFFFFE8B2)
val HeroEnergyGreen = Color(0xFF10B981)
val HeroUnitGray = Color(0xFF68727D)

// Light Mode palette
val LightBackground = Color(0xFFF8FAFC)
val LightSurfaceCard = Color(0xFFFFFFFF)
val LightElevatedContainer = Color(0xFFF1F5F9)
val LightTextPrimary = Color(0xFF0F172A)
val LightTextSecondary = Color(0xFF64748B)
val LightOutline = Color(0xFFE2E8F0)

// Primary accents
val PrimaryBlue = Color(0xFF0284C7)
val PrimaryBlueDark = Color(0xFF38BDF8)
