package com.example.data.local

import android.Manifest
import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.Context
import android.content.IntentSender
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.model.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.absoluteValue

sealed interface PhoneDeleteResult {
    data object Deleted : PhoneDeleteResult
    data class RequiresUserConsent(val intentSender: IntentSender) : PhoneDeleteResult
    data class Failed(val reason: String) : PhoneDeleteResult
}

class DeviceAudioScanner(context: Context) {
    private val appContext = context.applicationContext

    fun hasAudioScanPermission(): Boolean {
        val perm = requiredPermission()
        return ContextCompat.checkSelfPermission(appContext, perm) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun scanPhoneAudio(): List<Track> = withContext(Dispatchers.IO) {
        if (!hasAudioScanPermission()) {
            return@withContext emptyList()
        }

        val tracks = mutableListOf<Track>()
        val coverKeys = listOf("midnight_synth", "velvet_echoes", "cyber_drift", "ambient_horizon")

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            } else {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.GENRE)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_RINGTONE} = 0 AND " +
            "${MediaStore.Audio.Media.IS_ALARM} = 0 AND " +
            "${MediaStore.Audio.Media.IS_NOTIFICATION} = 0 AND " +
            "${MediaStore.Audio.Media.DURATION} >= 5000 AND " +
            "${MediaStore.Audio.Media.SIZE} > 0"

        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        try {
            appContext.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
                val dateAddedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                }
                val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol)?.trim().orEmpty().ifBlank { "Unknown Track" }
                    val rawArtist = cursor.getString(artistCol)?.trim().orEmpty()
                    val artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") "Unknown Artist" else rawArtist
                    val rawAlbum = cursor.getString(albumCol)?.trim().orEmpty()
                    val album = if (rawAlbum.isBlank() || rawAlbum == "<unknown>") "Phone Music" else rawAlbum
                    val durationSec = (cursor.getLong(durationCol) / 1000L).toInt().coerceAtLeast(1)
                    val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty().lowercase() else ""
                    val rawGenre = if (genreCol >= 0) cursor.getString(genreCol)?.trim().orEmpty() else ""
                    val genre = rawGenre.ifBlank { "Phone Audio" }
                    val dateAddedSec = if (dateAddedCol >= 0) cursor.getLong(dateAddedCol) else 0L
                    val rawFolder = if (relPathCol >= 0) cursor.getString(relPathCol)?.trim().orEmpty() else ""
                    val folderName = extractFolderLabel(rawFolder)

                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        mediaId
                    ).toString()

                    val isLossless = mimeType.contains("flac") || mimeType.contains("wav") || mimeType.contains("alac")
                    val coverKey = coverKeys[("$title|$artist|$mediaId".hashCode() and Int.MAX_VALUE) % coverKeys.size]

                    tracks.add(
                        Track(
                            id = "device_ms_$mediaId",
                            title = title,
                            artist = artist,
                            album = album,
                            genre = genre,
                            mood = "Phone Memory",
                            durationSec = durationSec,
                            streamUrl = "",
                            coverKey = coverKey,
                            sampleRateKhz = if (isLossless) 96.0 else 48.0,
                            hiResAvailable = isLossless,
                            localImportedUri = contentUri,
                            albumArtUri = null,
                            folderPath = folderName,
                            dateAddedSec = dateAddedSec
                        )
                    )
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Failed scanning device audio", e)
        }
        tracks
    }

    suspend fun deletePhoneAudioFile(track: Track): PhoneDeleteResult = withContext(Dispatchers.IO) {
        val rawUri = track.localImportedUri
            ?: return@withContext PhoneDeleteResult.Failed("Audio file URI not found")
        val uri = runCatching { Uri.parse(rawUri) }.getOrNull()
            ?: return@withContext PhoneDeleteResult.Failed("Invalid audio URI")

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val pendingIntent = MediaStore.createDeleteRequest(appContext.contentResolver, listOf(uri))
                return@withContext PhoneDeleteResult.RequiresUserConsent(pendingIntent.intentSender)
            }

            if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
                return@withContext try {
                    val deletedRows = appContext.contentResolver.delete(uri, null, null)
                    if (deletedRows > 0) {
                        PhoneDeleteResult.Deleted
                    } else {
                        PhoneDeleteResult.Failed("Audio file could not be deleted from phone")
                    }
                } catch (rse: RecoverableSecurityException) {
                    PhoneDeleteResult.RequiresUserConsent(rse.userAction.actionIntent.intentSender)
                }
            }

            val deletedRows = appContext.contentResolver.delete(uri, null, null)
            if (deletedRows > 0) {
                PhoneDeleteResult.Deleted
            } else {
                PhoneDeleteResult.Failed("Audio file could not be deleted on this Android version")
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException deleting phone audio", e)
            PhoneDeleteResult.Failed("Permission required to delete this file from phone storage")
        } catch (e: Exception) {
            Log.e(TAG, "Failed deleting phone audio", e)
            PhoneDeleteResult.Failed(e.localizedMessage ?: "Failed to delete file from phone")
        }
    }

    suspend fun finalizeQDeleteIfNeeded(track: Track) = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
            val uri = track.localImportedUri?.let { runCatching { Uri.parse(it) }.getOrNull() } ?: return@withContext
            runCatching { appContext.contentResolver.delete(uri, null, null) }
        }
    }

    companion object {
        private const val TAG = "DeviceAudioScanner"

        private fun extractFolderLabel(rawPath: String): String {
            if (rawPath.isBlank()) return "Phone Music"
            val normalized = rawPath.replace('\\', '/').trim('/')
            if (normalized.isBlank()) return "Phone Music"
            val segments = normalized.split('/').filter { it.isNotBlank() }
            if (segments.isEmpty()) return "Phone Music"
            // If path came from DATA (contains filename with extension), drop the filename
            val dirSegments = if (segments.last().contains('.')) {
                segments.dropLast(1)
            } else {
                segments
            }
            return dirSegments.lastOrNull()?.ifBlank { "Phone Music" } ?: "Phone Music"
        }

        fun requiredPermission(): String {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
        }
    }
}
