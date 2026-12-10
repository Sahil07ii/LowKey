package com.lowkey.music.ui.screens.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lowkey.music.data.local.prefs.UserPreferencesRepository
import com.lowkey.music.data.repository.AiPlaylistGenerator
import com.lowkey.music.domain.model.PlaylistSummary
import com.lowkey.music.domain.model.Track
import com.lowkey.music.player.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AiPlaylistUiState(
    val prompt: String = "",
    val targetCount: Int = 15,
    val blendPersonalTaste: Boolean = true,
    val isGenerating: Boolean = false,
    val statusStage: String = "",
    val generatedTitle: String = "",
    val generatedSubtitle: String = "",
    val generatedTracks: List<Track> = emptyList(),
    val usedGemini: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class AiPlaylistViewModel @Inject constructor(
    private val aiPlaylistGenerator: AiPlaylistGenerator,
    private val preferencesRepository: UserPreferencesRepository,
    private val playerController: PlayerController
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiPlaylistUiState())
    val uiState: StateFlow<AiPlaylistUiState> = _uiState.asStateFlow()

    val savedGeminiKey: StateFlow<String?> = preferencesRepository.geminiApiKey
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onPromptChanged(prompt: String) {
        _uiState.update { it.copy(prompt = prompt, errorMessage = null) }
    }

    fun onTargetCountChanged(count: Int) {
        _uiState.update { it.copy(targetCount = count) }
    }

    fun onBlendTasteChanged(blend: Boolean) {
        _uiState.update { it.copy(blendPersonalTaste = blend) }
    }

    fun onGeneratedTitleChanged(title: String) {
        _uiState.update { it.copy(generatedTitle = title) }
    }

    fun saveGeminiKey(key: String) {
        viewModelScope.launch {
            preferencesRepository.setGeminiApiKey(key)
        }
    }

    fun generate() {
        val current = _uiState.value
        if (current.prompt.isBlank() || current.isGenerating) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isGenerating = true,
                    statusStage = "Preparing AI curator…",
                    errorMessage = null
                )
            }
            runCatching {
                aiPlaylistGenerator.generatePlaylist(
                    prompt = current.prompt,
                    targetCount = current.targetCount,
                    blendPersonalTaste = current.blendPersonalTaste,
                    onStageUpdate = { stage ->
                        _uiState.update { it.copy(statusStage = stage) }
                    }
                )
            }.onSuccess { generated ->
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        statusStage = "",
                        generatedTitle = generated.title,
                        generatedSubtitle = generated.subtitle,
                        generatedTracks = generated.tracks,
                        usedGemini = generated.usedGemini,
                        errorMessage = if (generated.tracks.isEmpty()) "No matching tracks found. Try another vibe or prompt." else null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        statusStage = "",
                        errorMessage = err.localizedMessage ?: "Failed to generate playlist"
                    )
                }
            }
        }
    }

    fun removeGeneratedTrack(trackId: String) {
        _uiState.update { state ->
            state.copy(generatedTracks = state.generatedTracks.filterNot { it.id == trackId })
        }
    }

    fun previewTrack(track: Track) {
        val tracks = _uiState.value.generatedTracks.ifEmpty { listOf(track) }
        playerController.playTrack(track, tracks)
    }

    fun playAllGenerated() {
        val tracks = _uiState.value.generatedTracks
        if (tracks.isNotEmpty()) {
            playerController.playQueue(tracks, 0)
        }
    }

    fun savePlaylistToLibrary(onSaved: (PlaylistSummary) -> Unit) {
        val state = _uiState.value
        if (state.generatedTracks.isEmpty()) return
        viewModelScope.launch {
            val saved = aiPlaylistGenerator.saveGeneratedPlaylist(
                title = state.generatedTitle,
                subtitle = state.generatedSubtitle,
                tracks = state.generatedTracks
            )
            onSaved(saved)
        }
    }

    fun resetResult() {
        _uiState.update {
            it.copy(
                generatedTracks = emptyList(),
                generatedTitle = "",
                generatedSubtitle = "",
                errorMessage = null
            )
        }
    }
}
