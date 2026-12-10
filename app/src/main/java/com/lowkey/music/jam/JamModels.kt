package com.lowkey.music.jam

import com.lowkey.music.domain.model.Track
import kotlinx.serialization.Serializable

enum class JamRole {
    NONE,
    HOST,
    GUEST
}

@Serializable
data class JamParticipant(
    val id: String,
    val name: String,
    val isHost: Boolean = false,
    val joinedAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class JamReaction(
    val id: String,
    val senderName: String,
    val emoji: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Serializable
data class JamSyncState(
    val roomId: String,
    val roomName: String,
    val jamCode: String,
    val hostName: String,
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val serverTimestampMs: Long = System.currentTimeMillis(),
    val allowGuestControls: Boolean = true,
    val participants: List<JamParticipant> = emptyList(),
    val recentReactions: List<JamReaction> = emptyList()
)

@Serializable
data class JamClientAction(
    val type: String,
    val participantId: String = "",
    val participantName: String = "",
    val track: Track? = null,
    val positionMs: Long = 0L,
    val emoji: String = ""
) {
    companion object {
        const val JOIN = "JOIN"
        const val ADD_TO_QUEUE = "ADD_TO_QUEUE"
        const val PLAY_TRACK = "PLAY_TRACK"
        const val TOGGLE_PLAY_PAUSE = "TOGGLE_PLAY_PAUSE"
        const val SEEK = "SEEK"
        const val SKIP_NEXT = "SKIP_NEXT"
        const val SKIP_PREVIOUS = "SKIP_PREVIOUS"
        const val REACTION = "REACTION"
        const val LEAVE = "LEAVE"
    }
}

@Serializable
data class JamInfoResponse(
    val roomId: String,
    val roomName: String,
    val jamCode: String,
    val hostName: String,
    val hostAddress: String = "",
    val port: Int = 8765,
    val participantCount: Int
)

data class DiscoveredJam(
    val serviceName: String,
    val roomName: String,
    val hostName: String,
    val jamCode: String,
    val hostAddress: String,
    val port: Int
)

data class JamUiState(
    val role: JamRole = JamRole.NONE,
    val isConnecting: Boolean = false,
    val roomId: String = "",
    val roomName: String = "",
    val jamCode: String = "",
    val hostAddress: String = "",
    val port: Int = 0,
    val hostName: String = "",
    val myParticipantId: String = "",
    val myDisplayName: String = "",
    val participants: List<JamParticipant> = emptyList(),
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val allowGuestControls: Boolean = true,
    val recentReactions: List<JamReaction> = emptyList(),
    val discoveredJams: List<DiscoveredJam> = emptyList(),
    val isScanning: Boolean = false,
    val errorMessage: String? = null,
    val statusBanner: String? = null
)
