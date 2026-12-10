package com.lowkey.music.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lowkey.music.data.local.db.LowKeyDao
import com.lowkey.music.data.local.db.SearchHistoryEntity
import com.lowkey.music.data.repository.TrackDownloadManager
import com.lowkey.music.data.repository.YouTubeMusicRepository
import com.lowkey.music.domain.model.DownloadProgress
import com.lowkey.music.domain.model.SearchFilter
import com.lowkey.music.domain.model.SearchResults
import com.lowkey.music.domain.model.Track
import com.lowkey.music.player.PlaybackState
import com.lowkey.music.player.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val activeFilter: SearchFilter = SearchFilter.ALL,
    val suggestions: List<String> = emptyList(),
    val isSearching: Boolean = false,
    val results: SearchResults = SearchResults()
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: YouTubeMusicRepository,
    private val playerController: PlayerController,
    private val downloadManager: TrackDownloadManager,
    private val lowKeyDao: LowKeyDao
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    val playbackState: StateFlow<PlaybackState> = playerController.state
    val downloadsState: StateFlow<Map<String, DownloadProgress>> = downloadManager.downloads
    val downloadedTrackIds: StateFlow<Set<String>> = downloadManager.downloadedTrackIds
    val recentSearches: StateFlow<List<String>> = lowKeyDao.observeSearchHistory()
        .map { list -> list.map { it.query } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var liveSearchJob: Job? = null

    fun onQueryChanged(newQuery: String) {
        _uiState.update { it.copy(query = newQuery) }
        liveSearchJob?.cancel()

        val trimmed = newQuery.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(suggestions = emptyList(), isSearching = false, results = SearchResults()) }
            return
        }

        // Instant Live Search (search-as-you-type autocomplete + rich entity previews)
        liveSearchJob = viewModelScope.launch {
            delay(280L)
            _uiState.update { it.copy(isSearching = _uiState.value.results.tracks.isEmpty()) }
            val sugDeferred = async { runCatching { repository.getSearchSuggestions(trimmed) }.getOrDefault(emptyList()) }
            val resDeferred = async {
                runCatching { repository.search(trimmed, _uiState.value.activeFilter) }
                    .getOrDefault(SearchResults(query = trimmed))
            }
            val suggestions = sugDeferred.await()
            val results = resDeferred.await()
            _uiState.update {
                it.copy(
                    suggestions = suggestions,
                    isSearching = false,
                    results = results
                )
            }
        }
    }

    fun onSelectFilter(filter: SearchFilter) {
        _uiState.update { it.copy(activeFilter = filter) }
        val q = _uiState.value.query.trim()
        if (q.isNotBlank()) {
            submitSearch(q, saveHistory = false)
        }
    }

    fun submitSearch(queryOverride: String? = null, saveHistory: Boolean = true) {
        val q = (queryOverride ?: _uiState.value.query).trim()
        if (q.isBlank()) return
        _uiState.update { it.copy(query = q, isSearching = true) }

        if (saveHistory) {
            recordSearchHistory(q)
        }

        liveSearchJob?.cancel()
        liveSearchJob = viewModelScope.launch {
            val sugDeferred = async { runCatching { repository.getSearchSuggestions(q) }.getOrDefault(emptyList()) }
            val resDeferred = async {
                runCatching { repository.search(q, _uiState.value.activeFilter) }
                    .getOrDefault(SearchResults(query = q))
            }
            val suggestions = sugDeferred.await()
            val res = resDeferred.await()
            _uiState.update { it.copy(isSearching = false, suggestions = suggestions, results = res) }
        }
    }

    fun playTrack(track: Track) {
        val q = _uiState.value.query.trim()
        if (q.isNotBlank()) recordSearchHistory(q)
        val queue = _uiState.value.results.tracks.ifEmpty { listOf(track) }
        playerController.playTrack(track, queue)
    }

    fun downloadTrack(track: Track) {
        downloadManager.startDownload(track)
    }

    fun deleteDownload(trackId: String) {
        downloadManager.deleteDownloadAsync(trackId)
    }

    fun deleteRecentSearch(query: String) {
        viewModelScope.launch {
            lowKeyDao.deleteSearchQuery(query)
        }
    }

    fun clearAllRecentSearches() {
        viewModelScope.launch {
            lowKeyDao.clearSearchHistory()
        }
    }

    private fun recordSearchHistory(query: String) {
        viewModelScope.launch {
            lowKeyDao.upsertSearchHistory(SearchHistoryEntity(query = query, timestampMs = System.currentTimeMillis()))
        }
    }
}
