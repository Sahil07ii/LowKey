package com.lowkey.music.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val artistId: String? = null,
    val album: String? = null,
    val albumId: String? = null,
    val durationMs: Long = 0L,
    val artworkUrl: String? = null,
    val isExplicit: Boolean = false,
    val isVideo: Boolean = false,
    val isLiked: Boolean = false,
    val isDownloaded: Boolean = false,
    val localFilePath: String? = null,
    val audioQualityBadge: String = "OPUS 251"
)

data class EditorialSection(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val items: List<Track> = emptyList(),
    val playlists: List<PlaylistSummary> = emptyList()
)

data class PlaylistSummary(
    val id: String,
    val title: String,
    val subtitle: String,
    val artworkUrl: String? = null,
    val trackCount: Int = 0,
    val isUserOwned: Boolean = false
)

data class AlbumSummary(
    val id: String,
    val title: String,
    val artist: String,
    val year: String? = null,
    val artworkUrl: String? = null
)

data class ArtistSummary(
    val id: String,
    val name: String,
    val subscribers: String? = null,
    val artworkUrl: String? = null
)

data class ArtistTarget(
    val artistId: String? = null,
    val artistName: String,
    val artworkUrl: String? = null
)

data class ArtistProfile(
    val id: String,
    val name: String,
    val artworkUrl: String? = null,
    val subscribers: String? = null,
    val description: String? = null,
    val songs: List<Track> = emptyList(),
    val albums: List<AlbumSummary> = emptyList(),
    val singles: List<AlbumSummary> = emptyList(),
    val isFavorite: Boolean = false
)

data class FavoriteArtist(
    val id: String,
    val name: String,
    val artistId: String? = null,
    val artworkUrl: String? = null,
    val subscribers: String? = null,
    val addedAt: Long = System.currentTimeMillis()
)

enum class SearchFilter(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    VIDEOS("Videos"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    PLAYLISTS("Playlists")
}

data class SearchResults(
    val query: String = "",
    val tracks: List<Track> = emptyList(),
    val albums: List<AlbumSummary> = emptyList(),
    val artists: List<ArtistSummary> = emptyList(),
    val playlists: List<PlaylistSummary> = emptyList()
)

data class LyricLine(
    val timestampMs: Long,
    val text: String,
    val isInstrumental: Boolean = false
)

data class SyncedLyrics(
    val lines: List<LyricLine> = emptyList(),
    val plainLyrics: String? = null,
    val source: String = "LRCLIB"
) {
    val isSynced: Boolean get() = lines.isNotEmpty()
}

enum class AudioQualityTier(
    val label: String,
    val description: String,
    val targetBitrateKbps: Int
) {
    LOW("Data Saver", "Opus ~64 kbps • Minimal data usage", 64),
    HIGH("High", "Opus 251 (~160 kbps) • Balanced clarity", 160),
    STUDIO_256("Studio", "AAC 256 kbps • Studio master", 256),
    MAXIMUM("Ultra 326 kbps", "Max up to 326 kbps • Opus / AAC / Lossless", 326)
}

enum class DolbyAtmosMode(
    val label: String,
    val description: String
) {
    MUSIC("Music", "Rich stereo width & punchy clarity"),
    STAGE_3D("3D Stage", "Wide binaural concert expansion"),
    NIGHT("Midnight", "Controlled dynamics & warm vocal focus")
}

enum class DownloadStatus {
    IDLE,
    DOWNLOADING,
    COMPLETED,
    FAILED
}

data class DownloadProgress(
    val trackId: String,
    val progress: Float = 0f,
    val status: DownloadStatus = DownloadStatus.IDLE
)

enum class EqualizerPreset(
    val label: String,
    val bandsDb: List<Float>
) {
    FLAT("Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    BASS_BOOST("Bass Boost", listOf(6.5f, 5.5f, 4.0f, 2.0f, 0.5f, 0f, 0.5f, 1.0f, 1.5f, 1.5f)),
    VOCAL("Vocal", listOf(-2.0f, -1.5f, 0f, 2.5f, 4.0f, 4.5f, 3.5f, 2.0f, 0.5f, -0.5f)),
    ROCK("Rock", listOf(4.5f, 3.0f, 1.5f, -0.5f, -1.5f, 0.5f, 2.5f, 3.5f, 4.5f, 4.0f)),
    ELECTRONIC("Electronic", listOf(5.5f, 4.5f, 2.0f, 0f, -1.5f, 1.0f, 2.5f, 4.0f, 5.0f, 4.5f)),
    CUSTOM("Custom", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f));

    companion object {
        val BAND_FREQUENCIES_HZ = listOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
        val BAND_LABELS = listOf("31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")
    }
}

data class EqState(
    val equalizerEnabled: Boolean = true,
    val preset: EqualizerPreset = EqualizerPreset.FLAT,
    val bandsDb: List<Float> = EqualizerPreset.FLAT.bandsDb,
    val bassBoostEnabled: Boolean = false,
    val bassBoostStrength: Float = 0.35f,
    val dolbyAtmosEnabled: Boolean = false,
    val atmosMode: DolbyAtmosMode = DolbyAtmosMode.MUSIC
)

data class AudioStreamFormatInfo(
    val badgeLabel: String = "OPUS 251",
    val detailReadout: String = "160 kbps • 48kHz",
    val isHiRes: Boolean = false,
    val isEnhanced: Boolean = true,
    val codec: String = "Opus",
    val sampleRateHz: Int = 48_000,
    val bitrateKbps: Int = 160,
    val qualityTier: AudioQualityTier = AudioQualityTier.MAXIMUM,
    val isOffline: Boolean = false
)

enum class MoodCategory(
    val id: String,
    val title: String,
    val searchQuery: String,
    val subtitle: String,
    val accentHex: Long
) {
    PODCASTS("podcasts", "Podcasts", "hindi indian podcast show episodes", "Indian shows & talks", 0xFF7B61FF),
    FEEL_GOOD("feel_good", "Feel Good", "feel good hindi bollywood upbeat songs", "Bright Desi vibes", 0xFFFF9F43),
    WORKOUT("workout", "Workout", "punjabi bollywood workout gym energetic songs", "Desi gym adrenaline", 0xFFFF4757),
    ENERGIZE("energize", "Energize", "high energy punjabi bollywood dance hits", "Instant momentum", 0xFF2ED573),
    RELAX("relax", "Relax", "relaxing hindi acoustic lofi bollywood songs", "Unwind & breathe", 0xFF5CE1D3),
    ROMANCE("romance", "Romance", "romantic hindi bollywood love songs arijit", "Warm Hindi soul", 0xFFFF6B81),
    COMMUTE("commute", "Commute", "hindi road trip drive chill bollywood songs", "Smooth drive soundtrack", 0xFF54A0FF),
    PARTY("party", "Party", "bollywood punjabi party dj dance hits", "Desi dancefloor energy", 0xFFFF6348),
    SAD("sad", "Sad", "sad emotional hindi bollywood songs", "Midnight Hindi feels", 0xFF70A1FF),
    FOCUS("focus", "Focus", "indian classical flute instrumental lofi study", "Zero-distraction flow", 0xFFECCC68),
    SLEEP("sleep", "Sleep", "peaceful hindi bansuri flute sleep relaxing music", "Restorative calm", 0xFF5352ED)
}

enum class GenreCategory(
    val id: String,
    val title: String,
    val searchQuery: String
) {
    CLASSICS("classics", "Old Classics", "classic retro oldies timeless hits"),
    POP("pop", "Pop", "pop chart hits"),
    HIPHOP("hiphop", "Hip-Hop & Rap", "hip hop rap essentials"),
    INDIE("indie", "Indie & Alt", "indie alternative rock"),
    RNB("rnb", "R&B & Soul", "r&b soul smooth"),
    ROCK("rock", "Rock", "classic modern rock anthems"),
    ELECTRONIC("electronic", "Electronic", "electronic synthwave house"),
    LOFI("lofi", "Lo-Fi Beats", "lofi chill beats"),
    JAZZ("jazz", "Jazz", "modern smooth jazz"),
    CLASSICAL("classical", "Classical", "classical piano orchestra"),
    DESI("desi", "Desi & Bollywood", "bollywood retro classic hindi songs")
}

enum class StatsFilter(val label: String) {
    MOST_PLAYED("Most Played"),
    LAST_7_DAYS("Last 7 Days"),
    LAST_30_DAYS("Last 30 Days"),
    TOP_ARTISTS("Top Artists"),
    TOP_ALBUMS("Top Albums")
}

enum class ReelsCategory(
    val label: String,
    val queries: List<String>
) {
    ALL(
        "All Viral",
        listOf(
            "trending instagram reels songs 2026",
            "viral reels hindi punjabi songs",
            "instagram reels trending remix slowed reverb",
            "trending reels acoustic cover mix"
        )
    ),
    HITS(
        "Instagram Hits",
        listOf(
            "trending instagram reels songs 2026",
            "viral instagram music hits hindi english"
        )
    ),
    COVERS(
        "Cover Mixes",
        listOf(
            "trending reels unplugged cover mix",
            "viral acoustic cover mashup hindi"
        )
    ),
    REMIXES(
        "Remixes & Slowed",
        listOf(
            "trending reels dj remix mashup",
            "viral reels slowed reverb lofi remix"
        )
    ),
    DESI(
        "Desi & Punjabi",
        listOf(
            "trending reels punjabi hindi viral songs",
            "bollywood instagram reels trending hits"
        )
    )
}

data class StreamSource(
    val url: String,
    val mimeType: String,
    val bitrateKbps: Int,
    val sampleRateHz: Int,
    val codecLabel: String,
    val isHiRes: Boolean = false,
    val qualityTier: AudioQualityTier = AudioQualityTier.MAXIMUM
)

data class YtMusicAccount(
    val isConnected: Boolean = false,
    val displayName: String? = null,
    val email: String? = null,
    val handle: String? = null,
    val avatarUrl: String? = null,
    val cookieHeader: String? = null
)
