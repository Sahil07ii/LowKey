package com.lowkey.music.ui.screens.search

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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lowkey.music.domain.model.ArtistTarget
import com.lowkey.music.domain.model.PlaylistSummary
import com.lowkey.music.domain.model.SearchFilter
import com.lowkey.music.domain.model.Track
import com.lowkey.music.ui.components.BespokeArtwork
import com.lowkey.music.ui.components.DeleteDownloadDialog
import com.lowkey.music.ui.components.TrackRowItem
import com.lowkey.music.ui.theme.LocalDynamicPalette
import com.lowkey.music.ui.theme.LowKeyColors
import com.lowkey.music.ui.theme.LowKeyTextStyles
import com.lowkey.music.ui.theme.liquidGlass
import com.lowkey.music.ui.theme.liquidGlassPill
import com.lowkey.music.ui.theme.tactileClickable

@Composable
fun SearchScreen(
    onOpenPlaylist: (PlaylistSummary) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onOpenArtist: (ArtistTarget) -> Unit,
    bottomContentPadding: Dp,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val downloads by viewModel.downloadsState.collectAsStateWithLifecycle()
    val downloadedIds by viewModel.downloadedTrackIds.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()
    val palette = LocalDynamicPalette.current
    val keyboard = LocalSoftwareKeyboardController.current
    var pendingDeleteTrack by remember { mutableStateOf<Track?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 12.dp)
    ) {
        Text(
            text = "Search",
            style = MaterialTheme.typography.displayLarge,
            color = LowKeyColors.InkPrimary,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))

        // Floating Translucent Search Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(52.dp)
                .liquidGlass(
                    shape = RoundedCornerShape(18.dp),
                    tintAlpha = 0.48f,
                    shadowElevation = 14.dp
                )
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = palette.tertiaryAccent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (uiState.query.isEmpty()) {
                    Text(
                        text = "Songs, artists, podcasts, albums…",
                        style = MaterialTheme.typography.bodyLarge,
                        color = LowKeyColors.InkTertiary
                    )
                }
                BasicTextField(
                    value = uiState.query,
                    onValueChange = viewModel::onQueryChanged,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = LowKeyColors.InkPrimary),
                    cursorBrush = SolidColor(palette.tertiaryAccent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            keyboard?.hide()
                            viewModel.submitSearch()
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (uiState.query.isNotEmpty()) {
                IconButton(
                    onClick = { viewModel.onQueryChanged("") },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear query",
                        tint = LowKeyColors.InkSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Filter Pills
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SearchFilter.entries, key = { it.name }) { filter ->
                val selected = uiState.activeFilter == filter
                Box(
                    modifier = Modifier
                        .liquidGlassPill(isSelected = selected, accentColor = palette.tertiaryAccent)
                        .tactileClickable { viewModel.onSelectFilter(filter) }
                        .padding(horizontal = 15.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = filter.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) LowKeyColors.InkPrimary else LowKeyColors.InkSecondary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (uiState.query.isBlank()) {
            // Persistent Recent Searches until manually cleared
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (recentSearches.isEmpty()) {
                    item(key = "no_recent") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 8.dp)
                                .liquidGlass(shape = RoundedCornerShape(20.dp))
                                .padding(20.dp)
                        ) {
                            Text(
                                text = "Start typing to get instant song, artist, and album previews as you search.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = LowKeyColors.InkSecondary
                            )
                        }
                    }
                } else {
                    item(key = "recent_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Recent Searches",
                                style = MaterialTheme.typography.headlineMedium,
                                color = LowKeyColors.InkPrimary
                            )
                            Box(
                                modifier = Modifier
                                    .liquidGlassPill()
                                    .tactileClickable { viewModel.clearAllRecentSearches() }
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "Clear All",
                                    style = LowKeyTextStyles.TabularBadge,
                                    color = LowKeyColors.CrimsonGlow
                                )
                            }
                        }
                    }

                    items(recentSearches, key = { it }) { queryText ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .liquidGlass(shape = RoundedCornerShape(16.dp), shadowElevation = 4.dp)
                                .tactileClickable(pressedScale = 0.98f) {
                                    keyboard?.hide()
                                    viewModel.submitSearch(queryText)
                                }
                                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = LowKeyColors.InkTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = queryText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = LowKeyColors.InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.deleteRecentSearch(queryText) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove recent search",
                                    tint = LowKeyColors.InkTertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Live Autocomplete Query Pills
                if (uiState.suggestions.isNotEmpty()) {
                    item(key = "live_suggestions_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(uiState.suggestions, key = { it }) { suggestion ->
                                Row(
                                    modifier = Modifier
                                        .liquidGlassPill()
                                        .tactileClickable {
                                            keyboard?.hide()
                                            viewModel.submitSearch(suggestion)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = suggestion,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = LowKeyColors.InkPrimary
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.NorthWest,
                                        contentDescription = null,
                                        tint = LowKeyColors.InkTertiary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (uiState.isSearching && uiState.results.tracks.isEmpty()) {
                    item(key = "searching_spinner") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = palette.tertiaryAccent, strokeWidth = 2.5.dp)
                        }
                    }
                }

                // Instant Top Tracks / Live Preview Results (tap to play immediately while typing)
                if (uiState.results.tracks.isNotEmpty()) {
                    item(key = "songs_header") {
                        SectionHeading("Top Matches & Songs")
                    }
                    items(uiState.results.tracks, key = { it.id }) { track ->
                        val isDone = track.id in downloadedIds || track.isDownloaded
                        TrackRowItem(
                            track = track,
                            isCurrent = track.id == playback.currentTrack?.id,
                            isPlaying = playback.isPlaying,
                            onClick = {
                                keyboard?.hide()
                                viewModel.playTrack(track)
                            },
                            downloadProgress = downloads[track.id],
                            isDownloaded = isDone,
                            onDownloadClick = {
                                if (isDone) pendingDeleteTrack = track
                                else viewModel.downloadTrack(track)
                            },
                            onArtistClick = { t ->
                                keyboard?.hide()
                                onOpenArtist(ArtistTarget(t.artistId, t.artist, t.artworkUrl))
                            },
                            onMoreClick = { onAddToPlaylist(track) },
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }

                if (uiState.results.artists.isNotEmpty()) {
                    item(key = "artists_header") {
                        SectionHeading("Artists")
                    }
                    item(key = "artists_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(uiState.results.artists, key = { it.id }) { artist ->
                                Column(
                                    modifier = Modifier
                                        .width(114.dp)
                                        .liquidGlass(shape = RoundedCornerShape(20.dp))
                                        .tactileClickable {
                                            keyboard?.hide()
                                            onOpenArtist(ArtistTarget(artist.id, artist.name, artist.artworkUrl))
                                        }
                                        .padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    BespokeArtwork(
                                        artworkUrl = artist.artworkUrl,
                                        contentDescription = artist.name,
                                        cornerRadius = 48.dp,
                                        modifier = Modifier.size(86.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = artist.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = LowKeyColors.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                if (uiState.results.albums.isNotEmpty()) {
                    item(key = "albums_header") {
                        SectionHeading("Albums")
                    }
                    item(key = "albums_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(uiState.results.albums, key = { it.id }) { album ->
                                Column(
                                    modifier = Modifier
                                        .width(152.dp)
                                        .liquidGlass(shape = RoundedCornerShape(20.dp))
                                        .tactileClickable {
                                            onOpenPlaylist(
                                                PlaylistSummary(
                                                    id = album.id,
                                                    title = album.title,
                                                    subtitle = album.artist,
                                                    artworkUrl = album.artworkUrl,
                                                    isUserOwned = false
                                                )
                                            )
                                        }
                                        .padding(10.dp)
                                ) {
                                    BespokeArtwork(
                                        artworkUrl = album.artworkUrl,
                                        contentDescription = album.title,
                                        cornerRadius = 14.dp,
                                        modifier = Modifier.size(132.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = album.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = LowKeyColors.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = album.artist,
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

                if (uiState.results.playlists.isNotEmpty()) {
                    item(key = "playlists_header") {
                        SectionHeading("Playlists")
                    }
                    item(key = "playlists_row") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(uiState.results.playlists, key = { it.id }) { playlist ->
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
private fun SectionHeading(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineMedium,
        color = LowKeyColors.InkPrimary,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
    )
}
