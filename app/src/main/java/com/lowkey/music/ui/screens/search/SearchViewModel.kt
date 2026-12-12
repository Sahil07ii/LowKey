package com.lowkey.music.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lowkey.music.data.local.db.LowKeyDao
import com.lowkey.music.data.local.db.SearchHistoryEntity
import com.lowkey.music.data.remote.recognition.RecognizedSongResult
import com.lowkey.music.data.remote.recognition.SongRecognitionRepository
import com.lowkey.music.data.remote.recognition.SongRecognitionState
import com.lowkey.music.data.repository.TrackDownloadManager
import com.lowkey.music.data.repository.YouTubeMusicRepository
import com.lowkey.music.domain.model.BrowseGenreCategory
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
    val results: SearchResults = SearchResults(),
    val selectedGenre: BrowseGenreCategory? = null,
    val isGenreLoading: Boolean = false,
    val genreResults: SearchResults = SearchResults(),
    val genreArtworks: Map<String, String> = emptyMap()
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val repository: YouTubeMusicRepository,
    private val playerController: PlayerController,
    private val downloadManager: TrackDownloadManager,
    private val lowKeyDao: LowKeyDao,
    private val songRecognitionRepository: SongRecognitionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    val playbackState: StateFlow<PlaybackState> = playerController.state
    val downloadsState: StateFlow<Map<String, DownloadProgress>> = downloadManager.downloads
    val downloadedTrackIds: StateFlow<Set<String>> = downloadManager.downloadedTrackIds
    val recentSearches: StateFlow<List<String>> = lowKeyDao.observeSearchHistory()
        .map { list -> list.map { it.query } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _recognitionState = MutableStateFlow<SongRecognitionState>(SongRecognitionState.Idle)
    val recognitionState: StateFlow<SongRecognitionState> = _recognitionState.asStateFlow()

    private var liveSearchJob: Job? = null
    private var genreFetchJob: Job? = null
    private var recognitionJob: Job? = null
    private val genreCache = mutableMapOf<String, SearchResults>()

    fun startSongRecognition() {
        recognitionJob?.cancel()
        if (playerController.state.value.isPlaying) {
            playerController.setPlayWhenReady(false)
        }
        _recognitionState.value = SongRecognitionState.Listening(11, 0f, "Listening to music…")
        recognitionJob = viewModelScope.launch {
            val resultState = songRecognitionRepository.listenAndRecognize { update ->
                _recognitionState.value = update
            }
            _recognitionState.value = resultState
        }
    }

    fun cancelSongRecognition() {
        recognitionJob?.cancel()
        recognitionJob = null
        _recognitionState.value = SongRecognitionState.Idle
    }

    fun playRecognizedSong(result: RecognizedSongResult) {
        val track = result.matchedTrack
        if (track != null) {
            playerController.playSingleTrackWithRadio(track)
        }
        submitSearch("${result.title} ${result.artist}".trim(), saveHistory = true)
        _recognitionState.value = SongRecognitionState.Idle
    }

    fun searchRecognizedSong(result: RecognizedSongResult) {
        submitSearch("${result.title} ${result.artist}".trim(), saveHistory = true)
        _recognitionState.value = SongRecognitionState.Idle
    }

    fun openGenre(category: BrowseGenreCategory) {
        // Strictly DO NOT record genre taps in search history or modify search query
        val cached = genreCache[category.id]
        if (cached != null && cached.tracks.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    selectedGenre = category,
                    isGenreLoading = false,
                    genreResults = cached
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                selectedGenre = category,
                isGenreLoading = true,
                genreResults = SearchResults(query = category.title)
            )
        }
        genreFetchJob?.cancel()
        genreFetchJob = viewModelScope.launch {
            val res = runCatching { repository.getBrowseGenreFeed(category) }
                .getOrDefault(SearchResults(query = category.title))
            if (res.tracks.isNotEmpty()) {
                genreCache[category.id] = res
            }
            val artwork = res.playlists.firstOrNull()?.artworkUrl ?: res.tracks.firstOrNull()?.artworkUrl
            _uiState.update { prev ->
                val updatedArt = if (!artwork.isNullOrBlank()) {
                    prev.genreArtworks + (category.id to artwork)
                } else {
                    prev.genreArtworks
                }
                prev.copy(
                    isGenreLoading = false,
                    genreResults = res,
                    genreArtworks = updatedArt
                )
            }
        }
    }

    fun closeGenre() {
        genreFetchJob?.cancel()
        _uiState.update { it.copy(selectedGenre = null, isGenreLoading = false) }
    }

    fun playGenreTrack(track: Track) {
        playerController.playSingleTrackWithRadio(track)
    }

    fun playAllGenre(shuffled: Boolean = false) {
        val tracks = _uiState.value.genreResults.tracks
        if (tracks.isEmpty()) return
        val q = if (shuffled) tracks.shuffled() else tracks
        playerController.playQueue(q, 0)
    }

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
        playerController.playSingleTrackWithRadio(track)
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
