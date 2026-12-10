package com.lowkey.music.ui.screens.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lowkey.music.data.local.db.ListenEventEntity
import com.lowkey.music.data.local.db.LowKeyDao
import com.lowkey.music.domain.model.StatsFilter
import com.lowkey.music.domain.model.Track
import com.lowkey.music.player.PlayerController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class StatsRankItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val artworkUrl: String?,
    val playCount: Int,
    val minutesListened: Int,
    val sampleTrack: Track? = null
)

data class StatsUiState(
    val activeFilter: StatsFilter = StatsFilter.MOST_PLAYED,
    val totalMinutes: Int = 0,
    val totalTracksListened: Int = 0,
    val uniqueArtists: Int = 0,
    val uniqueAlbums: Int = 0,
    val rankedItems: List<StatsRankItem> = emptyList()
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    lowKeyDao: LowKeyDao,
    private val playerController: PlayerController
) : ViewModel() {

    private val _filter = MutableStateFlow(StatsFilter.MOST_PLAYED)

    val uiState: StateFlow<StatsUiState> = combine(
        lowKeyDao.observeListenEvents(),
        _filter
    ) { events, filter ->
        computeStats(events, filter)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    fun selectFilter(filter: StatsFilter) {
        _filter.value = filter
    }

    fun playTrack(track: Track) {
        playerController.playTrack(track, listOf(track))
    }

    private fun computeStats(events: List<ListenEventEntity>, filter: StatsFilter): StatsUiState {
        val now = System.currentTimeMillis()
        val windowEvents = when (filter) {
            StatsFilter.LAST_7_DAYS -> events.filter { now - it.timestampMs <= 7L * 24 * 60 * 60 * 1000L }
            StatsFilter.LAST_30_DAYS -> events.filter { now - it.timestampMs <= 30L * 24 * 60 * 60 * 1000L }
            else -> events
        }

        val totalMs = windowEvents.sumOf { it.listenedDurationMs }
        val totalMinutes = (totalMs / 60_000L).toInt()
        val uniqueArtists = windowEvents.map { it.artist }.filter { it.isNotBlank() }.distinct().size
        val uniqueAlbums = windowEvents.mapNotNull { it.album }.filter { it.isNotBlank() }.distinct().size

        val ranked = when (filter) {
            StatsFilter.TOP_ARTISTS -> {
                windowEvents.groupBy { it.artist }.map { (artist, list) ->
                    val mins = (list.sumOf { it.listenedDurationMs } / 60_000L).toInt().coerceAtLeast(1)
                    val first = list.first()
                    StatsRankItem(
                        id = artist,
                        title = artist,
                        subtitle = "${list.size} plays • $mins min",
                        artworkUrl = list.firstNotNullOfOrNull { it.artworkUrl },
                        playCount = list.size,
                        minutesListened = mins,
                        sampleTrack = first.toTrack()
                    )
                }.sortedByDescending { it.minutesListened }
            }

            StatsFilter.TOP_ALBUMS -> {
                windowEvents
                    .filter { !it.album.isNullOrBlank() }
                    .groupBy { it.album!! }
                    .map { (album, list) ->
                        val mins = (list.sumOf { it.listenedDurationMs } / 60_000L).toInt().coerceAtLeast(1)
                        val first = list.first()
                        StatsRankItem(
                            id = album,
                            title = album,
                            subtitle = "${first.artist} • ${list.size} plays • $mins min",
                            artworkUrl = list.firstNotNullOfOrNull { it.artworkUrl },
                            playCount = list.size,
                            minutesListened = mins,
                            sampleTrack = first.toTrack()
                        )
                    }.sortedByDescending { it.minutesListened }
            }

            else -> {
                windowEvents.groupBy { it.trackId }.map { (trackId, list) ->
                    val mins = (list.sumOf { it.listenedDurationMs } / 60_000L).toInt().coerceAtLeast(1)
                    val first = list.first()
                    StatsRankItem(
                        id = trackId,
                        title = first.title,
                        subtitle = "${first.artist} • ${list.size} plays • $mins min",
                        artworkUrl = first.artworkUrl,
                        playCount = list.size,
                        minutesListened = mins,
                        sampleTrack = first.toTrack()
                    )
                }.sortedByDescending { it.playCount }
            }
        }

        return StatsUiState(
            activeFilter = filter,
            totalMinutes = totalMinutes,
            totalTracksListened = windowEvents.size,
            uniqueArtists = uniqueArtists,
            uniqueAlbums = uniqueAlbums,
            rankedItems = ranked
        )
    }

    private fun ListenEventEntity.toTrack() = Track(
        id = trackId,
        title = title,
        artist = artist,
        album = album,
        artworkUrl = artworkUrl
    )
}
