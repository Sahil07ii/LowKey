package com.lowkey.music.ui.screens.jam

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lowkey.music.data.repository.YouTubeMusicRepository
import com.lowkey.music.domain.model.SearchFilter
import com.lowkey.music.domain.model.Track
import com.lowkey.music.jam.DiscoveredJam
import com.lowkey.music.jam.JamManager
import com.lowkey.music.jam.JamUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class JamViewModel @Inject constructor(
    private val jamManager: JamManager,
    private val repository: YouTubeMusicRepository
) : ViewModel() {

    val jamState: StateFlow<JamUiState> = jamManager.uiState

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<Track>>(emptyList())
    val searchResults: StateFlow<List<Track>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private var searchJob: Job? = null

    fun startDiscovery() = jamManager.startDiscovery()
    fun stopDiscovery() = jamManager.stopDiscovery()

    fun startHostJam(roomName: String, hostName: String) {
        jamManager.startHostJam(roomName, hostName)
    }

    fun joinByCode(codeOrAddress: String, displayName: String) {
        jamManager.joinJamByCodeOrAddress(codeOrAddress, displayName)
    }

    fun joinDiscovered(jam: DiscoveredJam, displayName: String) {
        jamManager.joinJam(jam.hostAddress, jam.port, displayName)
    }

    fun setAllowGuestControls(allow: Boolean) = jamManager.setAllowGuestControls(allow)
    fun togglePlayPause() = jamManager.togglePlayPauseInJam()
    fun skipNext() = jamManager.skipNextInJam()
    fun playTrackInJam(track: Track) = jamManager.playTrackInJam(track)
    fun addTrackToJam(track: Track) = jamManager.addTrackToJam(track)
    fun sendReaction(emoji: String) = jamManager.sendReaction(emoji)
    fun leaveJam() = jamManager.leaveJam()

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _searchResults.value = emptyList()
            _isSearching.value = false
            return
        }
        searchJob = viewModelScope.launch {
            delay(320L)
            _isSearching.value = true
            val res = runCatching { repository.search(trimmed, SearchFilter.SONGS).tracks }.getOrDefault(emptyList())
            _searchResults.value = res.take(12)
            _isSearching.value = false
        }
    }
}
