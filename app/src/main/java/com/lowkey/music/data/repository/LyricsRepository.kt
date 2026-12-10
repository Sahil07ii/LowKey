package com.lowkey.music.data.repository

import com.lowkey.music.data.local.prefs.UserPreferencesRepository
import com.lowkey.music.data.remote.lyrics.LrcLibApi
import com.lowkey.music.data.remote.youtube.InnerTubeClient
import com.lowkey.music.domain.model.LyricLine
import com.lowkey.music.domain.model.SyncedLyrics
import com.lowkey.music.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LyricsRepository @Inject constructor(
    private val lrcLibApi: LrcLibApi,
    private val innerTubeClient: InnerTubeClient,
    private val preferencesRepository: UserPreferencesRepository
) {
    private val cache = ConcurrentHashMap<String, SyncedLyrics>()

    suspend fun getLyricsForTrack(track: Track): SyncedLyrics? = withContext(Dispatchers.IO) {
        cache[track.id]?.let { return@withContext it }

        val cleanTitle = cleanQuerySegment(track.title)
        val cleanArtist = cleanQuerySegment(track.artist.substringBefore(",").substringBefore("&"))
        val durationSec = (track.durationMs / 1000L).toInt().takeIf { it > 0 }

        val exact = runCatching {
            lrcLibApi.getLyrics(
                trackName = cleanTitle,
                artistName = cleanArtist,
                albumName = track.album?.let(::cleanQuerySegment),
                durationSeconds = durationSec
            )
        }.getOrNull()

        val resolved = exact?.takeIf { !it.syncedLyrics.isNullOrBlank() || !it.plainLyrics.isNullOrBlank() }
            ?: runCatching {
                val results = lrcLibApi.searchLyrics(cleanTitle, cleanArtist)
                results.firstOrNull { !it.syncedLyrics.isNullOrBlank() } ?: results.firstOrNull()
            }.getOrNull()

        if (resolved != null && (!resolved.syncedLyrics.isNullOrBlank() || !resolved.plainLyrics.isNullOrBlank())) {
            val parsedLines = parseLrc(resolved.syncedLyrics.orEmpty())
            val synced = SyncedLyrics(
                lines = parsedLines,
                plainLyrics = resolved.plainLyrics,
                source = "LRCLIB"
            )
            cache[track.id] = synced
            return@withContext synced
        }

        // Fallback to YouTube Music native lyrics tab
        val cookie = preferencesRepository.ytMusicAccount.first().cookieHeader
        val ytLyrics = runCatching { innerTubeClient.fetchYtMusicLyrics(track.id, cookie) }.getOrNull()
        if (!ytLyrics.isNullOrBlank()) {
            val fallback = SyncedLyrics(
                lines = emptyList(),
                plainLyrics = ytLyrics,
                source = "YouTube Music"
            )
            cache[track.id] = fallback
            return@withContext fallback
        }

        null
    }

    private fun parseLrc(rawLrc: String): List<LyricLine> {
        if (rawLrc.isBlank()) return emptyList()
        val lines = mutableListOf<LyricLine>()
        val regex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")

        rawLrc.lineSequence().forEach { line ->
            val matches = regex.findAll(line).toList()
            if (matches.isEmpty()) return@forEach
            val text = line.replace(regex, "").trim()
            matches.forEach { match ->
                val min = match.groupValues[1].toLongOrNull() ?: 0L
                val sec = match.groupValues[2].toLongOrNull() ?: 0L
                val fracRaw = match.groupValues.getOrNull(3).orEmpty()
                val millis = when (fracRaw.length) {
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    3 -> fracRaw.toLongOrNull() ?: 0L
                    else -> 0L
                }
                val timestamp = (min * 60_000L) + (sec * 1_000L) + millis
                lines += LyricLine(
                    timestampMs = timestamp,
                    text = if (text.isBlank()) "•••" else text,
                    isInstrumental = text.isBlank()
                )
            }
        }
        return lines.sortedBy { it.timestampMs }
    }

    private fun cleanQuerySegment(raw: String): String = raw
        .replace(Regex("""\(feat\..*?\)""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\[.*?]"""), "")
        .replace(Regex("""\((Official\s*(Music\s*)?Video|Audio|Lyric\s*Video).*?\)""", RegexOption.IGNORE_CASE), "")
        .trim()
}
