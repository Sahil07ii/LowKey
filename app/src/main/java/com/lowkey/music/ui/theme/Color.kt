package com.lowkey.music.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

object LowKeyColors {
    // Deep Obsidian & Pure AMOLED Canvas
    val PureAmoledBlack = Color(0xFF000000)
    val VoidBlack = Color(0xFF050508)
    val Obsidian = Color(0xFF090A0F)
    val ElevatedSlate = Color(0xFF10121A)
    val DeepSurface = Color(0xFF161924)

    // Bespoke Consumer Media Accents
    val CrimsonGlow = Color(0xFFFA2D48)
    val RoseHighlight = Color(0xFFFF5E78)
    val HiResGold = Color(0xFFE9C97B)
    val OpusTeal = Color(0xFF5CE1D3)
    val WarmAmber = Color(0xFFF3A75E)

    // Typography Ink Hierarchy
    val InkPrimary = Color(0xFFF8F9FC)
    val InkSecondary = Color(0xFFB3B8C8)
    val InkTertiary = Color(0xFF6F7588)
    val InkMuted = Color(0xFF474C5C)

    // Glass & Specular Borders
    val GlassTintDark = Color(0xFF11131C)
    val GlassTintLight = Color(0xFFFFFFFF)
    val SpecularBright = Color(0x47FFFFFF)   // ~28% white top edge
    val SpecularSoft = Color(0x14FFFFFF)     // ~8% white mid edge
    val SpecularFaint = Color(0x05FFFFFF)    // ~2% bottom edge
    val DividerHairline = Color(0x14FFFFFF)
}

@Immutable
data class DynamicTrackPalette(
    val primaryGlow: Color = Color(0xFF9C6944),
    val secondaryGlow: Color = Color(0xFF244568),
    val tertiaryAccent: Color = Color(0xFFFF6B81),
    val deepShadow: Color = Color(0xFF0C101B),
    val dominantDark: Color = Color(0xFF0E1113),
    val onAccent: Color = Color(0xFFFFFFFF)
) {
    companion object {
        val Default = DynamicTrackPalette()
    }
}
