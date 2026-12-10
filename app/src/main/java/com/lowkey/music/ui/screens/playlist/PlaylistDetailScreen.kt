package com.lowkey.music.ui.screens.playlist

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lowkey.music.domain.model.ArtistTarget
import com.lowkey.music.domain.model.PlaylistSummary
import com.lowkey.music.domain.model.Track
import com.lowkey.music.ui.components.BespokeArtwork
import com.lowkey.music.ui.components.DeleteDownloadDialog
import com.lowkey.music.ui.components.TrackRowItem
import com.lowkey.music.ui.components.formatTimeMs
import com.lowkey.music.ui.theme.LocalDynamicPalette
import com.lowkey.music.ui.theme.LowKeyColors
import com.lowkey.music.ui.theme.liquidGlass
import com.lowkey.music.ui.theme.liquidGlassPill
import com.lowkey.music.ui.theme.tactileClickable

@Composable
fun PlaylistDetailScreen(
    playlist: PlaylistSummary,
    onBack: () -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onOpenArtist: (ArtistTarget) -> Unit,
    bottomContentPadding: Dp,
    viewModel: PlaylistDetailViewModel = hiltViewModel()
) {
    LaunchedEffect(playlist.id) {
        viewModel.loadPlaylist(playlist)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val downloads by viewModel.downloadsState.collectAsStateWithLifecycle()
    val downloadedIds by viewModel.downloadedTrackIds.collectAsStateWithLifecycle()
    val palette = LocalDynamicPalette.current
    var pendingDeleteTrack by remember { mutableStateOf<Track?>(null) }

    val isLocalPlaylist = playlist.id.startsWith("local_")
    val totalDurationMs = uiState.tracks.sumOf { it.durationMs }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "top_bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .liquidGlassPill()
                        .tactileClickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = LowKeyColors.InkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (isLocalPlaylist) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .liquidGlassPill()
                            .tactileClickable { viewModel.deleteLocalPlaylist(onBack) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete playlist",
                            tint = LowKeyColors.CrimsonGlow,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        item(key = "hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BespokeArtwork(
                    artworkUrl = uiState.tracks.firstOrNull()?.artworkUrl ?: playlist.artworkUrl,
                    contentDescription = playlist.title,
                    cornerRadius = 24.dp,
                    glowColor = palette.primaryGlow,
                    modifier = Modifier.size(200.dp)
                )
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = playlist.title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = LowKeyColors.InkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = buildString {
                        append(playlist.subtitle)
                        if (uiState.tracks.isNotEmpty()) {
                            append(" • ${uiState.tracks.size} tracks")
                            if (totalDurationMs > 0L) append(" • ${formatTimeMs(totalDurationMs)}")
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = LowKeyColors.InkSecondary
                )
                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .liquidGlassPill(isSelected = true, accentColor = palette.tertiaryAccent)
                            .tactileClickable { viewModel.playAll(shuffled = false) }
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = LowKeyColors.InkPrimary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Play", style = MaterialTheme.typography.titleSmall, color = LowKeyColors.InkPrimary)
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .liquidGlassPill()
                            .tactileClickable { viewModel.playAll(shuffled = true) }
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = LowKeyColors.InkPrimary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Shuffle", style = MaterialTheme.typography.titleSmall, color = LowKeyColors.InkPrimary)
                    }
                }
            }
        }

        if (uiState.isLoading) {
            item(key = "loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = palette.tertiaryAccent, strokeWidth = 2.5.dp)
                }
            }
        } else if (uiState.tracks.isEmpty()) {
            item(key = "empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .liquidGlass(shape = RoundedCornerShape(20.dp))
                        .padding(20.dp)
                ) {
                    Text(
                        text = if (isLocalPlaylist) {
                            "This playlist is empty. Tap the + button on any song to add it here."
                        } else {
                            "No tracks found in this playlist."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = LowKeyColors.InkSecondary
                    )
                }
            }
        } else {
            items(uiState.tracks, key = { it.id }) { track ->
                val isDone = track.id in downloadedIds || track.isDownloaded
                TrackRowItem(
                    track = track,
                    isCurrent = track.id == playback.currentTrack?.id,
                    isPlaying = playback.isPlaying,
                    onClick = { viewModel.playFromTrack(track) },
                    downloadProgress = downloads[track.id],
                    isDownloaded = isDone,
                    onDownloadClick = {
                        if (isDone) pendingDeleteTrack = track
                        else viewModel.downloadTrack(track)
                    },
                    onArtistClick = { t ->
                        onOpenArtist(ArtistTarget(t.artistId, t.artist, t.artworkUrl))
                    },
                    onMoreClick = {
                        if (isLocalPlaylist) viewModel.removeFromLocalPlaylist(track.id)
                        else onAddToPlaylist(track)
                    },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }

    pendingDeleteTrack?.let { targetTrack ->
        DeleteDownloadDialog(
            title = "Delete Downloaded Song?",
            message = "Remove '${targetTrack.title}' from offline device storage?",
            onConfirm = {
                viewModel.deleteDownload(targetTrack.id)
                pendingDeleteTrack = null
            },
            onDismiss = { pendingDeleteTrack = null }
        )
    }
}
