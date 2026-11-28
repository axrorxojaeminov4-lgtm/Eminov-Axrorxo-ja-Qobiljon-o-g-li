package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Brand & Semantic Palette
val IndigoPrimary = Color(0xFF4F46E5)
val IndigoPrimaryDark = Color(0xFF818CF8)
val IndigoContainerLight = Color(0xFFE0E7FF)
val IndigoContainerDark = Color(0xFF312E81)

val BlueSecondary = Color(0xFF3B82F6)
val BlueSecondaryDark = Color(0xFF60A5FA)
val BlueContainerLight = Color(0xFFDBEAFE)
val BlueContainerDark = Color(0xFF1E3A8A)

val EmeraldSuccess = Color(0xFF10B981)
val EmeraldSuccessDark = Color(0xFF34D399)
val EmeraldContainerLight = Color(0xFFD1FAE5)
val EmeraldContainerDark = Color(0xFF064E3B)

val AmberWarning = Color(0xFFF59E0B)
val AmberWarningDark = Color(0xFFFBBF24)
val AmberContainerLight = Color(0xFFFEF3C7)
val AmberContainerDark = Color(0xFF78350F)

val RoseError = Color(0xFFEF4444)
val RoseErrorDark = Color(0xFFF87171)
val RoseContainerLight = Color(0xFFFEE2E2)
val RoseContainerDark = Color(0xFF7F1D1D)

// Neutral Surfaces
val LightBackground = Color(0xFFF8FAFC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF1F5F9)
val LightOutline = Color(0xFFCBD5E1)
val LightOutlineVariant = Color(0xFFE2E8F0)
val LightOnSurface = Color(0xFF0F172A)
val LightOnSurfaceVariant = Color(0xFF475569)

val DarkBackground = Color(0xFF0B1120)
val DarkSurface = Color(0xFF162032)
val DarkSurfaceVariant = Color(0xFF223047)
val DarkOutline = Color(0xFF475569)
val DarkOutlineVariant = Color(0xFF334155)
val DarkOnSurface = Color(0xFFF8FAFC)
val DarkOnSurfaceVariant = Color(0xFF94A3B8)

val CoverColors = listOf(
    "#4F46E5", // Indigo
    "#3B82F6", // Blue
    "#10B981", // Emerald
    "#F59E0B", // Amber
    "#EF4444", // Rose
    "#8B5CF6", // Violet
    "#0EA5E9", // Sky
    "#14B8A6", // Teal
    "#EC4899", // Pink
    "#64748B"  // Slate
)

fun parseHexColor(hex: String, fallback: Color = IndigoPrimary): Color {
    return try {
        val clean = hex.removePrefix("#")
        val parsed = clean.toLong(16)
        when (clean.length) {
            6 -> Color(0xFF000000L or parsed)
            8 -> Color(parsed)
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}
