package com.lowkey.music.ui.theme

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen iOS 26 Apple Music ambient blurred color canvas extracted from active album art.
 */
@Composable
fun AmbientMeshBackground(
    palette: DynamicTrackPalette = LocalDynamicPalette.current,
    modifier: Modifier = Modifier,
    intensity: Float = 1.0f,
    animateMotion: Boolean = true,
    allowPureAmoledBlack: Boolean = true,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val isPureAmoled = LocalPureAmoledMode.current && allowPureAmoledBlack
    val effectiveIntensity = if (isPureAmoled) {
        (intensity * 0.24f).coerceIn(0.08f, 0.35f)
    } else {
        intensity.coerceIn(0.2f, 1.35f)
    }
    val baseCanvasColor = if (isPureAmoled) LowKeyColors.PureAmoledBlack else LowKeyColors.VoidBlack

    val animSpec = tween<Color>(durationMillis = 1200, easing = FastOutSlowInEasing)
    val primary by animateColorAsState(palette.primaryGlow, animSpec, label = "meshPrimary")
    val secondary by animateColorAsState(palette.secondaryGlow, animSpec, label = "meshSecondary")
    val tertiary by animateColorAsState(palette.tertiaryAccent, animSpec, label = "meshTertiary")
    val deepShadow by animateColorAsState(palette.deepShadow, animSpec, label = "meshShadow")

    val densityPx = LocalDensity.current.density
    val cachedBlurEffect = remember(densityPx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val blurPx = 58f * densityPx
            RenderEffect
                .createBlurEffect(blurPx, blurPx, Shader.TileMode.MIRROR)
                .asComposeRenderEffect()
        } else null
    }

    val (a, b, c) = if (animateMotion) {
        val infiniteTransition = rememberInfiniteTransition(label = "meshDrift")
        val phaseA by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "phaseA"
        )
        val phaseB by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 22_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "phaseB"
        )
        val phaseC by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 29_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "phaseC"
        )
        Triple(phaseA, phaseB, phaseC)
    } else {
        Triple(0.7f, 2.1f, 4.2f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseCanvasColor)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (cachedBlurEffect != null) {
                        renderEffect = cachedBlurEffect
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            val maxDim = maxOf(w, h)

            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        deepShadow.copy(alpha = if (isPureAmoled) 0.28f else 0.88f),
                        baseCanvasColor
                    )
                )
            )

            val c1 = Offset(
                x = w * (0.30f + 0.24f * cos(a)),
                y = h * (0.24f + 0.16f * sin(a * 0.85f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = (0.74f * effectiveIntensity).coerceIn(0f, 1f)),
                        primary.copy(alpha = (0.28f * effectiveIntensity).coerceIn(0f, 1f)),
                        Color.Transparent
                    ),
                    center = c1,
                    radius = maxDim * 0.72f
                ),
                radius = maxDim * 0.72f,
                center = c1,
                blendMode = BlendMode.Screen
            )

            val c2 = Offset(
                x = w * (0.76f + 0.20f * sin(b)),
                y = h * (0.54f + 0.22f * cos(b * 0.9f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondary.copy(alpha = (0.78f * effectiveIntensity).coerceIn(0f, 1f)),
                        secondary.copy(alpha = (0.22f * effectiveIntensity).coerceIn(0f, 1f)),
                        Color.Transparent
                    ),
                    center = c2,
                    radius = maxDim * 0.80f
                ),
                radius = maxDim * 0.80f,
                center = c2,
                blendMode = BlendMode.Plus
            )

            val c3 = Offset(
                x = w * (0.48f + 0.28f * cos(c + 1.1f)),
                y = h * (0.78f + 0.14f * sin(c))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tertiary.copy(alpha = (0.44f * effectiveIntensity).coerceIn(0f, 1f)),
                        tertiary.copy(alpha = (0.14f * effectiveIntensity).coerceIn(0f, 1f)),
                        Color.Transparent
                    ),
                    center = c3,
                    radius = maxDim * 0.65f
                ),
                radius = maxDim * 0.65f,
                center = c3,
                blendMode = BlendMode.Screen
            )

            val c4 = Offset(
                x = w * (0.22f + 0.18f * sin(a + 2.4f)),
                y = h * (0.68f + 0.15f * cos(c + 0.7f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        deepShadow.copy(alpha = 0.88f),
                        Color.Transparent
                    ),
                    center = c4,
                    radius = maxDim * 0.75f
                ),
                radius = maxDim * 0.75f,
                center = c4
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.18f),
                        0.45f to Color.Black.copy(alpha = 0.08f),
                        1.0f to Color.Black.copy(alpha = 0.48f)
                    )
                )
        )

        content()
    }
}
