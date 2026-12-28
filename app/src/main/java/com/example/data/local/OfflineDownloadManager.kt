package com.example.data.local

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class OfflineDownloadManager(
    context: Context,
    private val offlineDao: OfflineDao
) {
    private val appContext = context.applicationContext
    private val offlineDir = File(appContext.filesDir, "offline_audio").apply { mkdirs() }

    val offlineTracks: Flow<List<OfflineTrackEntity>> = offlineDao.observeOfflineTracks()

    suspend fun importLocalAudio(uri: Uri): Result<OfflineTrackEntity> = withContext(Dispatchers.IO) {
        val trackId = "local_${System.currentTimeMillis()}"
        val targetFile = File(offlineDir, "$trackId.audio")
        try {
            val fileName = resolveDisplayName(uri) ?: "Imported_Track_${System.currentTimeMillis()}.mp3"
            val sanitizedName = fileName.substringBeforeLast('.')
                .replace(Regex("[^A-Za-z0-9 _\\-]"), "")
                .ifBlank { "Local Audio" }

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
            runCatching { targetFile.delete() }
            throw e
        } catch (e: Exception) {
            runCatching { targetFile.delete() }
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
