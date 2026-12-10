package com.lowkey.music.ui.screens.player

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.lowkey.music.domain.model.SyncedLyrics
import com.lowkey.music.ui.theme.LocalDynamicPalette
import com.lowkey.music.ui.theme.LowKeyColors
import com.lowkey.music.ui.theme.LowKeyTextStyles
import com.lowkey.music.ui.theme.tactileClickable
import kotlin.math.abs

/**
 * Apple Music-style live synced lyrics canvas:
 * - Active line scales up, glows brightly, and smoothly auto-scrolls to center
 * - Inactive lines remain softly blurred & dimmed (alpha = 0.35f)
 * - Tapping any line seeks the player to that exact timestamp
 */
@Composable
fun LiveLyricsView(
    lyrics: SyncedLyrics?,
    isLoading: Boolean,
    positionMs: Long,
    onSeekToMs: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalDynamicPalette.current
    val listState = rememberLazyListState()

    val nearBlurEffect = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RenderEffect.createBlurEffect(2.0f, 2.0f, Shader.TileMode.CLAMP).asComposeRenderEffect()
        } else null
    }
    val farBlurEffect = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RenderEffect.createBlurEffect(3.8f, 3.8f, Shader.TileMode.CLAMP).asComposeRenderEffect()
        } else null
    }

    if (isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = palette.tertiaryAccent, strokeWidth = 2.5.dp)
        }
        return
    }

    if (lyrics == null || (!lyrics.isSynced && lyrics.plainLyrics.isNullOrBlank())) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Lyrics Unavailable",
                    style = MaterialTheme.typography.headlineMedium,
                    color = LowKeyColors.InkPrimary
                )
                Text(
                    text = "No time-synced lyrics found on LRCLIB for this recording.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LowKeyColors.InkSecondary
                )
            }
        }
        return
    }

    if (!lyrics.isSynced) {
        val plainLines = remember(lyrics.plainLyrics) {
            lyrics.plainLyrics.orEmpty().lines().filter { it.isNotBlank() }
        }
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 48.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            itemsIndexed(plainLines, key = { idx, _ -> idx }) { _, line ->
                Text(
                    text = line,
                    style = LowKeyTextStyles.LyricInactive,
                    color = LowKeyColors.InkPrimary.copy(alpha = 0.85f)
                )
            }
        }
        return
    }

    val activeIndex = remember(lyrics.lines, positionMs) {
        lyrics.lines.indexOfLast { it.timestampMs <= positionMs + 180L }.coerceAtLeast(0)
    }

    LaunchedEffect(activeIndex) {
        if (activeIndex in lyrics.lines.indices) {
            listState.animateScrollToItem(
                index = activeIndex,
                scrollOffset = -260
            )
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 26.dp, vertical = 180.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        itemsIndexed(
            items = lyrics.lines,
            key = { index, item -> "${index}_${item.timestampMs}" }
        ) { index, line ->
            val isActive = index == activeIndex
            val distance = abs(index - activeIndex)

            val scale by animateFloatAsState(
                targetValue = if (isActive) 1.06f else 0.94f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
                label = "lyricScale"
            )
            val alpha by animateFloatAsState(
                targetValue = when {
                    isActive -> 1.0f
                    distance == 1 -> 0.42f
                    else -> 0.30f
                },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "lyricAlpha"
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0f, 0.5f)
                        this.alpha = alpha
                        if (!isActive && distance <= 4) {
                            renderEffect = if (distance == 1) nearBlurEffect else farBlurEffect
                        }
                    }
                    .tactileClickable(pressedScale = 0.97f) {
                        onSeekToMs(line.timestampMs)
                    }
                    .padding(vertical = 4.dp)
            ) {
                Text(
                    text = line.text,
                    style = if (isActive) LowKeyTextStyles.LyricActive else LowKeyTextStyles.LyricInactive,
                    color = if (isActive) Color.White else LowKeyColors.InkSecondary
                )
            }
        }
    }
}
