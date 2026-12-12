package com.lowkey.music.data.remote.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.lowkey.music.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

data class AppUpdateInfo(
    val versionName: String,
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkName: String,
    val apkSizeBytes: Long,
    val htmlUrl: String
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(val currentVersion: String) : AppUpdateState
    data class Available(val info: AppUpdateInfo) : AppUpdateState
    data class Downloading(val info: AppUpdateInfo, val progress: Float) : AppUpdateState
    data class ReadyToInstall(val info: AppUpdateInfo, val apkFile: File) : AppUpdateState
    data class Error(val message: String, val fallbackUrl: String? = null) : AppUpdateState
}

@Singleton
class AppUpdateManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    private var hasAutoChecked = false
    private var downloadJob: Job? = null

    fun checkForUpdate(manual: Boolean = false) {
        if (!manual && hasAutoChecked) return
        if (!manual) hasAutoChecked = true
        if (_state.value is AppUpdateState.Downloading || _state.value is AppUpdateState.Checking) return

        scope.launch {
            if (manual) {
                _state.value = AppUpdateState.Checking
            }
            val result = runCatching { fetchLatestRelease() }
            result.onSuccess { latest ->
                if (latest != null && isNewerVersion(latest.versionName, BuildConfig.VERSION_NAME)) {
                    _state.value = AppUpdateState.Available(latest)
                } else {
                    cleanupCachedApks()
                    _state.value = if (manual) {
                        AppUpdateState.UpToDate(BuildConfig.VERSION_NAME)
                    } else {
                        AppUpdateState.Idle
                    }
                }
            }.onFailure { err ->
                _state.value = if (manual) {
                    AppUpdateState.Error(
                        message = err.localizedMessage ?: "Unable to check GitHub Releases right now.",
                        fallbackUrl = RELEASES_PAGE_URL
                    )
                } else {
                    AppUpdateState.Idle
                }
            }
        }
    }

    fun startUpdateDownload(info: AppUpdateInfo) {
        downloadJob?.cancel()
        downloadJob = scope.launch {
            _state.value = AppUpdateState.Downloading(info, 0f)
            try {
                val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
                val safeName = info.apkName.ifBlank { "LowKey-Music-v${info.versionName}.apk" }
                val targetFile = File(updatesDir, safeName)
                val tempFile = File(updatesDir, "$safeName.part")

                if (targetFile.exists() && info.apkSizeBytes > 0L && targetFile.length() == info.apkSizeBytes) {
                    _state.value = AppUpdateState.ReadyToInstall(info, targetFile)
                    withContext(Dispatchers.Main) { installApk(targetFile) }
                    return@launch
                }

                val request = Request.Builder()
                    .url(info.apkDownloadUrl)
                    .header("User-Agent", "LowKey-Music-Android/${BuildConfig.VERSION_NAME}")
                    .build()

                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Download failed (HTTP ${response.code}).")
                    }
                    val body = response.body ?: throw IllegalStateException("Empty APK response.")
                    val totalBytes = body.contentLength().takeIf { it > 0L } ?: info.apkSizeBytes
                    val buffer = ByteArray(16 * 1024)
                    var downloaded = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val progress = if (totalBytes > 0L) {
                                    (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                } else 0f
                                _state.value = AppUpdateState.Downloading(info, progress)
                            }
                        }
                    }
                }

                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }

                _state.value = AppUpdateState.ReadyToInstall(info, targetFile)
                withContext(Dispatchers.Main) {
                    installApk(targetFile)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = AppUpdateState.Error(
                    message = e.localizedMessage ?: "Failed to download update APK.",
                    fallbackUrl = info.htmlUrl
                )
            }
        }
    }

    fun cancelDownloadOrDismiss() {
        downloadJob?.cancel()
        downloadJob = null
        _state.value = AppUpdateState.Idle
    }

    fun installApk(apkFile: File) {
        if (!apkFile.exists()) {
            _state.value = AppUpdateState.Error("Update file is missing. Please download again.", RELEASES_PAGE_URL)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(settingsIntent) }
            return
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(installIntent)
        }.onFailure { err ->
            _state.value = AppUpdateState.Error(
                message = err.localizedMessage ?: "Could not open package installer.",
                fallbackUrl = RELEASES_PAGE_URL
            )
        }
    }

    private fun fetchLatestRelease(): AppUpdateInfo? {
        val request = Request.Builder()
            .url(LATEST_RELEASE_API_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "LowKey-Music-Android/${BuildConfig.VERSION_NAME}")
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val raw = response.body?.string() ?: return null
            val root = json.parseToJsonElement(raw).jsonObject
            val tagName = root["tag_name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val cleanVersion = tagName.removePrefix("v").removePrefix("V").trim()
            if (cleanVersion.isBlank()) return null

            val title = root["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                .ifBlank { "LowKey Music v$cleanVersion" }
            val body = root["body"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val htmlUrl = root["html_url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                .ifBlank { RELEASES_PAGE_URL }

            val assets = root["assets"]?.jsonArray.orEmpty().mapNotNull { it.jsonObject }
            val apkAsset = assets.firstOrNull { asset ->
                val name = asset["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                name.endsWith(".apk", ignoreCase = true)
            } ?: return null

            val apkUrl = apkAsset["browser_download_url"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (apkUrl.isBlank()) return null

            val apkName = apkAsset["name"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                .ifBlank { "LowKey-Music-v$cleanVersion.apk" }
            val apkSize = apkAsset["size"]?.jsonPrimitive?.longOrNull ?: 0L

            return AppUpdateInfo(
                versionName = cleanVersion,
                tagName = tagName,
                title = title,
                releaseNotes = body,
                apkDownloadUrl = apkUrl,
                apkName = apkName,
                apkSizeBytes = apkSize,
                htmlUrl = htmlUrl
            )
        }
    }

    private fun cleanupCachedApks() {
        runCatching {
            val dir = File(context.cacheDir, "updates")
            if (dir.exists()) {
                dir.listFiles()?.forEach { it.delete() }
            }
        }
    }

    companion object {
        const val RELEASES_PAGE_URL = "https://github.com/Sahil07ii/LowKey/releases"
        private const val LATEST_RELEASE_API_URL = "https://api.github.com/repos/Sahil07ii/LowKey/releases/latest"

        fun isNewerVersion(remote: String, current: String): Boolean {
            val rParts = remote.substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
            val cParts = current.substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
            val maxLen = maxOf(rParts.size, cParts.size)
            for (i in 0 until maxLen) {
                val r = rParts.getOrElse(i) { 0 }
                val c = cParts.getOrElse(i) { 0 }
                if (r != c) return r > c
            }
            return false
        }
    }
}
