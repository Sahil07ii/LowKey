package com.lowkey.music.data.remote.recognition

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.lowkey.music.data.repository.YouTubeMusicRepository
import com.lowkey.music.domain.model.SearchFilter
import com.lowkey.music.domain.model.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sqrt
import kotlin.random.Random

data class RecognizedSongResult(
    val title: String,
    val artist: String,
    val album: String? = null,
    val coverArtUrl: String? = null,
    val genre: String? = null,
    val youtubeVideoId: String? = null,
    val matchedTrack: Track? = null
)

sealed interface SongRecognitionState {
    data object Idle : SongRecognitionState
    data class Listening(
        val secondsRemaining: Int,
        val amplitude: Float,
        val status: String = "Listening to music…"
    ) : SongRecognitionState
    data class Matching(val status: String = "Identifying song…") : SongRecognitionState
    data class Found(val result: RecognizedSongResult) : SongRecognitionState
    data class Error(val message: String) : SongRecognitionState
}

@Singleton
class SongRecognitionRepository @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json,
    private val youTubeMusicRepository: YouTubeMusicRepository
) {
    private val userAgents = listOf(
        "Dalvik/2.1.0 (Linux; U; Android 13; Pixel 7 Build/TQ3A)",
        "Dalvik/2.1.0 (Linux; U; Android 14; Pixel 8 Build/UQ1A)",
        "Dalvik/2.1.0 (Linux; U; Android 15; SM-S928B Build/AP3A)"
    )

    @SuppressLint("MissingPermission")
    suspend fun listenAndRecognize(
        onStateUpdate: (SongRecognitionState) -> Unit
    ): SongRecognitionState = withContext(Dispatchers.IO) {
        val sampleRate = 16_000
        val channelConfig = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, encoding)
            .coerceAtLeast(4096)

        val audioRecord = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                channelConfig,
                encoding,
                minBuf * 2
            )
        }.getOrNull()

        if (audioRecord == null || audioRecord.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { audioRecord?.release() }
            return@withContext SongRecognitionState.Error("Microphone could not be initialized.")
        }

        val captured = ByteArrayOutputStream()
        val readBuf = ByteArray(minBuf)
        val totalDurationMs = 11_000L
        val earlyProbeMs = 5_500L
        var earlyMatched: RecognizedSongResult? = null
        var earlyProbeStarted = false

        try {
            audioRecord.startRecording()
            val startMs = System.currentTimeMillis()
            coroutineScope {
                var earlyJob: kotlinx.coroutines.Deferred<RecognizedSongResult?>? = null

                while (isActive) {
                    val elapsed = System.currentTimeMillis() - startMs
                    if (elapsed >= totalDurationMs) break

                    val read = audioRecord.read(readBuf, 0, readBuf.size)
                    if (read > 0) {
                        captured.write(readBuf, 0, read)
                        val amp = computeRmsAmplitude(readBuf, read)
                        val remainingSec = (((totalDurationMs - elapsed) / 1000L) + 1).toInt().coerceIn(1, 11)
                        val status = if (earlyProbeStarted) "Matching audio fingerprint…" else "Listening to music…"
                        onStateUpdate(SongRecognitionState.Listening(remainingSec, amp, status))
                    } else {
                        delay(20L)
                    }

                    if (!earlyProbeStarted && elapsed >= earlyProbeMs && captured.size() >= sampleRate * 2 * 4) {
                        earlyProbeStarted = true
                        val snapshot = captured.toByteArray()
                        earlyJob = async {
                            runCatching { identifyPcm(snapshot, elapsed) }.getOrNull()
                        }
                    }

                    if (earlyJob != null && earlyJob.isCompleted) {
                        val hit = runCatching { earlyJob.await() }.getOrNull()
                        if (hit != null) {
                            earlyMatched = hit
                            break
                        }
                    }
                }

                if (earlyMatched == null && earlyJob != null && !earlyJob.isCancelled) {
                    onStateUpdate(SongRecognitionState.Matching("Matching audio fingerprint…"))
                    earlyMatched = runCatching { earlyJob.await() }.getOrNull()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return@withContext SongRecognitionState.Error(
                e.localizedMessage ?: "Failed while recording audio."
            )
        } finally {
            runCatching { audioRecord.stop() }
            runCatching { audioRecord.release() }
        }

        val finalMatch = earlyMatched ?: run {
            val allBytes = captured.toByteArray()
            if (allBytes.size < sampleRate * 2 * 2) {
                return@withContext SongRecognitionState.Error("Not enough audio captured. Please try again.")
            }
            onStateUpdate(SongRecognitionState.Matching("Searching YouTube Music & Shazam…"))
            val sampleMs = (allBytes.size.toLong() * 1000L) / (sampleRate * 2L)
            runCatching { identifyPcm(allBytes, sampleMs) }
                .onFailure { err ->
                    return@withContext SongRecognitionState.Error(
                        err.localizedMessage ?: "No matching song found."
                    )
                }
                .getOrNull()
        }

        if (finalMatch == null) {
            return@withContext SongRecognitionState.Error(
                "Couldn't recognize this song. Hold your phone closer to the music and try again."
            )
        }

        onStateUpdate(SongRecognitionState.Matching("Finding exact track on YouTube Music…"))
        val ytTrack = resolveTrackOnYouTubeMusic(finalMatch)
        SongRecognitionState.Found(finalMatch.copy(matchedTrack = ytTrack))
    }

    private suspend fun resolveTrackOnYouTubeMusic(match: RecognizedSongResult): Track? {
        val searchQuery = "${match.title} ${match.artist}".trim()
        val ytSongs = runCatching {
            youTubeMusicRepository.search(searchQuery, SearchFilter.SONGS).tracks
        }.getOrDefault(emptyList()).ifEmpty {
            runCatching {
                youTubeMusicRepository.search(searchQuery, SearchFilter.ALL).tracks
            }.getOrDefault(emptyList())
        }

        val bestMatch = ytSongs.firstOrNull { t ->
            t.title.contains(match.title, ignoreCase = true) ||
                match.title.contains(t.title, ignoreCase = true)
        } ?: ytSongs.firstOrNull()

        if (bestMatch != null) return bestMatch

        val vid = match.youtubeVideoId?.takeIf { it.isNotBlank() } ?: return null
        return Track(
            id = vid,
            title = match.title,
            artist = match.artist.ifBlank { "YouTube Music" },
            album = match.album,
            artworkUrl = match.coverArtUrl
        )
    }

    private fun identifyPcm(pcmBytes: ByteArray, sampleDurationMs: Long): RecognizedSongResult? {
        val signature = ShazamSignatureGenerator.fromPcm16Le(pcmBytes)
        val timestampMs = System.currentTimeMillis()
        val locale = Locale.getDefault()
        val hl = locale.language.ifBlank { "en" }
        val gl = locale.country.ifBlank { "IN" }
        val timezoneId = TimeZone.getDefault().id.ifBlank { "UTC" }

        val payload = buildJsonObject {
            put("geolocation", buildJsonObject {
                put("altitude", Random.nextDouble(100.0, 500.0))
                put("latitude", Random.nextDouble(-90.0, 90.0))
                put("longitude", Random.nextDouble(-180.0, 180.0))
            })
            put("signature", buildJsonObject {
                put("samplems", sampleDurationMs.coerceAtLeast(3_000L))
                put("timestamp", timestampMs)
                put("uri", signature)
            })
            put("timestamp", timestampMs)
            put("timezone", timezoneId)
        }.toString()

        val url = "https://amp.shazam.com/discovery/v5/$hl/$gl/android/-/tag/" +
            "${UUID.randomUUID().toString().uppercase(Locale.US)}/${UUID.randomUUID()}" +
            "?sync=true&webv3=true&sampling=true&connected=&shazamapiversion=v3&sharehub=true&video=v3"

        val request = Request.Builder()
            .url(url)
            .post(payload.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .addHeader("User-Agent", userAgents.random())
            .addHeader("Content-Language", "${hl}_$gl")
            .addHeader("Accept", "application/json")
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                when (response.code) {
                    404 -> return null
                    429 -> throw IllegalStateException("Too many recognition requests. Please wait a moment.")
                    in 500..599 -> throw IllegalStateException("Recognition server busy. Please try again.")
                    else -> throw IllegalStateException("Recognition error (HTTP ${response.code}).")
                }
            }
            val body = response.body?.string() ?: return null
            return parseShazamResponse(body)
        }
    }

    private fun parseShazamResponse(responseText: String): RecognizedSongResult? {
        val root = json.parseToJsonElement(responseText).jsonObject
        val track = root["track"]?.jsonObject ?: return null
        val title = track["title"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        if (title.isBlank()) return null

        val artist = track["subtitle"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
        val sections = track["sections"]?.jsonArray.orEmpty().mapNotNull { it as? kotlinx.serialization.json.JsonObject }
        val metadata = sections
            .firstOrNull { it["type"]?.jsonPrimitive?.contentOrNull == "SONG" }
            ?.get("metadata")?.jsonArray.orEmpty()
            .mapNotNull { item ->
                val obj = item.jsonObject
                val k = obj["title"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val v = obj["text"]?.jsonPrimitive?.contentOrNull
                k to v
            }.toMap()

        val images = track["images"]?.jsonObject
        val coverArt = images?.get("coverarthq")?.jsonPrimitive?.contentOrNull
            ?: images?.get("coverart")?.jsonPrimitive?.contentOrNull

        val videoId = track["hub"]?.jsonObject
            ?.get("options")?.jsonArray.orEmpty()
            .firstOrNull {
                it.jsonObject["type"]?.jsonPrimitive?.contentOrNull?.contains("video", true) == true
            }?.jsonObject
            ?.get("actions")?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("uri")?.jsonPrimitive?.contentOrNull
            ?.let { extractVideoId(it) }

        return RecognizedSongResult(
            title = title,
            artist = artist,
            album = metadata["Album"],
            coverArtUrl = coverArt,
            genre = track["genres"]?.jsonObject?.get("primary")?.jsonPrimitive?.contentOrNull,
            youtubeVideoId = videoId
        )
    }

    private fun extractVideoId(uri: String): String? {
        val regex = Regex("""(?:v=|youtu\.be/|shorts/)([0-9A-Za-z_-]{11})""")
        return regex.find(uri)?.groupValues?.getOrNull(1)
    }

    private fun computeRmsAmplitude(buffer: ByteArray, length: Int): Float {
        if (length < 2) return 0f
        var sumSq = 0.0
        val samples = length / 2
        var i = 0
        while (i + 1 < length) {
            val s = ((buffer[i].toInt() and 0xff) or (buffer[i + 1].toInt() shl 8)).toShort().toDouble()
            sumSq += s * s
            i += 2
        }
        val rms = sqrt(sumSq / samples.coerceAtLeast(1))
        return (rms / 7500.0).toFloat().coerceIn(0f, 1f)
    }
}
