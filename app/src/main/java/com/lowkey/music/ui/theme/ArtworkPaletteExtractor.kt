package com.lowkey.music.ui.theme

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

object ArtworkPaletteExtractor {

    private val paletteCache = ConcurrentHashMap<String, DynamicTrackPalette>()

    suspend fun extract(context: Context, artworkUrl: String?): DynamicTrackPalette {
        if (artworkUrl.isNullOrBlank()) return DynamicTrackPalette.Default
        paletteCache[artworkUrl]?.let { return it }

        return withContext(Dispatchers.IO) {
            runCatching {
                val loader = SingletonImageLoader.get(context)
                val request = ImageRequest.Builder(context)
                    .data(artworkUrl)
                    .allowHardware(false)
                    .size(160)
                    .build()

                val result = loader.execute(request) as? SuccessResult
                    ?: return@withContext DynamicTrackPalette.Default
                val bitmap = result.image.toBitmap()
                val palette = Palette.from(bitmap)
                    .maximumColorCount(16)
                    .generate()

                val fallbackPrimary = LowKeyColors.CrimsonGlow.toArgb()
                val rawPrimary = palette.vibrantSwatch?.rgb
                    ?: palette.dominantSwatch?.rgb
                    ?: palette.lightVibrantSwatch?.rgb
                    ?: fallbackPrimary

                val rawSecondary = palette.darkVibrantSwatch?.rgb
                    ?: palette.mutedSwatch?.rgb
                    ?: shiftHue(rawPrimary, 42f)

                val rawTertiary = palette.lightVibrantSwatch?.rgb
                    ?: palette.vibrantSwatch?.rgb
                    ?: shiftHue(rawPrimary, -34f)

                val rawShadow = palette.darkMutedSwatch?.rgb
                    ?: darkenColor(rawSecondary, 0.72f)

                val dominantDarkInt = palette.getDarkMutedColor(
                    palette.getDarkVibrantColor(
                        darkenColor(palette.getDominantColor(0xFF0E1113.toInt()), 0.84f)
                    )
                )

                val extracted = DynamicTrackPalette(
                    primaryGlow = Color(harmonizeForAmbientGlow(rawPrimary, minSat = 0.38f, targetLuma = 0.44f)),
                    secondaryGlow = Color(harmonizeForAmbientGlow(rawSecondary, minSat = 0.32f, targetLuma = 0.28f)),
                    tertiaryAccent = Color(harmonizeForAmbientGlow(rawTertiary, minSat = 0.52f, targetLuma = 0.56f)),
                    deepShadow = Color(darkenColor(rawShadow, 0.80f)),
                    dominantDark = Color(clampToRichDarkBase(dominantDarkInt))
                )
                paletteCache[artworkUrl] = extracted
                extracted
            }.getOrDefault(DynamicTrackPalette.Default)
        }
    }

    private fun clampToRichDarkBase(argb: Int): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        hsl[1] = hsl[1].coerceAtMost(0.42f)
        hsl[2] = hsl[2].coerceIn(0.045f, 0.095f)
        return ColorUtils.HSLToColor(hsl)
    }

    private fun harmonizeForAmbientGlow(argb: Int, minSat: Float, targetLuma: Float): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        if (hsl[1] < minSat) {
            hsl[1] = minSat.coerceAtMost(0.65f)
        }
        hsl[2] = ((hsl[2] * 0.55f) + (targetLuma * 0.45f)).coerceIn(0.18f, 0.62f)
        return ColorUtils.HSLToColor(hsl)
    }

    private fun shiftHue(argb: Int, deltaDeg: Float): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        hsl[0] = (hsl[0] + deltaDeg + 360f) % 360f
        return ColorUtils.HSLToColor(hsl)
    }

    private fun darkenColor(argb: Int, factor: Float): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        hsl[2] = (hsl[2] * (1f - factor)).coerceIn(0.04f, 0.14f)
        return ColorUtils.HSLToColor(hsl)
    }
}
