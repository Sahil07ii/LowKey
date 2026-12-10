package com.lowkey.music.ui.screens.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lowkey.music.data.repository.TrackDownloadManager
import com.lowkey.music.data.repository.YouTubeMusicRepository
import com.lowkey.music.domain.model.DownloadProgress
import com.lowkey.music.domain.model.PlaylistSummary
import com.lowkey.music.domain.model.Track
import com.lowkey.music.player.PlaybackState
import com.lowkey.music.player.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlaylistDetailUiState(
    val playlist: PlaylistSummary? = null,
    val tracks: List<Track> = emptyList(),
    val isLoading: Boolean = true
)

@HiltViewModel
class PlaylistDetailViewModel @Inject constructor(
    private val repository: YouTubeMusicRepository,
    private val playerController: PlayerController,
    private val downloadManager: TrackDownloadManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlaylistDetailUiState())
    val uiState: StateFlow<PlaylistDetailUiState> = _uiState.asStateFlow()

    val playbackState: StateFlow<PlaybackState> = playerController.state
    val downloadsState: StateFlow<Map<String, DownloadProgress>> = downloadManager.downloads
    val downloadedTrackIds: StateFlow<Set<String>> = downloadManager.downloadedTrackIds

    fun loadPlaylist(playlist: PlaylistSummary) {
        _uiState.value = PlaylistDetailUiState(playlist = playlist, isLoading = true)
        viewModelScope.launch {
            if (playlist.id.startsWith("local_")) {
                repository.observePlaylistTracksFlow(playlist.id).collectLatest { tracks ->
                    _uiState.update { it.copy(tracks = tracks, isLoading = false) }
                }
            } else {
                val tracks = runCatching { repository.getPlaylistTracks(playlist.id) }.getOrDefault(emptyList())
                _uiState.update { it.copy(tracks = tracks, isLoading = false) }
            }
        }
    }

    fun playAll(shuffled: Boolean = false) {
        val tracks = _uiState.value.tracks
        if (tracks.isEmpty()) return
        val queue = if (shuffled) tracks.shuffled() else tracks
        playerController.playQueue(queue, 0)
    }

    fun playFromTrack(track: Track) {
        val tracks = _uiState.value.tracks.ifEmpty { listOf(track) }
        playerController.playTrack(track, tracks)
    }

    fun downloadTrack(track: Track) = downloadManager.startDownload(track)

    fun deleteDownload(trackId: String) = downloadManager.deleteDownloadAsync(trackId)

    fun removeFromLocalPlaylist(trackId: String) {
        val playlistId = _uiState.value.playlist?.id ?: return
        if (!playlistId.startsWith("local_")) return
        viewModelScope.launch {
            repository.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    fun deleteLocalPlaylist(onDeleted: () -> Unit) {
        val playlistId = _uiState.value.playlist?.id ?: return
        if (!playlistId.startsWith("local_")) return
        viewModelScope.launch {
            repository.deleteLocalPlaylist(playlistId)
            onDeleted()
        }
    }
}
