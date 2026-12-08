package com.example.data.local

import com.example.model.LikedTrack
import com.example.model.ListeningHistoryEntry
import com.example.model.SyncedPlaylist
import com.example.model.Track
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import java.util.Date
import java.util.UUID

/**
 * Local Room-backed repository used when the listener chooses to use SoundPulse
 * without signing into a Google account. Never accesses Firebase Firestore.
 */
class LocalGuestLibraryRepository(
    private val offlineDao: OfflineDao
) {
    fun observePlaylists(): Flow<List<SyncedPlaylist>> =
        offlineDao.observeLocalPlaylists().map { rows ->
            rows.map { row ->
                SyncedPlaylist(
                    id = row.id,
                    userId = "guest",
                    name = row.name,
                    description = row.description,
                    coverKey = row.coverKey,
                    trackIds = decodeTrackIds(row.trackIdsJson),
                    offlineSaved = row.offlineSaved,
                    createdAt = Timestamp(Date(row.createdAtEpochMs)),
                    updatedAt = Timestamp(Date(row.updatedAtEpochMs))
                )
            }
        }

    fun observeLikedTracks(): Flow<List<LikedTrack>> =
        offlineDao.observeLocalLikedTracks().map { rows ->
            rows.map { row ->
                LikedTrack(
                    id = row.trackId,
                    userId = "guest",
                    trackId = row.trackId,
                    title = row.title,
                    artist = row.artist,
                    genre = row.genre,
                    createdAt = Timestamp(Date(row.createdAtEpochMs)),
                    updatedAt = Timestamp(Date(row.createdAtEpochMs))
                )
            }
        }

    fun observeListeningHistory(): Flow<List<ListeningHistoryEntry>> =
        offlineDao.observeLocalHistory().map { rows ->
            rows.map { row ->
                ListeningHistoryEntry(
                    id = row.trackId,
                    userId = "guest",
                    trackId = row.trackId,
                    title = row.title,
                    artist = row.artist,
                    genre = row.genre,
                    playCount = row.playCount,
                    lastPlayedAt = Timestamp(Date(row.lastPlayedAtEpochMs)),
                    createdAt = Timestamp(Date(row.lastPlayedAtEpochMs)),
                    updatedAt = Timestamp(Date(row.lastPlayedAtEpochMs))
                )
            }
        }

    suspend fun createPlaylist(
        name: String,
        description: String,
        coverKey: String,
        initialTrackIds: List<String> = emptyList()
    ): Result<String> {
        return try {
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Playlist name cannot be empty." }
            val id = "local_pl_${UUID.randomUUID()}"
            val now = System.currentTimeMillis()
            offlineDao.upsertLocalPlaylist(
                LocalPlaylistEntity(
                    id = id,
                    name = cleanName,
                    description = description.trim().take(240),
                    coverKey = coverKey.take(64).ifBlank { "midnight_synth" },
                    trackIdsJson = encodeTrackIds(initialTrackIds.distinct().take(200)),
                    offlineSaved = false,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now
                )
            )
            Result.success(id)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updatePlaylistTracks(playlistId: String, trackIds: List<String>): Result<Unit> {
        return try {
            val existing = offlineDao.getLocalPlaylist(playlistId)
                ?: return Result.failure(IllegalArgumentException("Playlist not found"))
            offlineDao.upsertLocalPlaylist(
                existing.copy(
                    trackIdsJson = encodeTrackIds(trackIds.distinct().take(200)),
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun togglePlaylistOfflineSaved(playlistId: String, offlineSaved: Boolean): Result<Unit> {
        return try {
            val existing = offlineDao.getLocalPlaylist(playlistId)
                ?: return Result.failure(IllegalArgumentException("Playlist not found"))
            offlineDao.upsertLocalPlaylist(
                existing.copy(
                    offlineSaved = offlineSaved,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
            )
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deletePlaylist(playlistId: String): Result<Unit> {
        return try {
            offlineDao.deleteLocalPlaylist(playlistId)
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleLikeTrack(track: Track, currentlyLiked: Boolean): Result<Unit> {
        return try {
            if (currentlyLiked) {
                offlineDao.deleteLocalLikedTrack(track.id)
            } else {
                offlineDao.upsertLocalLikedTrack(
                    LocalLikedTrackEntity(
                        trackId = track.id,
                        title = track.title.take(140).ifBlank { "Untitled" },
                        artist = track.artist.take(100).ifBlank { "Unknown" },
                        genre = track.genre.take(60).ifBlank { "Music" },
                        createdAtEpochMs = System.currentTimeMillis()
                    )
                )
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordTrackPlay(track: Track): Result<Unit> {
        return try {
            val existing = offlineDao.getLocalHistoryEntry(track.id)
            val nextCount = (existing?.playCount ?: 0L) + 1L
            offlineDao.upsertLocalHistoryEntry(
                LocalHistoryEntity(
                    trackId = track.id,
                    title = track.title.take(140).ifBlank { "Untitled" },
                    artist = track.artist.take(100).ifBlank { "Unknown" },
                    genre = track.genre.take(60).ifBlank { "Music" },
                    playCount = nextCount,
                    lastPlayedAtEpochMs = System.currentTimeMillis()
                )
            )
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun encodeTrackIds(ids: List<String>): String = JSONArray(ids).toString()

    private fun decodeTrackIds(json: String): List<String> {
        return runCatching {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optString(i)
                    if (item.isNotBlank()) add(item)
                }
            }
        }.getOrDefault(emptyList())
    }
}
