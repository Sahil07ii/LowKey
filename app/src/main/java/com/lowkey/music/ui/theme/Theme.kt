package com.lowkey.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

val LocalDynamicPalette = staticCompositionLocalOf { DynamicTrackPalette.Default }
val LocalGlassBlurIntensity = staticCompositionLocalOf { 1.0f }
val LocalBackdropBlurState = staticCompositionLocalOf<LiquidGlassBackdropState?> { null }
val LocalPureAmoledMode = staticCompositionLocalOf { false }

private val LowKeyAppleLiquidGlassColorScheme = darkColorScheme(
    primary = LowKeyColors.CrimsonGlow,
    onPrimary = LowKeyColors.InkPrimary,
    secondary = LowKeyColors.OpusTeal,
    onSecondary = LowKeyColors.VoidBlack,
    tertiary = LowKeyColors.HiResGold,
    background = LowKeyColors.VoidBlack,
    onBackground = LowKeyColors.InkPrimary,
    surface = LowKeyColors.Obsidian,
    onSurface = LowKeyColors.InkPrimary,
    surfaceVariant = LowKeyColors.ElevatedSlate,
    onSurfaceVariant = LowKeyColors.InkSecondary,
    outline = LowKeyColors.DividerHairline,
    outlineVariant = LowKeyColors.SpecularSoft
)

private val LowKeyPureAmoledColorScheme = LowKeyAppleLiquidGlassColorScheme.copy(
    background = LowKeyColors.PureAmoledBlack,
    surface = LowKeyColors.PureAmoledBlack,
    surfaceVariant = LowKeyColors.VoidBlack
)

@Composable
fun LowKeyTheme(
    dynamicPalette: DynamicTrackPalette = DynamicTrackPalette.Default,
    glassBlurIntensity: Float = 1.0f,
    pureAmoledMode: Boolean = false,
    backdropBlurState: LiquidGlassBackdropState? = null,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalDynamicPalette provides dynamicPalette,
        LocalGlassBlurIntensity provides glassBlurIntensity.coerceIn(0.25f, 1.5f),
        LocalPureAmoledMode provides pureAmoledMode,
        LocalBackdropBlurState provides backdropBlurState
    ) {
        MaterialTheme(
            colorScheme = if (pureAmoledMode) LowKeyPureAmoledColorScheme else LowKeyAppleLiquidGlassColorScheme,
            typography = LowKeyTypography,
            content = content
        )
    }
}
