package com.example.data.local

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.model.DownloadQuality
import com.example.model.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

class OfflineDownloadManager(
    context: Context,
    private val offlineDao: OfflineDao
) {
    private val appContext = context.applicationContext
    private val offlineDir = File(appContext.filesDir, "offline_audio").apply { mkdirs() }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()

    val offlineTracks: Flow<List<OfflineTrackEntity>> = offlineDao.observeOfflineTracks()
    val offlinePlaylists: Flow<List<OfflinePlaylistEntity>> = offlineDao.observeOfflinePlaylists()

    suspend fun downloadTrack(track: Track, quality: DownloadQuality): Result<OfflineTrackEntity> =
        withContext(Dispatchers.IO) {
            val targetFile = File(offlineDir, "${track.id}.mp3")
            val tempFile = File(offlineDir, "${track.id}.tmp")
            try {
                _downloadProgress.update { it + (track.id to 0.02f) }
                val request = Request.Builder().url(track.streamUrl).build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        error("HTTP ${response.code}: ${response.message}")
                    }
                    val body = response.body ?: error("Empty audio response")
                    val totalBytes = body.contentLength()
                    var downloaded = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var read: Int
                            while (input.read(buffer).also { read = it } != -1) {
                                output.write(buffer, 0, read)
                                downloaded += read
                                if (totalBytes > 0L) {
                                    val progress = (downloaded.toFloat() / totalBytes.toFloat())
                                        .coerceIn(0.02f, 0.99f)
                                    _downloadProgress.update { it + (track.id to progress) }
                                }
                            }
                            output.flush()
                        }
                    }
                }

                if (targetFile.exists()) targetFile.delete()
                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }

                val entity = OfflineTrackEntity(
                    trackId = track.id,
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    genre = track.genre,
                    coverKey = track.coverKey,
                    durationSec = track.durationSec,
                    localFilePath = targetFile.absolutePath,
                    fileSizeBytes = targetFile.length(),
                    qualityLabel = "${quality.bitrateKbps} kbps"
                )
                offlineDao.upsertOfflineTrack(entity)
                _downloadProgress.update { it - track.id }
                Result.success(entity)
            } catch (e: CancellationException) {
                tempFile.delete()
                _downloadProgress.update { it - track.id }
                throw e
            } catch (e: Exception) {
                tempFile.delete()
                _downloadProgress.update { it - track.id }
                Log.e(TAG, "Failed to download track ${track.id}", e)
                Result.failure(e)
            }
        }

    suspend fun importLocalAudio(uri: Uri): Result<OfflineTrackEntity> = withContext(Dispatchers.IO) {
        try {
            val fileName = resolveDisplayName(uri) ?: "Imported_Track_${System.currentTimeMillis()}.mp3"
            val sanitizedName = fileName.substringBeforeLast('.')
                .replace(Regex("[^A-Za-z0-9 _\\-]"), "")
                .ifBlank { "Local Audio" }
            val trackId = "local_${System.currentTimeMillis()}"
            val targetFile = File(offlineDir, "$trackId.audio")

            appContext.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            } ?: error("Unable to open selected audio file")

            val entity = OfflineTrackEntity(
                trackId = trackId,
                title = sanitizedName,
                artist = "Device Audio",
                album = "Imported Library",
                genre = "Local",
                coverKey = "ambient_horizon",
                durationSec = 180,
                localFilePath = targetFile.absolutePath,
                fileSizeBytes = targetFile.length(),
                qualityLabel = "Local File"
            )
            offlineDao.upsertOfflineTrack(entity)
            Result.success(entity)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to import local audio", e)
            Result.failure(e)
        }
    }

    suspend fun removeOfflineTrack(trackId: String) = withContext(Dispatchers.IO) {
        val existing = offlineDao.getOfflineTrack(trackId)
        if (existing != null) {
            File(existing.localFilePath).delete()
        }
        offlineDao.deleteOfflineTrack(trackId)
    }

    suspend fun setPlaylistOfflineState(playlistId: String, enabled: Boolean) {
        if (enabled) {
            offlineDao.upsertOfflinePlaylist(
                OfflinePlaylistEntity(
                    playlistId = playlistId,
                    offlineEnabled = true
                )
            )
        } else {
            offlineDao.deleteOfflinePlaylist(playlistId)
        }
    }

    suspend fun clearAllDownloads() = withContext(Dispatchers.IO) {
        offlineDir.listFiles()?.forEach { it.delete() }
        offlineDao.clearAllOfflineTracks()
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIdx >= 0 && cursor.moveToFirst()) cursor.getString(nameIdx) else null
        }
    }

    private companion object {
        const val TAG = "OfflineDownloadMgr"
    }
}
