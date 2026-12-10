package com.lowkey.music.ui.screens.artist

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
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lowkey.music.domain.model.AlbumSummary
import com.lowkey.music.domain.model.ArtistTarget
import com.lowkey.music.domain.model.PlaylistSummary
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
fun ArtistProfileScreen(
    target: ArtistTarget,
    onBack: () -> Unit,
    onOpenAlbum: (PlaylistSummary) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    bottomContentPadding: Dp,
    viewModel: ArtistProfileViewModel = hiltViewModel()
) {
    LaunchedEffect(target.artistId, target.artistName) {
        viewModel.loadArtist(target)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val downloads by viewModel.downloadsState.collectAsStateWithLifecycle()
    val downloadedIds by viewModel.downloadedTrackIds.collectAsStateWithLifecycle()
    val palette = LocalDynamicPalette.current
    var pendingDeleteTrack by remember { mutableStateOf<Track?>(null) }

    val profile = uiState.profile

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "artist_top_bar") {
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

                Row(
                    modifier = Modifier
                        .liquidGlassPill(
                            isSelected = uiState.isFavorite,
                            accentColor = LowKeyColors.CrimsonGlow
                        )
                        .tactileClickable { viewModel.toggleFavorite() }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (uiState.isFavorite) "Remove favorite artist" else "Mark favorite artist",
                        tint = if (uiState.isFavorite) LowKeyColors.CrimsonGlow else LowKeyColors.InkPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (uiState.isFavorite) "Favorite Artist" else "Favorite",
                        style = MaterialTheme.typography.labelLarge,
                        color = LowKeyColors.InkPrimary
                    )
                }
            }
        }

        item(key = "artist_hero") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BespokeArtwork(
                    artworkUrl = profile?.artworkUrl ?: target.artworkUrl,
                    contentDescription = profile?.name ?: target.artistName,
                    cornerRadius = 90.dp,
                    glowColor = palette.primaryGlow,
                    hiRes = true,
                    modifier = Modifier.size(176.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = profile?.name ?: target.artistName,
                    style = MaterialTheme.typography.displayMedium,
                    color = LowKeyColors.InkPrimary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                val metaText = buildString {
                    profile?.subscribers?.takeIf { it.isNotBlank() }?.let { append(it) }
                    val songCount = profile?.songs?.size ?: 0
                    if (songCount > 0) {
                        if (isNotEmpty()) append(" • ")
                        append("$songCount songs")
                    }
                }
                if (metaText.isNotBlank()) {
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LowKeyColors.InkSecondary,
                        textAlign = TextAlign.Center
                    )
                }

                if (!profile?.description.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = profile?.description.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = LowKeyColors.InkTertiary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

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
                        Text("Play All", style = MaterialTheme.typography.titleSmall, color = LowKeyColors.InkPrimary)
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
            item(key = "artist_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = palette.tertiaryAccent, strokeWidth = 2.5.dp)
                }
            }
        } else {
            val songs = profile?.songs.orEmpty()
            if (songs.isEmpty()) {
                item(key = "artist_empty") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .liquidGlass(shape = RoundedCornerShape(20.dp))
                            .padding(20.dp)
                    ) {
                        Text(
                            text = uiState.errorMessage ?: "No tracks found for this artist yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LowKeyColors.InkSecondary
                        )
                    }
                }
            } else {
                item(key = "artist_songs_heading") {
                    Text(
                        text = "Songs",
                        style = MaterialTheme.typography.headlineMedium,
                        color = LowKeyColors.InkPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                }

                items(songs, key = { it.id }) { track ->
                    val isDone = track.id in downloadedIds || track.isDownloaded
                    TrackRowItem(
                        track = track,
                        isCurrent = track.id == playback.currentTrack?.id,
                        isPlaying = playback.isPlaying,
                        onClick = { viewModel.playTrack(track) },
                        downloadProgress = downloads[track.id],
                        isDownloaded = isDone,
                        onDownloadClick = {
                            if (isDone) pendingDeleteTrack = track
                            else viewModel.downloadTrack(track)
                        },
                        onMoreClick = { onAddToPlaylist(track) },
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                }
            }

            val albums = profile?.albums.orEmpty()
            if (albums.isNotEmpty()) {
                item(key = "artist_albums") {
                    ArtistReleaseShelf(
                        title = "Albums",
                        releases = albums,
                        onOpenRelease = onOpenAlbum
                    )
                }
            }

            val singles = profile?.singles.orEmpty()
            if (singles.isNotEmpty()) {
                item(key = "artist_singles") {
                    ArtistReleaseShelf(
                        title = "Singles & EPs",
                        releases = singles,
                        onOpenRelease = onOpenAlbum
                    )
                }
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

@Composable
private fun ArtistReleaseShelf(
    title: String,
    releases: List<AlbumSummary>,
    onOpenRelease: (PlaylistSummary) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = LowKeyColors.InkPrimary,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(releases, key = { it.id }) { release ->
                Column(
                    modifier = Modifier
                        .width(150.dp)
                        .liquidGlass(shape = RoundedCornerShape(20.dp))
                        .tactileClickable {
                            onOpenRelease(
                                PlaylistSummary(
                                    id = release.id,
                                    title = release.title,
                                    subtitle = release.year ?: release.artist,
                                    artworkUrl = release.artworkUrl,
                                    isUserOwned = false
                                )
                            )
                        }
                        .padding(10.dp)
                ) {
                    BespokeArtwork(
                        artworkUrl = release.artworkUrl,
                        contentDescription = release.title,
                        cornerRadius = 14.dp,
                        modifier = Modifier.size(130.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = release.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = LowKeyColors.InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    release.year?.let {
                        Text(
                            text = it,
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
}
