package com.lowkey.music.ui.screens.search

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Nightlife
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.lowkey.music.domain.model.BrowseGenreCategory
import com.lowkey.music.ui.theme.tactileClickable

@Composable
fun BrowseGenresGridRows(
    categories: List<BrowseGenreCategory>,
    genreArtworks: Map<String, String>,
    onGenreClick: (BrowseGenreCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = categories.chunked(2)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        rows.forEach { pair ->
            BrowseGenreRow(
                pair = pair,
                genreArtworks = genreArtworks,
                onGenreClick = onGenreClick
            )
        }
    }
}

@Composable
fun BrowseGenreRow(
    pair: List<BrowseGenreCategory>,
    genreArtworks: Map<String, String>,
    onGenreClick: (BrowseGenreCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        pair.forEach { category ->
            BrowseGenreCard(
                category = category,
                artworkUrl = genreArtworks[category.id],
                onClick = { onGenreClick(category) },
                modifier = Modifier.weight(1f)
            )
        }
        if (pair.size == 1) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun BrowseGenreCard(
    category: BrowseGenreCategory,
    artworkUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = remember { RoundedCornerShape(16.dp) }
    val startColor = Color(category.startColorHex)
    val endColor = Color(category.endColorHex)
    val baseGradient = remember(category.id) {
        Brush.horizontalGradient(colors = listOf(startColor, endColor))
    }
    val overlayGradient = remember(category.id) {
        Brush.horizontalGradient(
            0.0f to startColor.copy(alpha = 1.0f),
            0.40f to startColor.copy(alpha = 0.92f),
            0.72f to endColor.copy(alpha = 0.56f),
            1.0f to endColor.copy(alpha = 0.25f)
        )
    }

    Box(
        modifier = modifier
            .height(116.dp)
            .clip(shape)
            .background(baseGradient)
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.16f),
                shape = shape
            )
            .tactileClickable(pressedScale = 0.96f, onClick = onClick)
    ) {
        // Right-aligned thematic artwork & abstract pattern
        GenreCardThematicArtwork(
            category = category,
            artworkUrl = artworkUrl,
            modifier = Modifier.matchParentSize()
        )

        // Smooth horizontal linear gradient overlay: solid mood color on left (alpha = 1.0f) -> 0.25f on right
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(overlayGradient)
        )

        Text(
            text = category.title,
            color = Color.White,
            fontSize = 16.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp)
                .fillMaxWidth(0.76f)
        )
    }
}

@Composable
fun GenreCardThematicArtwork(
    category: BrowseGenreCategory,
    artworkUrl: String?,
    modifier: Modifier = Modifier
) {
    val icon = categoryThematicIcon(category)

    Box(modifier = modifier) {
        // Right-aligned abstract/instrument geometric artwork
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .fillMaxWidth(0.58f)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width * 0.68f, size.height * 0.45f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.10f),
                    radius = size.minDimension * 0.65f,
                    center = center
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = size.minDimension * 0.44f,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.08f),
                    radius = size.minDimension * 0.25f,
                    center = Offset(size.width * 0.25f, size.height * 0.85f)
                )
            }

            // Tilted album-card silhouette with category emblem
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = 8.dp, y = (-4).dp)
                    .size(74.dp)
                    .rotate(14f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.18f))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(36.dp)
                )
            }

            if (!artworkUrl.isNullOrBlank()) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = category.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

private fun categoryThematicIcon(category: BrowseGenreCategory): ImageVector = when (category) {
    BrowseGenreCategory.LIVE -> Icons.Rounded.LiveTv
    BrowseGenreCategory.HITS -> Icons.Rounded.Star
    BrowseGenreCategory.ALTERNATIVE -> Icons.Rounded.Waves
    BrowseGenreCategory.POP -> Icons.Rounded.Mic
    BrowseGenreCategory.HIP_HOP -> Icons.Rounded.Headphones
    BrowseGenreCategory.COUNTRY -> Icons.Rounded.Radio
    BrowseGenreCategory.DANCE -> Icons.Rounded.Nightlife
    BrowseGenreCategory.ROCK -> Icons.Rounded.Bolt
    BrowseGenreCategory.LATIN -> Icons.Rounded.LocalFireDepartment
    BrowseGenreCategory.RNB -> Icons.Rounded.Album
    BrowseGenreCategory.WORKOUT -> Icons.Rounded.FitnessCenter
    BrowseGenreCategory.CHILL -> Icons.Rounded.Spa
    BrowseGenreCategory.PARTY -> Icons.Rounded.Celebration
    BrowseGenreCategory.FOCUS -> Icons.Rounded.Psychology
    BrowseGenreCategory.ELECTRONIC -> Icons.Rounded.Equalizer
    BrowseGenreCategory.CLASSICAL -> Icons.Rounded.Piano
    BrowseGenreCategory.JAZZ -> Icons.Rounded.QueueMusic
    BrowseGenreCategory.KPOP -> Icons.Rounded.AutoAwesome
    BrowseGenreCategory.METAL -> Icons.Rounded.Speaker
    BrowseGenreCategory.SOUL -> Icons.Rounded.Favorite
    BrowseGenreCategory.BOLLYWOOD -> Icons.Rounded.MusicNote
    BrowseGenreCategory.SLEEP -> Icons.Rounded.Bedtime
    BrowseGenreCategory.ACOUSTIC -> Icons.Rounded.GraphicEq
}
