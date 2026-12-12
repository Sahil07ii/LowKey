package com.lowkey.music.ui.screens.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lowkey.music.domain.model.ArtistTarget
import com.lowkey.music.domain.model.BrowseGenreCategory
import com.lowkey.music.domain.model.DownloadProgress
import com.lowkey.music.domain.model.PlaylistSummary
import com.lowkey.music.domain.model.SearchResults
import com.lowkey.music.domain.model.Track
import com.lowkey.music.ui.components.BespokeArtwork
import com.lowkey.music.ui.components.DeleteDownloadDialog
import com.lowkey.music.ui.components.TrackRowItem
import com.lowkey.music.ui.theme.LocalDynamicPalette
import com.lowkey.music.ui.theme.LowKeyColors
import com.lowkey.music.ui.theme.liquidGlass
import com.lowkey.music.ui.theme.liquidGlassPill
import com.lowkey.music.ui.theme.tactileClickable

@Composable
fun GenreDetailScreen(
    category: BrowseGenreCategory,
    isLoading: Boolean,
    results: SearchResults,
    currentTrackId: String?,
    isPlaying: Boolean,
    downloads: Map<String, DownloadProgress>,
    downloadedIds: Set<String>,
    onBack: () -> Unit,
    onPlayAll: (Boolean) -> Unit,
    onPlayTrack: (Track) -> Unit,
    onDownloadTrack: (Track) -> Unit,
    onDeleteDownload: (String) -> Unit,
    onOpenArtist: (ArtistTarget) -> Unit,
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    bottomContentPadding: Dp
) {
    BackHandler(onBack = onBack)

    val palette = LocalDynamicPalette.current
    val startColor = Color(category.startColorHex)
    val endColor = Color(category.endColorHex)
    var pendingDeleteTrack by remember { mutableStateOf<Track?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "genre_gradient_header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(startColor, endColor)
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(24.dp)
                    )
            ) {
                // Decorative thematic watermark on the right
                GenreCardThematicArtwork(
                    category = category,
                    artworkUrl = results.playlists.firstOrNull()?.artworkUrl
                        ?: results.tracks.firstOrNull()?.artworkUrl,
                    modifier = Modifier
                        .matchParentSize()
                )

                // Left-to-right readability gradient
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                0.0f to startColor.copy(alpha = 0.96f),
                                0.55f to startColor.copy(alpha = 0.78f),
                                1.0f to endColor.copy(alpha = 0.35f)
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.28f))
                                .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(50))
                                .tactileClickable(onClick = onBack),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = "MOODS & GENRES",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.84f)
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = category.title,
                            style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = category.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }

                    if (!isLoading && results.tracks.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.White.copy(alpha = 0.94f))
                                    .tactileClickable { onPlayAll(false) }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Play All",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.Black
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color.Black.copy(alpha = 0.30f))
                                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(50))
                                    .tactileClickable { onPlayAll(true) }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shuffle,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Shuffle",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isLoading && results.tracks.isEmpty()) {
            item(key = "genre_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = palette.tertiaryAccent,
                        strokeWidth = 2.5.dp
                    )
                }
            }
        } else {
            if (results.playlists.isNotEmpty()) {
                item(key = "genre_playlists_header") {
                    Text(
                        text = "Featured ${category.title} Playlists",
                        style = MaterialTheme.typography.headlineMedium,
                        color = LowKeyColors.InkPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
                    )
                }
                item(key = "genre_playlists_row") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(results.playlists, key = { it.id }) { playlist ->
                            Column(
                                modifier = Modifier
                                    .width(152.dp)
                                    .liquidGlass(shape = RoundedCornerShape(20.dp))
                                    .tactileClickable { onOpenPlaylist(playlist) }
                                    .padding(10.dp)
                            ) {
                                BespokeArtwork(
                                    artworkUrl = playlist.artworkUrl,
                                    contentDescription = playlist.title,
                                    cornerRadius = 14.dp,
                                    modifier = Modifier.size(132.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = playlist.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = LowKeyColors.InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = playlist.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LowKeyColors.InkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (results.tracks.isNotEmpty()) {
                item(key = "genre_tracks_header") {
                    Text(
                        text = "${category.title} Songs",
                        style = MaterialTheme.typography.headlineMedium,
                        color = LowKeyColors.InkPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                }
                items(results.tracks, key = { it.id }) { track ->
                    val isDone = track.id in downloadedIds || track.isDownloaded
                    TrackRowItem(
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        isPlaying = isPlaying,
                        onClick = { onPlayTrack(track) },
                        downloadProgress = downloads[track.id],
                        isDownloaded = isDone,
                        onDownloadClick = {
                            if (isDone) pendingDeleteTrack = track
                            else onDownloadTrack(track)
                        },
                        onArtistClick = { t ->
                            onOpenArtist(ArtistTarget(t.artistId, t.artist, t.artworkUrl))
                        },
                        onMoreClick = { onAddToPlaylist(track) },
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            } else {
                item(key = "genre_empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .liquidGlass(shape = RoundedCornerShape(20.dp))
                            .padding(20.dp)
                    ) {
                        Text(
                            text = "No ${category.title} tracks found right now. Check your connection and try again.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LowKeyColors.InkSecondary
                        )
                    }
                }
            }
        }
    }

    pendingDeleteTrack?.let { targetTrack ->
        DeleteDownloadDialog(
            title = "Delete Downloaded Song?",
            message = "Remove '${targetTrack.title}' from offline device storage?",
            onConfirm = {
                onDeleteDownload(targetTrack.id)
                pendingDeleteTrack = null
            },
            onDismiss = { pendingDeleteTrack = null }
        )
    }
}
