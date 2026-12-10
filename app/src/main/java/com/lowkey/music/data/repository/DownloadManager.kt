package com.lowkey.music.data.repository

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import com.lowkey.music.data.local.db.LowKeyDao
import com.lowkey.music.data.local.db.TrackEntity
import com.lowkey.music.domain.model.DownloadProgress
import com.lowkey.music.domain.model.DownloadStatus
import com.lowkey.music.domain.model.Track
import com.lowkey.music.player.service.StreamResolver
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TrackDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val streamResolver: StreamResolver,
    private val lowKeyDao: LowKeyDao,
    private val okHttpClient: OkHttpClient
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _downloads = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
    val downloads: StateFlow<Map<String, DownloadProgress>> = _downloads.asStateFlow()

    val downloadedTrackIds: StateFlow<Set<String>> = lowKeyDao.observeDownloadedTracks()
        .map { list -> list.map { it.id }.toSet() }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    init {
        scope.launch {
            lowKeyDao.observeDownloadedTracks().collect { tracks ->
                val persistedIds = tracks.map { it.id }.toSet()
                _downloads.update { current ->
                    val next = current.toMutableMap()
                    persistedIds.forEach { id ->
                        if (next[id]?.status != DownloadStatus.DOWNLOADING) {
                            next[id] = DownloadProgress(id, 1f, DownloadStatus.COMPLETED)
                        }
                    }
                    next.entries.removeAll { (id, prog) ->
                        prog.status == DownloadStatus.COMPLETED && id !in persistedIds
                    }
                    next
                }
            }
        }
    }

    private val appMusicDir: File
        get() {
            val extDir = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
            val base = extDir ?: context.filesDir
            return File(base, "LowKey").apply { mkdirs() }
        }

    fun startDownload(track: Track) {
        val current = _downloads.value[track.id]
        if (current?.status == DownloadStatus.DOWNLOADING) return

        updateState(track.id, 0f, DownloadStatus.DOWNLOADING)
        scope.launch {
            val ok = runCatching { downloadInternal(track) }.getOrDefault(false)
            if (!ok) {
                updateState(track.id, 0f, DownloadStatus.FAILED)
            }
        }
    }

    fun deleteDownloadAsync(trackId: String) {
        scope.launch {
            deleteDownload(trackId)
        }
    }

    suspend fun deleteDownload(trackId: String) = withContext(Dispatchers.IO) {
        runCatching {
            val existing = lowKeyDao.getTrackById(trackId)
            existing?.localFilePath?.let { path ->
                deletePhysicalFile(path)
            }
            // Clean up any fallback files stored by ID
            listOf("webm", "m4a").forEach { ext ->
                File(File(context.filesDir, "downloads"), "$trackId.$ext").takeIf { it.exists() }?.delete()
            }
            lowKeyDao.setDownloaded(trackId, false, null)
        }
        _downloads.update { it - trackId }
    }

    suspend fun deleteAllDownloads() = withContext(Dispatchers.IO) {
        val all = runCatching { lowKeyDao.observeDownloadedTracks().first() }.getOrDefault(emptyList())
        all.forEach { track ->
            track.localFilePath?.let { deletePhysicalFile(it) }
            lowKeyDao.setDownloaded(track.id, false, null)
        }
        _downloads.update { current ->
            current.filterValues { it.status == DownloadStatus.DOWNLOADING }
        }
    }

    private fun deletePhysicalFile(path: String) {
        runCatching {
            if (path.startsWith("content://")) {
                context.contentResolver.delete(Uri.parse(path), null, null)
            } else {
                File(path).takeIf { it.exists() }?.delete()
            }
        }
    }

    suspend fun getDownloadedStorageBytesAsync(): Long = withContext(Dispatchers.IO) {
        runCatching {
            val downloaded = lowKeyDao.observeDownloadedTracks().first()
            var total = 0L
            downloaded.forEach { track ->
                val path = track.localFilePath ?: return@forEach
                total += runCatching {
                    if (path.startsWith("content://")) {
                        context.contentResolver.openAssetFileDescriptor(Uri.parse(path), "r")?.use {
                            it.length.coerceAtLeast(0L)
                        } ?: 0L
                    } else {
                        File(path).takeIf { it.exists() }?.length() ?: 0L
                    }
                }.getOrDefault(0L)
            }
            total
        }.getOrDefault(0L)
    }

    suspend fun getAvailableDeviceStorageBytesAsync(): Long = withContext(Dispatchers.IO) {
        runCatching {
            val path = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)?.path
                ?: Environment.getDataDirectory().path
            StatFs(path).availableBytes.coerceAtLeast(0L)
        }.getOrDefault(0L)
    }

    private suspend fun downloadInternal(track: Track): Boolean = withContext(Dispatchers.IO) {
        val stream = runCatching { streamResolver.resolveStream(track.id) }.getOrNull() ?: return@withContext false
        val isWebm = stream.mimeType.contains("webm", true)
        val ext = if (isWebm) "webm" else "m4a"
        val mime = if (isWebm) "audio/webm" else "audio/mp4"
        val safeTitle = track.title.replace(Regex("""[^A-Za-z0-9._ -]"""), "_").trim().ifBlank { "track" }.take(40)
        val fileName = "${safeTitle}_${track.id}.$ext"

        val request = Request.Builder()
            .url(stream.url)
            .addHeader("User-Agent", "com.google.android.apps.youtube.music/7.29.52 (Linux; U; Android 14)")
            .build()

        var savedLocation: String? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            savedLocation = runCatching {
                downloadToMediaStore(track, fileName, mime, request)
            }.getOrNull()
        }

        if (savedLocation.isNullOrBlank()) {
            savedLocation = runCatching {
                downloadToAppDeviceFolder(track.id, fileName, request)
            }.getOrNull()
        }

        if (!savedLocation.isNullOrBlank()) {
            val existing = lowKeyDao.getTrackById(track.id)
            if (existing == null) {
                lowKeyDao.upsertTrack(
                    TrackEntity.fromDomain(
                        track.copy(
                            isDownloaded = true,
                            localFilePath = savedLocation,
                            audioQualityBadge = stream.codecLabel
                        )
                    )
                )
            } else {
                lowKeyDao.setDownloaded(track.id, true, savedLocation)
            }
            updateState(track.id, 1f, DownloadStatus.COMPLETED)
            true
        } else {
            false
        }
    }

    private fun downloadToMediaStore(
        track: Track,
        fileName: String,
        mimeType: String,
        request: Request
    ): String? {
        val resolver = context.contentResolver
        val uniqueName = "${System.currentTimeMillis() % 100000}_$fileName"
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, uniqueName)
            put(MediaStore.Audio.Media.TITLE, track.title)
            put(MediaStore.Audio.Media.ARTIST, track.artist)
            put(MediaStore.Audio.Media.ALBUM, track.album ?: "LowKey Music")
            put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
            put(MediaStore.Audio.Media.IS_MUSIC, 1)
            put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/LowKey")
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }

        val itemUri = runCatching {
            resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
        }.getOrNull() ?: return null

        val ok = runCatching {
            okHttpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@use false
                val body = resp.body ?: return@use false
                val totalBytes = body.contentLength()
                var bytesCopied = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    resolver.openOutputStream(itemUri)?.use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            bytesCopied += read
                            if (totalBytes > 0L) {
                                updateState(track.id, (bytesCopied.toFloat() / totalBytes).coerceIn(0f, 0.99f), DownloadStatus.DOWNLOADING)
                            }
                        }
                    } ?: return@use false
                }
                bytesCopied > 0L
            }
        }.getOrDefault(false)

        return if (ok) {
            runCatching {
                val readyValues = ContentValues().apply {
                    put(MediaStore.Audio.Media.IS_PENDING, 0)
                }
                resolver.update(itemUri, readyValues, null, null)
            }
            itemUri.toString()
        } else {
            runCatching { resolver.delete(itemUri, null, null) }
            null
        }
    }

    private fun downloadToAppDeviceFolder(
        trackId: String,
        fileName: String,
        request: Request
    ): String? {
        val dir = appMusicDir
        val tmpFile = File(dir, "$fileName.tmp")
        val finalFile = File(dir, fileName)
        val ok = runCatching {
            okHttpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return@use false
                val body = resp.body ?: return@use false
                val totalBytes = body.contentLength()
                var bytesCopied = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    tmpFile.outputStream().use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            bytesCopied += read
                            if (totalBytes > 0L) {
                                updateState(trackId, (bytesCopied.toFloat() / totalBytes).coerceIn(0f, 0.99f), DownloadStatus.DOWNLOADING)
                            }
                        }
                    }
                }
                bytesCopied > 0L
            }
        }.getOrDefault(false)

        return if (ok && tmpFile.exists() && tmpFile.length() > 0L) {
            if (finalFile.exists()) finalFile.delete()
            tmpFile.renameTo(finalFile)
            finalFile.absolutePath
        } else {
            runCatching { tmpFile.delete() }
            null
        }
    }

    private fun updateState(trackId: String, progress: Float, status: DownloadStatus) {
        _downloads.update { current ->
            current + (trackId to DownloadProgress(trackId, progress, status))
        }
    }

    companion object {
        fun formatBytes(bytes: Long): String {
            val gb = bytes / (1024.0 * 1024.0 * 1024.0)
            return if (gb >= 1.0) "%.1f GB".format(gb)
            else "%.1f MB".format(bytes / (1024.0 * 1024.0))
        }
    }
}
